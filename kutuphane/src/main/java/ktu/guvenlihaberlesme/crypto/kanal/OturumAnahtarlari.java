package ktu.guvenlihaberlesme.crypto.kanal;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.util.Arrays;
import javax.crypto.SecretKey;
import ktu.guvenlihaberlesme.crypto.aes.Aes128BlockCipher;
import ktu.guvenlihaberlesme.crypto.mac.HmacSha256;
import ktu.guvenlihaberlesme.crypto.mac.Hkdf;

/**
 * Anahtar değişiminin verdiği 16 baytlık oturum anahtarından HKDF-SHA256 ile iki ayrı anahtar türetir:
 * AES-128 şifreleme anahtarı (16 bayt) ve HMAC-SHA256 anahtarı (32 bayt).
 *
 * <p>Aynı anahtarı hem şifrelemede hem MAC'te kullanmak iki yapı arasında beklenmedik etkileşime yol
 * açabilir; bu yüzden her amaç için farklı {@code bilgi} etiketiyle ayrı anahtar çıkarılır. Dört
 * anahtar değişimi yöntemi aynı {@code KeyExchange} arayüzünü kullandığı için türetme hepsinde aynıdır
 * (RSA'da ortak sır yoktur; istemcinin ürettiği 16 bayt doğrudan girdi olur).
 */
public final class OturumAnahtarlari {

    static final int MAC_ANAHTARI_BAYT = HmacSha256.ETIKET_BAYT;

    private static final byte[] TUZ = etiket("KTU-GH/oturum-anahtarlari/v1");
    private static final byte[] SIFRELEME_BILGISI = etiket("AES-128-CBC sifreleme");
    private static final byte[] MAC_BILGISI = etiket("HMAC-SHA256 dogrulama");

    private final byte[] sifreleme;
    private final byte[] mac;

    private OturumAnahtarlari(byte[] sifreleme, byte[] mac) {
        this.sifreleme = sifreleme;
        this.mac = mac;
    }

    /** Anahtar değişiminin sonucundan ({@code aesKey()} / {@code complete(..)}) iki anahtarı türetir. */
    public static OturumAnahtarlari turet(SecretKey oturumAnahtari) throws InvalidKeyException {
        byte[] girdi = oturumAnahtari == null ? null : oturumAnahtari.getEncoded();
        if (girdi == null || girdi.length != Aes128BlockCipher.KEY_BYTES) {
            throw new InvalidKeyException("Oturum anahtarı 16 bayt olmalı");
        }
        byte[] prk = Hkdf.extract(TUZ, girdi);
        OturumAnahtarlari sonuc = new OturumAnahtarlari(
                Hkdf.expand(prk, SIFRELEME_BILGISI, Aes128BlockCipher.KEY_BYTES),
                Hkdf.expand(prk, MAC_BILGISI, MAC_ANAHTARI_BAYT));
        Arrays.fill(prk, (byte) 0);
        Arrays.fill(girdi, (byte) 0);
        return sonuc;
    }

    /** AES-128 şifreleme anahtarı (16 bayt, kopya). */
    public byte[] sifrelemeAnahtari() {
        return sifreleme.clone();
    }

    /** HMAC-SHA256 anahtarı (32 bayt, kopya). */
    public byte[] macAnahtari() {
        return mac.clone();
    }

    private static byte[] etiket(String metin) {
        return metin.getBytes(StandardCharsets.US_ASCII);
    }
}
