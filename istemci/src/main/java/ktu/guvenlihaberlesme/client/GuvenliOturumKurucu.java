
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;

public final class GuvenliOturumKurucu {

    private static final String IMZA_BAGLAMI = "KTU-GUVENLI-HABERLESME-KEX-V1";
    private static final Path ACIK_ANAHTAR_DOSYASI = Path.of("kimlik", "sunucu-mldsa.pub");

    private final TrustedServerKey sunucuAnahtari;

    public GuvenliOturumKurucu(String beklenenParmakIzi) throws IOException, GeneralSecurityException {

        sunucuAnahtari = TrustedServerKey.load(ACIK_ANAHTAR_DOSYASI);
        String parmakIzi = sunucuAnahtari.fingerprint();

        System.out.println("[+] Sunucu açık anahtarının parmak izi: " + parmakIzi);

        if (beklenenParmakIzi == null || beklenenParmakIzi.isBlank()) {
            throw new GeneralSecurityException("Sunucu parmak izi girilmedi. Güvenli bağlantı kurulamaz.");
        }

        if (!beklenenParmakIzi.trim().equalsIgnoreCase(parmakIzi)) {
            throw new GeneralSecurityException( "Sunucu parmak izi eşleşmedi! Beklenen: " + beklenenParmakIzi + " | Gelen: " + parmakIzi);
        }

        System.out.println("[+] Sunucu parmak izi doğrulandı.");
    }

    public SecretKey anahtarKur(ClientConnection baglanti, ClientConfig config, String istemciKimligi,
            String hedefKimligi, KeyExchange keyExchange) throws IOException, GeneralSecurityException {
        Cerceve.Mesaj mesaj = baglanti.mesajOku();

        if (mesaj.tip() == MessageType.ERROR) {
            throw new IOException(new String(mesaj.veri(), StandardCharsets.UTF_8));
        }
        if (mesaj.tip() != MessageType.KEX_INIT) {
            throw new IOException("KEX_INIT bekleniyordu: " + mesaj.tip());
        }

        ImzaliKex imzaliKex = imzaliKexCoz(mesaj.veri());
        byte[] transcript = imzalanacakVeriyiOlustur(config, istemciKimligi, hedefKimligi, baglanti.helloVerisi(),imzaliKex.kexVerisi());

        if (!sunucuAnahtari.verify(transcript, imzaliKex.imza())) {
            throw new GeneralSecurityException("Sunucunun ML-DSA-65 imzası doğrulanamadı.");
        }

        System.out.println("[+] Sunucu imzası doğrulandı.");

        KeyExchange.ClientResult sonuc = keyExchange.respond(imzaliKex.kexVerisi());

        if (sonuc == null || sonuc.replyMessage() == null || sonuc.aesKey() == null) {
            throw new GeneralSecurityException("Anahtar değişimi geçerli sonuç üretmedi.");
        }

        baglanti.mesajGonder(MessageType.KEX_PAYLOAD, sonuc.replyMessage());

        Cerceve.Mesaj ack = baglanti.mesajOku();

        if (ack.tip() == MessageType.ERROR) {
            throw new IOException(new String(ack.veri(), StandardCharsets.UTF_8));
        }
        if (ack.tip() != MessageType.ACK) {
            throw new IOException("ACK bekleniyordu: " + ack.tip());
        }

        byte[] anahtar = sonuc.aesKey().getEncoded();
        if (anahtar == null || anahtar.length != 16) {
            throw new GeneralSecurityException("AES-128 anahtarı 16 bayt olmalıdır.");
        }

        System.out.println("[+] AES-128 oturum anahtarı kuruldu.");
        return sonuc.aesKey();
    }

    private static ImzaliKex imzaliKexCoz(byte[] veri) throws IOException {
        try (DataInputStream akis = new DataInputStream(new ByteArrayInputStream(veri))) {
            if (akis.available() < 8) {
                throw new IOException("İmzalı KEX mesajı eksik.");
            }

            int kexUzunlugu = akis.readInt();
            if (kexUzunlugu <= 0 || kexUzunlugu > akis.available() - 4) {
                throw new IOException("KEX veri uzunluğu geçersiz.");
            }

            byte[] kexVerisi = new byte[kexUzunlugu];
            akis.readFully(kexVerisi);

            int imzaUzunlugu = akis.readInt();
            if (imzaUzunlugu != TrustedServerKey.SIGNATURE_BYTES || akis.available() != imzaUzunlugu) {
                throw new IOException("ML-DSA-65 imza boyutu geçersiz.");
            }

            byte[] imza = new byte[imzaUzunlugu];
            akis.readFully(imza);
            return new ImzaliKex(kexVerisi, imza);
        }
    }

    private static byte[] imzalanacakVeriyiOlustur(ClientConfig config, String istemciKimligi, String hedefKimligi,
            byte[] helloVerisi, byte[] kexVerisi) throws IOException {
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

    private record ImzaliKex(byte[] kexVerisi, byte[] imza) {
    }
}
