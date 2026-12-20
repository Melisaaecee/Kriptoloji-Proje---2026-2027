package ktu.guvenlihaberlesme.crypto.mac;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Kütüphanesiz HMAC-SHA256 (RFC 2104, FIPS 198-1).
 *
 * <p>Yalnızca SHA-256 özet fonksiyonu JDK'den alınır; HMAC yapısı burada kurulur:
 * <pre>
 *   K0   = anahtar 64 bayttan uzunsa SHA-256(anahtar), sonra sağı sıfırla 64 bayta tamamlanır
 *   HMAC = SHA-256( (K0 XOR opad) || SHA-256( (K0 XOR ipad) || mesaj ) )
 *   ipad = 0x36 tekrarı, opad = 0x5c tekrarı
 * </pre>
 *
 * <p>Çıktı, JDK'nin {@code Mac.getInstance("HmacSHA256")} çıktısıyla aynıdır (testlerde karşılaştırılır).
 */
public final class HmacSha256 {

    /** SHA-256'nın iç blok boyu. */
    public static final int BLOK_BAYT = 64;
    /** HMAC-SHA256 etiket boyu. */
    public static final int ETIKET_BAYT = 32;

    private static final byte IPAD = 0x36;
    private static final byte OPAD = 0x5c;

    private HmacSha256() {
    }

    /** Parçaların art arda eklenmiş hâli üzerinden HMAC-SHA256 hesaplar. */
    public static byte[] hesapla(byte[] anahtar, byte[]... parcalar) {
        byte[] k0 = blokAnahtari(anahtar);

        MessageDigest ic = sha256();
        ic.update(xor(k0, IPAD));
        for (byte[] parca : parcalar) {
            ic.update(parca);
        }
        byte[] icOzet = ic.digest();

        MessageDigest dis = sha256();
        dis.update(xor(k0, OPAD));
        dis.update(icOzet);

        Arrays.fill(k0, (byte) 0);
        return dis.digest();
    }

    /** Etiketi sabit sürede karşılaştırır; zamanlama farkından etiket tahmin edilemez. */
    public static boolean dogrula(byte[] anahtar, byte[] etiket, byte[]... parcalar) {
        return MessageDigest.isEqual(hesapla(anahtar, parcalar), etiket);
    }

    /** RFC 2104: uzun anahtar önce özetlenir, ardından 64 bayta sıfırla tamamlanır. */
    private static byte[] blokAnahtari(byte[] anahtar) {
        byte[] k = anahtar.length > BLOK_BAYT ? sha256().digest(anahtar) : anahtar;
        return Arrays.copyOf(k, BLOK_BAYT);
    }

    private static byte[] xor(byte[] k0, byte sabit) {
        byte[] sonuc = new byte[BLOK_BAYT];
        for (int i = 0; i < BLOK_BAYT; i++) {
            sonuc[i] = (byte) (k0[i] ^ sabit);
        }
        return sonuc;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 her JDK'de bulunmalı", e);
        }
    }
}
