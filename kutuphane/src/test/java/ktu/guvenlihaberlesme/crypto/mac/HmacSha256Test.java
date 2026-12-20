package ktu.guvenlihaberlesme.crypto.mac;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class HmacSha256Test {

    private static final HexFormat HEX = HexFormat.of();

    /** RFC 4231, test durumları 1, 2, 3, 4, 6, 7 (5 kesilmiş çıktı olduğu için dışarıda). */
    @Test
    void matchesRfc4231Vectors() {
        vektor(tekrar(0x0b, 20), ascii("Hi There"),
                "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7");
        vektor(ascii("Jefe"), ascii("what do ya want for nothing?"),
                "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843");
        vektor(tekrar(0xaa, 20), tekrar(0xdd, 50),
                "773ea91e36800e46854db8ebd09181a72959098b3ef8c122d9635514ced565fe");
        vektor(HEX.parseHex("0102030405060708090a0b0c0d0e0f10111213141516171819"), tekrar(0xcd, 50),
                "82558a389a443c0ea4cc819899f2083a85f0faa3e578f8077a2e3ff46729665b");
        vektor(tekrar(0xaa, 131), ascii("Test Using Larger Than Block-Size Key - Hash Key First"),
                "60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54");
        vektor(tekrar(0xaa, 131), ascii("This is a test using a larger than block-size key and a larger than "
                        + "block-size data. The key needs to be hashed before being used by the HMAC algorithm."),
                "9b09ffa71b942fcb27635fbcd5b0e944bfdc63644f0713938a7f51535c3a35e2");
    }

    /** Elle yazılan HMAC, JDK'nin HmacSHA256'sıyla aynı çıktıyı vermeli (AES karşılaştırmasıyla aynı fikir). */
    @Test
    void matchesJdkForRandomInputs() throws Exception {
        SecureRandom random = new SecureRandom();
        Mac jdk = Mac.getInstance("HmacSHA256");
        for (int i = 0; i < 500; i++) {
            byte[] anahtar = new byte[1 + random.nextInt(150)]; // 64'ten kısa, eşit ve uzun anahtarlar
            byte[] veri = new byte[random.nextInt(300)];
            random.nextBytes(anahtar);
            random.nextBytes(veri);
            jdk.init(new SecretKeySpec(anahtar, "HmacSHA256"));
            assertArrayEquals(jdk.doFinal(veri), HmacSha256.hesapla(anahtar, veri));
        }
    }

    @Test
    void partsAreConcatenated() {
        byte[] anahtar = ascii("anahtar");
        assertArrayEquals(HmacSha256.hesapla(anahtar, ascii("merhaba dunya")),
                HmacSha256.hesapla(anahtar, ascii("merhaba"), ascii(" "), ascii("dunya")));
    }

    @Test
    void verifyRejectsChangedTag() {
        byte[] anahtar = ascii("anahtar");
        byte[] veri = ascii("veri");
        byte[] etiket = HmacSha256.hesapla(anahtar, veri);
        assertTrue(HmacSha256.dogrula(anahtar, etiket, veri));
        etiket[31] ^= 1;
        assertFalse(HmacSha256.dogrula(anahtar, etiket, veri));
        assertFalse(HmacSha256.dogrula(anahtar, Arrays.copyOf(etiket, 16), veri));
    }

    private static void vektor(byte[] anahtar, byte[] veri, String beklenen) {
        assertArrayEquals(HEX.parseHex(beklenen), HmacSha256.hesapla(anahtar, veri));
    }

    static byte[] tekrar(int deger, int adet) {
        byte[] b = new byte[adet];
        Arrays.fill(b, (byte) deger);
        return b;
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}
