package ktu.guvenlihaberlesme.crypto.mac;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class HkdfTest {

    private static final HexFormat HEX = HexFormat.of();

    /** RFC 5869, test durumu 1. */
    @Test
    void matchesRfc5869Case1() {
        byte[] ikm = HmacSha256Test.tekrar(0x0b, 22);
        byte[] tuz = HEX.parseHex("000102030405060708090a0b0c");
        byte[] bilgi = HEX.parseHex("f0f1f2f3f4f5f6f7f8f9");

        byte[] prk = Hkdf.extract(tuz, ikm);
        assertArrayEquals(HEX.parseHex("077709362c2e32df0ddc3f0dc47bba6390b6c73bb50f9c3122ec844ad7c2b3e5"), prk);
        assertArrayEquals(HEX.parseHex("3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf"
                + "34007208d5b887185865"), Hkdf.expand(prk, bilgi, 42));
    }

    /** RFC 5869, test durumu 3: tuz ve bilgi boş. */
    @Test
    void matchesRfc5869Case3() {
        byte[] ikm = HmacSha256Test.tekrar(0x0b, 22);
        byte[] prk = Hkdf.extract(null, ikm);
        assertArrayEquals(HEX.parseHex("19ef24a32c717b167f33a91d6f648bdf96596776afdb6377ac434c1c293ccb04"), prk);
        assertArrayEquals(HEX.parseHex("8da4e775a563c18f715f802a063c5a31b8a11f5c5ee1879ec3454e5f3c738d2d"
                + "9d201395faa4b61a96c8"), Hkdf.expand(prk, new byte[0], 42));
    }

    /** Aynı hesap JDK'nin HmacSHA256'sıyla adım adım yapıldığında aynı sonuç çıkmalı. */
    @Test
    void matchesStepsComputedWithJdkMac() throws Exception {
        byte[] tuz = HEX.parseHex("a1b2c3");
        byte[] ikm = HEX.parseHex("00112233445566778899aabbccddeeff");
        byte[] bilgi = HEX.parseHex("0102");

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(tuz, "HmacSHA256"));
        byte[] prk = mac.doFinal(ikm);

        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        ByteArrayOutputStream okm = new ByteArrayOutputStream();
        byte[] t = new byte[0];
        for (int i = 1; i <= 3; i++) {
            mac.update(t);
            mac.update(bilgi);
            mac.update((byte) i);
            t = mac.doFinal();
            okm.writeBytes(t);
        }
        byte[] beklenen = java.util.Arrays.copyOf(okm.toByteArray(), 80);
        assertArrayEquals(beklenen, Hkdf.turet(tuz, ikm, bilgi, 80));
    }

    @Test
    void rejectsInvalidLength() {
        byte[] prk = new byte[32];
        assertThrows(IllegalArgumentException.class, () -> Hkdf.expand(prk, new byte[0], 0));
        assertThrows(IllegalArgumentException.class, () -> Hkdf.expand(prk, new byte[0], 255 * 32 + 1));
    }
}
