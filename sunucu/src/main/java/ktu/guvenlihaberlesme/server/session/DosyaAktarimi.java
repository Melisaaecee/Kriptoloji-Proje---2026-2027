
package ktu.guvenlihaberlesme.server.session;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.UUID;
import java.util.function.Supplier;

import ktu.guvenlihaberlesme.protocol.MessageType;
import ktu.guvenlihaberlesme.server.file.DosyaAlici;
import ktu.guvenlihaberlesme.server.file.DosyaHatasi;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;

/**
 * Bir istemciden gelen dosya aktarımının kuralları:
 * Alıcı FILE_META sırasında sabitlenir.
 * Dosya sunucuya kaydedilir ve alıcıya iletilir.
 * FILE_END sonrasında alıcının ACK mesajı beklenir.
 */
final class DosyaAktarimi {

    private final DosyaAlici dosyaAlici;
    private final Yonlendirici yonlendirici;
    private final Alici sahip;
    private final Supplier<String> etiket;

    private Alici hedef;
    private UUID aktarimId;

    private boolean reddedildi;

    private record Meta(UUID aktarimId, String dosyaAdi) {
    }

    DosyaAktarimi(
            DosyaAlici dosyaAlici,
            Yonlendirici yonlendirici,
            Alici sahip,
            Supplier<String> etiket) {

        this.dosyaAlici = dosyaAlici;
        this.yonlendirici = yonlendirici;
        this.sahip = sahip;
        this.etiket = etiket;
    }

    /**
     * Yeni aktarım başlatır.
     * FILE_META formatı: writeUTF(transferId), writeUTF(dosyaAdi).
     */
    boolean basla(Kanal kanal, byte[] sifreliMeta)
            throws IOException, GeneralSecurityException, DosyaHatasi {

        // Önce mesajı doğrula ve çöz.
        // Böylece gelen sıra numarası doğru şekilde ilerler.
        byte[] metaVerisi = kanal.coz(
                MessageType.FILE_META,
                sifreliMeta);

        hedef = null;
        aktarimId = null;
        reddedildi = false;

        // UUID ve dosya adını birlikte oku.
        Meta meta = metaOku(metaVerisi);

        UUID yeniAktarimId = meta.aktarimId();
        String dosyaAdi = meta.dosyaAdi();

        // Alıcı hazır değilse aktarımı reddet.
        if (!karsiHazirMi()) {
            reddedildi = true;
            return false;
        }

        // Dosyayı sunucu tarafında kaydetmeye başla.
        String ad = dosyaAlici.basla(
                dosyaAdi.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        System.out.println(
                "[DOSYA] " + etiket.get()
                        + ": Dosya aktarımı başladı (" + ad + ").");

        // Aktarım boyunca kullanılacak alıcıyı sabitle.
        Alici karsi = yonlendirici.karsisi(sahip);

        if (karsi == null || !karsi.hazirMi()) {
            dosyaAlici.close();
            reddedildi = true;
            return false;
        }

        // Gönderen ve alıcıyı istemciden gelen UUID ile kaydet.
        if (!yonlendirici.aktarimKaydet(
                yeniAktarimId,
                sahip,
                karsi)) {

            dosyaAlici.close();
            reddedildi = true;
            return false;
        }

        // Alıcıya aynı UUID ve dosya adını birlikte gönder.
        byte[] yeniMeta = metaOlustur(yeniAktarimId, dosyaAdi);

        if (yonlendirici.ilet(
                karsi,
                MessageType.FILE_META,
                yeniMeta)) {

            hedef = karsi;
            aktarimId = yeniAktarimId;
            reddedildi = false;
            return true;
        }

        // META iletilemediyse aktarımı iptal et.
        yonlendirici.aktarimIptalEt(yeniAktarimId, sahip);
        dosyaAlici.close();

        reddedildi = true;
        return false;
    }

    /**
     * Bir dosya parçasını çözer, sunucuya kaydeder ve alıcıya iletir.
     */
    boolean parca(Kanal kanal, byte[] sifreliVeri)
            throws IOException, GeneralSecurityException, DosyaHatasi {

        // Reddedilmiş olsa bile mesajı çözerek sıra numarasını ilerlet.
        byte[] parca = kanal.coz(
                MessageType.FILE_CHUNK,
                sifreliVeri);

        if (reddedildi) {
            return true;
        }

        dosyaAlici.yaz(parca);

        return ilet(MessageType.FILE_CHUNK, parca);
    }

    /**
     * Dosya aktarımını tamamlar.
     * ACK gelene kadar Yonlendirici içindeki aktarım kaydı korunur.
     */
    boolean bitir(Kanal kanal, byte[] sifreliVeri)
            throws IOException, GeneralSecurityException, DosyaHatasi {

        // Reddedilmiş olsa bile FILE_END mesajını çöz.
        byte[] bitisVerisi = kanal.coz(
                MessageType.FILE_END,
                sifreliVeri);

        if (reddedildi) {
            reddedildi = false;
            return true;
        }

        DosyaAlici.Kayit kayit = dosyaAlici.bitir();

        System.out.println(
                "[DOSYA] " + etiket.get()
                        + ": Dosya sunucuya kaydedildi.");

        System.out.println("       Dosya yolu : " + kayit.yol());
        System.out.println("       Dosya boyutu: " + kayit.boyut() + " bayt");

        boolean sorunsuz = ilet(MessageType.FILE_END, bitisVerisi);

        if (!sorunsuz && aktarimId != null) {
            yonlendirici.aktarimIptalEt(aktarimId, sahip);
        }

        // ACK rotası Yonlendirici içinde tutulur.
        // Bu oturumun geçici aktarım bilgileri temizlenir.
        hedef = null;
        aktarimId = null;

        return sorunsuz;
    }

    /**
     * Bağlantı kapanırken yarım kalan dosyayı kapatır ve siler.
     */
    void kapat() {
        if (aktarimId != null) {
            yonlendirici.aktarimIptalEt(aktarimId, sahip);
            aktarimId = null;
        }

        hedef = null;
        dosyaAlici.close();
    }

    private boolean karsiHazirMi() {
        Alici karsi = yonlendirici.karsisi(sahip);
        return karsi != null && karsi.hazirMi();
    }

    /**
     * Sabitlenen alıcıya iletir.
     * Alıcı yoksa veya iletim başarısızsa false döner.
     */
    private boolean ilet(MessageType tip, byte[] veri) {

        Alici alici = hedef;

        if (alici == null) {
            return false;
        }

        if (yonlendirici.ilet(alici, tip, veri)) {
            return true;
        }

        if (aktarimId != null) {
            yonlendirici.aktarimIptalEt(aktarimId, sahip);
        }

        dosyaAlici.close();

        aktarimId = null;
        hedef = null;
        reddedildi = true;
        return false;
    }

    /**
     * FILE_META içinden UUID ve dosya adını okur.
     * Format: writeUTF(transferId), writeUTF(dosyaAdi).
     */
    private static Meta metaOku(byte[] veri) throws IOException {

        try (DataInputStream dis = new DataInputStream(
                new ByteArrayInputStream(veri))) {

            String transferId = dis.readUTF();
            String dosyaAdi = dis.readUTF();

            UUID uuid = UUID.fromString(transferId);

            // UUID'nin standart biçimde gönderildiğini doğrula.
            if (!uuid.toString().equals(transferId)) {
                throw new IOException("Aktarım UUID biçimi geçersiz.");
            }

            if (dosyaAdi.isBlank() || dis.available() != 0) {
                throw new IOException("Geçersiz FILE_META verisi.");
            }

            return new Meta(uuid, dosyaAdi);

        } catch (IllegalArgumentException e) {
            throw new IOException("Geçersiz aktarım UUID değeri.", e);
        }
    }

    /**
     * Alıcıya gönderilecek FILE_META verisini oluşturur.
     */
    private static byte[] metaOlustur(
            UUID aktarimId,
            String dosyaAdi) throws IOException {

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try (DataOutputStream dos = new DataOutputStream(baos)) {
            dos.writeUTF(aktarimId.toString());
            dos.writeUTF(dosyaAdi);
        }

        return baos.toByteArray();
    }
}
