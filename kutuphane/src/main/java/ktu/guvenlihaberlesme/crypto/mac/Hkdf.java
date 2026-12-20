package ktu.guvenlihaberlesme.crypto.mac;

import java.io.ByteArrayOutputStream;

/**
 * HKDF-SHA256 (RFC 5869): bir anahtar malzemesinden birbirinden bağımsız alt anahtarlar türetir.
 * {@link HmacSha256} üzerine kurulur (JDK 17'de hazır HKDF yoktur).
 *
 * <pre>
 *   PRK  = HMAC(tuz, girdi)                         (extract)
 *   T(i) = HMAC(PRK, T(i-1) || bilgi || i)          (expand, T(0) boş)
 *   çıktı = T(1) || T(2) || ... ilk uzunluk baytı
 * </pre>
 */
public final class Hkdf {

    private static final int AZAMI_UZUNLUK = 255 * HmacSha256.ETIKET_BAYT;

    private Hkdf() {
    }

    /** Extract adımı. Tuz verilmezse (null ya da boş) 32 sıfır bayt kullanılır. */
    public static byte[] extract(byte[] tuz, byte[] girdi) {
        byte[] t = (tuz == null || tuz.length == 0) ? new byte[HmacSha256.ETIKET_BAYT] : tuz;
        return HmacSha256.hesapla(t, girdi);
    }

    /** Expand adımı. Aynı PRK'dan farklı {@code bilgi} ile bağımsız anahtarlar çıkar. */
    public static byte[] expand(byte[] prk, byte[] bilgi, int uzunluk) {
        if (uzunluk < 1 || uzunluk > AZAMI_UZUNLUK) {
            throw new IllegalArgumentException("HKDF çıktı uzunluğu 1.." + AZAMI_UZUNLUK + " olmalı: " + uzunluk);
        }
        ByteArrayOutputStream cikti = new ByteArrayOutputStream(uzunluk);
        byte[] onceki = new byte[0];
        for (int i = 1; cikti.size() < uzunluk; i++) {
            onceki = HmacSha256.hesapla(prk, onceki, bilgi, new byte[] {(byte) i});
            cikti.write(onceki, 0, Math.min(onceki.length, uzunluk - cikti.size()));
        }
        return cikti.toByteArray();
    }

    /** extract + expand. */
    public static byte[] turet(byte[] tuz, byte[] girdi, byte[] bilgi, int uzunluk) {
        return expand(extract(tuz, girdi), bilgi, uzunluk);
    }
}
