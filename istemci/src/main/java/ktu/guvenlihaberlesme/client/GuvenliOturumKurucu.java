
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.crypto.sig.TrustedServerKey;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;

import javax.crypto.SecretKey;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.function.Consumer;

/**
 * İstemcinin güvenli oturum kurulumunu yönetir.
 */
public final class GuvenliOturumKurucu {

    private static final String IMZA_BAGLAMI =
            "KTU-GUVENLI-HABERLESME-KEX-V1";

    private static final String ACIK_ANAHTAR_KAYNAGI =
            "/ktu/guvenlihaberlesme/client/sunucu-mldsa.pub";

    private static final String BEKLENEN_PARMAK_IZI =
            "2b:86:4d:f3:d9:f8:d4:8d:87:2d:92:e8:35:9a:da:30";

    private final TrustedServerKey sunucuAnahtari;
    private final KonsolCiktiYonetici konsolCiktiYonetici;
    private final Consumer<String> bildirim;

    /**
     * Açık anahtarı uygulama kaynaklarından yükler.
     */
    private static TrustedServerKey sunucuAnahtariniYukle()
            throws IOException, GeneralSecurityException {

        try (InputStream akis =
                     GuvenliOturumKurucu.class.getResourceAsStream(
                             ACIK_ANAHTAR_KAYNAGI)) {

            if (akis == null) {
                throw new IOException(
                        "Sunucu açık anahtar kaynağı bulunamadı: "
                                + ACIK_ANAHTAR_KAYNAGI);
            }

            TrustedServerKey anahtar =
                    TrustedServerKey.fromBytes(akis.readAllBytes());

            String parmakIzi = anahtar.fingerprint();

            if (!BEKLENEN_PARMAK_IZI.equals(parmakIzi)) {
                throw new GeneralSecurityException(
                        "Sunucu açık anahtarı beklenen parmak iziyle "
                                + "eşleşmiyor. Beklenen: "
                                + BEKLENEN_PARMAK_IZI
                                + " | Gelen: " + parmakIzi);
            }

            return anahtar;
        }
    }

    /**
     * Terminal istemcisi için.
     */
    public GuvenliOturumKurucu()
            throws IOException, GeneralSecurityException {

        this.konsolCiktiYonetici = new KonsolCiktiYonetici();
        this.bildirim = null;

        sunucuAnahtari = sunucuAnahtariniYukle();

        konsolCiktiYonetici.sunucuAnahtariYuklendi(
                sunucuAnahtari.fingerprint());
    }

    /**
     * JavaFX gibi arayüzler için.
     */
    public GuvenliOturumKurucu(Consumer<String> bildirim)
            throws IOException, GeneralSecurityException {

        this.konsolCiktiYonetici = null;
        this.bildirim = bildirim;

        sunucuAnahtari = sunucuAnahtariniYukle();

        bildir(
                "Sunucu açık anahtarı yüklendi. Parmak izi: "
                        + sunucuAnahtari.fingerprint());
    }

    /**
     * Sunucu imzasını doğrular ve KEX işlemini tamamlar.
     */
    public SecretKey anahtarKur(
            ClientConnection baglanti,
            ClientConfig config,
            String istemciKimligi,
            String hedefKimligi,
            KeyExchange keyExchange)
            throws IOException, GeneralSecurityException {

        Cerceve.Mesaj mesaj = baglanti.mesajOku();

        if (mesaj.tip() == MessageType.ERROR) {
            throw new IOException(
                    new String(mesaj.veri(), StandardCharsets.UTF_8));
        }

        if (mesaj.tip() != MessageType.KEX_INIT) {
            throw new IOException(
                    "KEX_INIT bekleniyordu: " + mesaj.tip());
        }

        ImzaliKex imzaliKex = imzaliKexCoz(mesaj.veri());

        byte[] transcript = imzalanacakVeriyiOlustur(
                config,
                istemciKimligi,
                hedefKimligi,
                baglanti.helloVerisi(),
                imzaliKex.kexVerisi());

        if (!sunucuAnahtari.verify(
                transcript, imzaliKex.imza())) {

            throw new GeneralSecurityException(
                    "Sunucunun ML-DSA-65 imzası doğrulanamadı.");
        }

        if (konsolCiktiYonetici != null) {
            konsolCiktiYonetici.sunucuImzasiDogrulandi();
        } else {
            bildir("Sunucunun ML-DSA-65 imzası doğrulandı.");
        }

        KeyExchange.ClientResult sonuc =
                keyExchange.respond(imzaliKex.kexVerisi());

        if (sonuc == null
                || sonuc.replyMessage() == null
                || sonuc.aesKey() == null) {

            throw new GeneralSecurityException(
                    "Anahtar değişimi geçerli sonuç üretmedi.");
        }

        baglanti.mesajGonder(
                MessageType.KEX_PAYLOAD,
                sonuc.replyMessage());

        Cerceve.Mesaj ack = baglanti.mesajOku();

        if (ack.tip() == MessageType.ERROR) {
            throw new IOException(
                    new String(ack.veri(), StandardCharsets.UTF_8));
        }

        if (ack.tip() != MessageType.ACK) {
            throw new IOException(
                    "ACK bekleniyordu: " + ack.tip());
        }

        byte[] anahtar = sonuc.aesKey().getEncoded();

        if (anahtar == null || anahtar.length != 16) {
            throw new GeneralSecurityException(
                    "AES-128 anahtarı 16 bayt olmalıdır.");
        }

        if (konsolCiktiYonetici != null) {
            konsolCiktiYonetici.oturumAnahtariKuruldu();
        } else {
            bildir("Güvenli oturum anahtarı oluşturuldu.");
        }

        return sonuc.aesKey();
    }

    private void bildir(String mesaj) {
        if (bildirim != null) {
            bildirim.accept(mesaj);
        }
    }

    private static ImzaliKex imzaliKexCoz(byte[] veri)
            throws IOException {

        try (DataInputStream akis = new DataInputStream(
                new ByteArrayInputStream(veri))) {

            if (akis.available() < 8) {
                throw new IOException(
                        "İmzalı KEX mesajı eksik.");
            }

            int kexUzunlugu = akis.readInt();

            if (kexUzunlugu <= 0
                    || kexUzunlugu > akis.available() - 4) {

                throw new IOException(
                        "KEX veri uzunluğu geçersiz.");
            }

            byte[] kexVerisi = new byte[kexUzunlugu];
            akis.readFully(kexVerisi);

            int imzaUzunlugu = akis.readInt();

            if (imzaUzunlugu != TrustedServerKey.SIGNATURE_BYTES
                    || akis.available() != imzaUzunlugu) {

                throw new IOException(
                        "ML-DSA-65 imza boyutu geçersiz.");
            }

            byte[] imza = new byte[imzaUzunlugu];
            akis.readFully(imza);

            return new ImzaliKex(kexVerisi, imza);
        }
    }

    private static byte[] imzalanacakVeriyiOlustur(
            ClientConfig config,
            String istemciKimligi,
            String hedefKimligi,
            byte[] helloVerisi,
            byte[] kexVerisi) throws IOException {

        ByteArrayOutputStream tampon = new ByteArrayOutputStream();

        try (DataOutputStream akis = new DataOutputStream(tampon)) {

            akis.writeUTF(IMZA_BAGLAMI);
            akis.writeUTF(config.getAnahtarYontemi().name());
            akis.writeUTF(istemciKimligi);
            akis.writeUTF(hedefKimligi);

            akis.writeInt(helloVerisi.length);
            akis.write(helloVerisi);

            akis.writeInt(kexVerisi.length);
            akis.write(kexVerisi);
        }

        return tampon.toByteArray();
    }

    private record ImzaliKex(
            byte[] kexVerisi,
            byte[] imza) {
    }
}
