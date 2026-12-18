
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.protocol.MessageType;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

public final class DosyaYonetici {

    private static final int DOSYA_PARCA_BOYUTU = 64 * 1024;
    private static final int SHA256_BOYUTU = 32;
    private static final int BITIS_VERISI_BOYUTU =
            Long.BYTES + SHA256_BOYUTU;

    private final ClientConnection baglanti;
    private final MesajYonetici mesajYonetici;
    private final String kimlik;

    private BufferedOutputStream alinanDosya;
    private Path alinanDosyaYolu;
    private MessageDigest alinanOzet;
    private long alinanBoyut;

    private String aktifAktarimId;

    public DosyaYonetici(
            ClientConnection baglanti,
            MesajYonetici mesajYonetici,
            String kimlik) {

        this.baglanti = baglanti;
        this.mesajYonetici = mesajYonetici;
        this.kimlik = kimlik;
    }

    /**
     * PDF dosyasını sunucuya gönderir.
     * Dosyanın alıcıya ulaştığı anlamına gelmez.
     *
     * @return ACK beklemek için kullanılacak aktarım ID'si.
     */
    public synchronized String pdfGonder(Path dosya)
            throws IOException, GeneralSecurityException {

        if (dosya == null
                || !Files.isRegularFile(dosya)
                || !dosya.getFileName().toString()
                        .toLowerCase(Locale.ROOT)
                        .endsWith(".pdf")) {

            throw new IOException(
                    "Geçerli bir PDF dosyası seçilmelidir.");
        }

        if (Files.size(dosya) == 0) {
            throw new IOException("Boş PDF gönderilemez.");
        }

        String aktarimId = AktarimProtokolu.yeniAktarimId();
        String dosyaAdi = dosya.getFileName().toString();

        byte[] meta = AktarimProtokolu.metaOlustur(
                aktarimId,
                dosyaAdi);

        baglanti.mesajGonder(
                MessageType.FILE_META,
                mesajYonetici.sifrele(meta));

        MessageDigest ozet = yeniSha256();
        long toplamBoyut = 0;

        try (BufferedInputStream akis =
                     new BufferedInputStream(Files.newInputStream(dosya))) {

            byte[] tampon = new byte[DOSYA_PARCA_BOYUTU];
            int okunan;

            while ((okunan = akis.read(tampon)) != -1) {

                byte[] parca = Arrays.copyOf(tampon, okunan);

                ozet.update(parca);
                toplamBoyut += okunan;

                baglanti.mesajGonder(
                        MessageType.FILE_CHUNK,
                        mesajYonetici.sifrele(parca));
            }
        }

        // FILE_END: [8 bayt boyut] + [32 bayt SHA-256]
        byte[] bitisVerisi = ByteBuffer
                .allocate(BITIS_VERISI_BOYUTU)
                .putLong(toplamBoyut)
                .put(ozet.digest())
                .array();

        baglanti.mesajGonder(
                MessageType.FILE_END,
                mesajYonetici.sifrele(bitisVerisi));

        return aktarimId;
    }

    /**
     * Gelen FILE_META verisini çözer.
     * Bu metoda gelen veri daha önce çözülmüş olmalıdır.
     */
    public synchronized void dosyaAlmayaBasla(byte[] veri)
            throws IOException {

        dosyayiKapat();

        AktarimProtokolu.Meta meta =
                AktarimProtokolu.metaCoz(veri);

        String gelenAd = meta.dosyaAdi();
        String ad;

        try {
            ad = Path.of(gelenAd).getFileName().toString();
        } catch (RuntimeException e) {
            throw new IOException("Gelen dosya adı geçersiz.", e);
        }

        if (ad.isBlank()
                || !ad.toLowerCase(Locale.ROOT).endsWith(".pdf")) {

            throw new IOException("Gelen dosya PDF değil.");
        }

        Path klasor = Path.of("alinan");
        Files.createDirectories(klasor);

        Path hedef = klasor.resolve(ad);
        int sayac = 1;

        while (Files.exists(hedef)) {

            String temelAd = ad.substring(0, ad.length() - 4);

            hedef = klasor.resolve(
                    temelAd + "(" + sayac++ + ").pdf");
        }

        alinanDosyaYolu = hedef;
        aktifAktarimId = meta.aktarimId();
        alinanBoyut = 0;
        alinanOzet = yeniSha256();

        try {
            alinanDosya = new BufferedOutputStream(
                    Files.newOutputStream(hedef));
        } catch (IOException e) {
            dosyayiKapat();
            throw e;
        }
    }

    /**
     * FILE_CHUNK verisini kaydeder.
     * Veri daha önce çözülmüş olmalıdır.
     */
    public synchronized void dosyaParcasiAl(byte[] veri)
            throws IOException {

        if (alinanDosya == null || alinanOzet == null) {
            throw new IOException(
                    "Dosya META mesajı alınmadan parça geldi.");
        }

        byte[] parca = veri.clone();

        alinanDosya.write(parca);
        alinanOzet.update(parca);
        alinanBoyut += parca.length;
    }

    /**
     * FILE_END verisini doğrular.
     * Başarılıysa kaydedilen dosyanın yolunu döndürür.
     */
    public synchronized Path dosyaAlmayiBitir(byte[] veri)
            throws IOException {

        if (alinanDosya == null
                || alinanOzet == null
                || alinanDosyaYolu == null) {

            throw new IOException(
                    "Tamamlanacak PDF bulunamadı.");
        }

        try {
            byte[] bitisVerisi = veri.clone();

            if (bitisVerisi.length != BITIS_VERISI_BOYUTU) {
                throw new IOException(
                        "PDF bitiş bilgisi geçersiz veya eksik.");
            }

            ByteBuffer tampon = ByteBuffer.wrap(bitisVerisi);

            long beklenenBoyut = tampon.getLong();

            byte[] beklenenOzet = new byte[SHA256_BOYUTU];
            tampon.get(beklenenOzet);

            byte[] hesaplananOzet = alinanOzet.digest();

            alinanDosya.flush();
            alinanDosya.close();
            alinanDosya = null;

            Path tamamlananDosya = alinanDosyaYolu;

            long gercekBoyut = Files.size(tamamlananDosya);

            boolean boyutDogru =
                    beklenenBoyut == alinanBoyut
                    && beklenenBoyut == gercekBoyut;

            boolean ozetDogru = MessageDigest.isEqual(
                    beklenenOzet,
                    hesaplananOzet);

            if (!boyutDogru || !ozetDogru) {
                throw new IOException(
                        "PDF bütünlük kontrolü başarısız! "
                        + "Dosya eksik veya değiştirilmiş olabilir.");
            }

            alinanDosyaYolu = null;
            alinanOzet = null;
            alinanBoyut = 0;
            aktifAktarimId = null;

            return tamamlananDosya;

        } catch (IOException | RuntimeException e) {
            dosyaHatasiylaTemizle();
            throw e;
        }
    }

    /**
     * FILE_END işlenmeden önce çağrılır.
     * Hata durumunda bile ACK için aktarım ID'si korunur.
     */
    public synchronized String aktifAktarimId() {
        return aktifAktarimId;
    }

    private void dosyaHatasiylaTemizle() {

        Path silinecek = alinanDosyaYolu;

        dosyayiKapat();

        if (silinecek != null) {
            try {
                Files.deleteIfExists(silinecek);
            } catch (IOException ignored) {
            }
        }
    }

    public synchronized void dosyayiKapat() {

        if (alinanDosya != null) {
            try {
                alinanDosya.close();
            } catch (IOException e) {
                System.err.println(
                        "[!] Yarım kalan PDF kapatılırken hata: "
                                + e.getMessage());
            }

            alinanDosya = null;
        }

        if (alinanDosyaYolu != null) {
            try {
                Files.deleteIfExists(alinanDosyaYolu);
            } catch (IOException e) {
                System.err.println(
                        "[!] Yarım kalan PDF silinemedi: "
                                + alinanDosyaYolu);
            }
        }

        alinanDosyaYolu = null;
        alinanOzet = null;
        alinanBoyut = 0;
        aktifAktarimId = null;
    }

    private static MessageDigest yeniSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (Exception e) {
            throw new IllegalStateException(
                    "SHA-256 algoritması kullanılamıyor.", e);
        }
    }
}
