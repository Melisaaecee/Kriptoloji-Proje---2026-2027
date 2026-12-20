
package ktu.guvenlihaberlesme.server.session;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.spec.SecretKeySpec;

import ktu.guvenlihaberlesme.crypto.kanal.GuvenliKanal;
import ktu.guvenlihaberlesme.crypto.sig.ServerIdentity;
import ktu.guvenlihaberlesme.protocol.MessageType;

/**
 * Bir istemciyle el sıkışma: HELLO, SERVER_HELLO ve güvenli modda imzalı KEX_INIT,
 * KEX_PAYLOAD ve ACK. Bitince haberleşme kanalı (güvensiz ya da güvenli) hazır olur.
 */
final class ElSikisma {

    private static final String IMZA_BAGLAMI = "KTU-GUVENLI-HABERLESME-KEX-V1";

    private final Gonderici gonderici;
    private final ServerIdentity sunucuKimligi;

    private volatile Kanal kanal;
    private AnahtarKurulumu kurulum;
    private String kimlik;
    private String karsiKimlik;

    ElSikisma(Gonderici gonderici, ServerIdentity sunucuKimligi) {
        this.gonderici = gonderici;
        this.sunucuKimligi = sunucuKimligi;
    }

    /** El sıkışma bitti mi, yani kanal hazır mı? */
    boolean tamam() {
        return kanal != null;
    }

    Kanal kanal() {
        return kanal;
    }

    /**
     * HELLO işlenir.
     * Güvensiz modda kanal hemen hazırdır; güvenlide imzalı KEX_INIT gönderilir.
     */
    void hello(byte[] veri, String kimlik, String karsiKimlik)
            throws IOException, ProtokolHatasi, GeneralSecurityException {

        if (kanal != null || kurulum != null) {
            throw new ProtokolHatasi("HELLO tekrar gönderilemez");
        }

        this.kimlik = kimlik;
        this.karsiKimlik = karsiKimlik;

        HelloMesaji hello = HelloMesaji.coz(veri);

        System.out.println(
                "[EL SIKIŞMA] " + kimlik + ": "
                + (hello.guvenli()
                        ? "Güvenli mod seçildi (" + hello.yontem() + ")."
                        : "Güvensiz mod seçildi."));

        // Önce istemciye kendi kimliğini ve karşı istemciyi bildir.
        gonderici.gonder(
                MessageType.SERVER_HELLO,
                ("SERVER=OK;ID=" + kimlik + ";TARGET=" + karsiKimlik)
                        .getBytes(StandardCharsets.UTF_8));

        if (!hello.guvenli()) {
            kanal = Kanal.duz();
            return;
        }

        kurulum = new AnahtarKurulumu(hello.yontem());

        // Sunucunun geçici anahtar değişimi verisi, ML-DSA-65 ile imzalanıp gönderilir.
        byte[] kexVerisi = kurulum.baslat();

        gonderici.gonder(
                MessageType.KEX_INIT,
                imzaliKexMesaji(veri, hello, kexVerisi));
    }

    /**
     * İstemcinin KEX_PAYLOAD mesajıyla anahtar kurulumu tamamlanır.
     * Önce el sıkışma ACK'si gönderilir, ardından güvenli kanal oluşturulur.
     */
    void anahtarTamamla(byte[] istemciMesaji)
            throws IOException, ProtokolHatasi, GeneralSecurityException {

        if (kurulum == null || kanal != null) {
            throw new ProtokolHatasi("Beklenmeyen KEX_PAYLOAD");
        }

        AnahtarKurulumu.Sonuc sonuc = kurulum.tamamla(istemciMesaji);
        AnahtarKurulumu.Olcum o = sonuc.olcum();

        System.out.printf(
                "[KEX] %s: %s anahtar değişimi tamamlandı.%n"
                + "      Üretim süresi  : %.2f ms%n"
                + "      Sunucu verisi  : %d bayt%n"
                + "      Tamamlama      : %.2f ms%n"
                + "      İstemci verisi : %d bayt%n",
                kimlik,
                o.yontem(),
                o.uretimMs(),
                o.sunucuMesajiBayt(),
                o.tamamlamaMs(),
                o.istemciMesajiBayt());

        kurulum = null;

        /*
         * Bu ACK el sıkışma ACK'sidir.
         * Güvenli kanal henüz etkinleştirilmediği için şifresiz gönderilir.
         */
        gonderici.gonder(MessageType.ACK, new byte[0]);

        // KEX sonucundaki 16 baytlık AES anahtarını SecretKey olarak hazırla.
        SecretKeySpec anahtar = new SecretKeySpec(
                sonuc.anahtar(),
                "AES");

        // Sunucu tarafı için güvenli haberleşme kanalını oluştur.
        kanal = Kanal.guvenli(GuvenliKanal.sunucu(anahtar));
    }

    /**
     * İmzalanan veri: protokol bağlamı, yöntem, iki kimlik,
     * istemcinin ham HELLO verisi ve KEX verisi.
     *
     * Dönüş biçimi:
     * [4 bayt KEX uzunluğu][KEX verisi]
     * [4 bayt imza uzunluğu][ML-DSA-65 imzası].
     */
    private byte[] imzaliKexMesaji(
            byte[] helloVerisi,
            HelloMesaji hello,
            byte[] kexVerisi)
            throws IOException, GeneralSecurityException {

        ByteArrayOutputStream transcriptBuffer = new ByteArrayOutputStream();

        try (DataOutputStream transcript =
                new DataOutputStream(transcriptBuffer)) {

            transcript.writeUTF(IMZA_BAGLAMI);
            transcript.writeUTF(hello.yontem().name());
            transcript.writeUTF(kimlik);
            transcript.writeUTF(karsiKimlik);

            transcript.writeInt(helloVerisi.length);
            transcript.write(helloVerisi);

            transcript.writeInt(kexVerisi.length);
            transcript.write(kexVerisi);
        }

        byte[] imzalanacakVeri = transcriptBuffer.toByteArray();

        // Aynı ServerIdentity nesnesi birden fazla oturumda kullanılıyor.
        byte[] imza;

        synchronized (sunucuKimligi) {
            imza = sunucuKimligi.sign(imzalanacakVeri);
        }

        ByteArrayOutputStream sonucBuffer = new ByteArrayOutputStream();

        try (DataOutputStream sonuc = new DataOutputStream(sonucBuffer)) {

            sonuc.writeInt(kexVerisi.length);
            sonuc.write(kexVerisi);

            sonuc.writeInt(imza.length);
            sonuc.write(imza);
        }

        return sonucBuffer.toByteArray();
    }
}
