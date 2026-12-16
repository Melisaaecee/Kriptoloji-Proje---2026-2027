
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
    private static final int BITIS_VERISI_BOYUTU = Long.BYTES + SHA256_BOYUTU;

    private final ClientConnection baglanti;
    private final MesajYonetici mesajYonetici;
    private final String kimlik;

    private BufferedOutputStream alinanDosya;
    private Path alinanDosyaYolu;
    private MessageDigest alinanOzet;
    private long alinanBoyut;

    public DosyaYonetici(
            ClientConnection baglanti,
            MesajYonetici mesajYonetici,
            String kimlik) {

        this.baglanti = baglanti;
        this.mesajYonetici = mesajYonetici;
        this.kimlik = kimlik;
    }

    public void pdfGonder(Path dosya)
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

        byte[] dosyaAdi = dosya.getFileName().toString()
                .getBytes(StandardCharsets.UTF_8);

        MessageDigest ozet = yeniSha256();
        long toplamBoyut = 0;

        baglanti.mesajGonder(
                MessageType.FILE_META,
                mesajYonetici.sifrele(dosyaAdi));

        try (BufferedInputStream akis = new BufferedInputStream(Files.newInputStream(dosya))) {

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

        // FILE_END: [8 bayt dosya boyutu] + [32 bayt SHA-256]
        byte[] bitisVerisi = ByteBuffer
                .allocate(BITIS_VERISI_BOYUTU)
                .putLong(toplamBoyut)
                .put(ozet.digest())
                .array();

        baglanti.mesajGonder(
                MessageType.FILE_END,
                mesajYonetici.sifrele(bitisVerisi));

        System.out.println();
        System.out.println(
                "[" + kimlik + "] " + dosya.getFileName());
        System.out.println(">>> PDF gönderimi tamamlandı.");
        System.out.println(">>> Gönderilen boyut: "
                + toplamBoyut + " bayt");
        System.out.println(">>> Bütünlük özeti hesaplandı.");
    }

    public synchronized void dosyaAlmayaBasla(byte[] veri)
            throws IOException, GeneralSecurityException {

        dosyayiKapat();

        byte[] cozulmusVeri = mesajYonetici.coz(veri);

        String gelenAd = new String(
                cozulmusVeri,
                StandardCharsets.UTF_8);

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
        alinanBoyut = 0;
        alinanOzet = yeniSha256();

        alinanDosya = new BufferedOutputStream(
                Files.newOutputStream(hedef));
    }

    public synchronized void dosyaParcasiAl(byte[] veri)
            throws IOException, GeneralSecurityException {

        if (alinanDosya == null || alinanOzet == null) {
            throw new IOException(
                    "Dosya META mesajı alınmadan parça geldi.");
        }

        byte[] parca = mesajYonetici.coz(veri);

        alinanDosya.write(parca);
        alinanOzet.update(parca);
        alinanBoyut += parca.length;
    }

    public synchronized Path dosyaAlmayiBitir(byte[] veri)
            throws IOException, GeneralSecurityException {

        if (alinanDosya == null || alinanOzet == null) {
            throw new IOException(
                    "Tamamlanacak PDF bulunamadı.");
        }

        byte[] bitisVerisi = mesajYonetici.coz(veri);

        if (bitisVerisi.length != BITIS_VERISI_BOYUTU) {
            dosyaHatasiylaTemizle();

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

        boolean boyutDogru = beklenenBoyut == alinanBoyut
                && beklenenBoyut == gercekBoyut;

        boolean ozetDogru = MessageDigest.isEqual(
                beklenenOzet,
                hesaplananOzet);

        if (!boyutDogru || !ozetDogru) {

            Files.deleteIfExists(tamamlananDosya);

            alinanDosyaYolu = null;
            alinanOzet = null;
            alinanBoyut = 0;

            throw new IOException(
                    "PDF bütünlük kontrolü başarısız! "
                            + "Dosya eksik veya değiştirilmiş olabilir. "
                            + "Kaydedilen dosya silindi.");
        }

        alinanDosyaYolu = null;
        alinanOzet = null;
        alinanBoyut = 0;

        System.out.println(
                ">>> Dosya boyutu doğrulandı: "
                        + gercekBoyut + " bayt");

        System.out.println(
                ">>> SHA-256 bütünlük kontrolü başarılı.");

        return tamamlananDosya;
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
            } catch (IOException ignored) {
            }

            alinanDosya = null;
        }

        alinanDosyaYolu = null;
        alinanOzet = null;
        alinanBoyut = 0;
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
