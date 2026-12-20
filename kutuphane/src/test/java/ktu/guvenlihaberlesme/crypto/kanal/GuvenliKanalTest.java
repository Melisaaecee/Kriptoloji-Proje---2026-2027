package ktu.guvenlihaberlesme.crypto.kanal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.AEADBadTagException;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.aes.ManualAes128;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.crypto.kex.KexMethod;
import ktu.guvenlihaberlesme.protocol.MessageType;
import org.junit.jupiter.api.Test;

class GuvenliKanalTest {

    private static final SecureRandom RNG = new SecureRandom();

    private final SecretKey anahtar = rastgeleAnahtar();
    private final GuvenliKanal istemci = GuvenliKanal.istemci(anahtar);
    private final GuvenliKanal sunucu = GuvenliKanal.sunucu(anahtar);

    GuvenliKanalTest() throws InvalidKeyException {
    }

    @Test
    void roundTripsInBothDirections() throws Exception {
        for (int i = 0; i < 5; i++) {
            byte[] mesaj = utf8("istemciden " + i);
            assertArrayEquals(mesaj, sunucu.coz(MessageType.TEXT_MSG, istemci.sifrele(MessageType.TEXT_MSG, mesaj)));
            byte[] cevap = utf8("sunucudan " + i);
            assertArrayEquals(cevap, istemci.coz(MessageType.TEXT_MSG, sunucu.sifrele(MessageType.TEXT_MSG, cevap)));
        }
    }

    @Test
    void handlesEmptyAndChunkSizedData() throws Exception {
        byte[] parca = new byte[64 * 1024];
        RNG.nextBytes(parca);
        assertArrayEquals(new byte[0], sunucu.coz(MessageType.ACK, istemci.sifrele(MessageType.ACK, new byte[0])));
        assertArrayEquals(parca, sunucu.coz(MessageType.FILE_CHUNK, istemci.sifrele(MessageType.FILE_CHUNK, parca)));
    }

    @Test
    void sameMessageEncryptsDifferently() throws Exception {
        byte[] mesaj = utf8("ayni mesaj");
        assertFalse(Arrays.equals(istemci.sifrele(MessageType.TEXT_MSG, mesaj),
                istemci.sifrele(MessageType.TEXT_MSG, mesaj)));
    }

    @Test
    void rejectsAnyFlippedBit() throws Exception {
        byte[] gonderilen = istemci.sifrele(MessageType.TEXT_MSG, utf8("1000 TL gonder"));
        // IV, şifreli blok ve etiket bölgelerinden birer bayt.
        for (int konum : new int[] {0, 20, gonderilen.length - 1}) {
            GuvenliKanal taze = GuvenliKanal.sunucu(anahtar);
            byte[] bozuk = gonderilen.clone();
            bozuk[konum] ^= 0x01;
            assertThrows(AEADBadTagException.class, () -> taze.coz(MessageType.TEXT_MSG, bozuk));
        }
    }

    @Test
    void rejectsReplay() throws Exception {
        byte[] gonderilen = istemci.sifrele(MessageType.TEXT_MSG, utf8("bir kez"));
        sunucu.coz(MessageType.TEXT_MSG, gonderilen);
        assertThrows(AEADBadTagException.class, () -> sunucu.coz(MessageType.TEXT_MSG, gonderilen));
    }

    @Test
    void rejectsReorderingAndDroppedMessages() throws Exception {
        byte[] birinci = istemci.sifrele(MessageType.FILE_CHUNK, utf8("parca 1"));
        byte[] ikinci = istemci.sifrele(MessageType.FILE_CHUNK, utf8("parca 2"));
        assertThrows(AEADBadTagException.class, () -> sunucu.coz(MessageType.FILE_CHUNK, ikinci));
        assertArrayEquals(utf8("parca 1"), sunucu.coz(MessageType.FILE_CHUNK, birinci));
    }

    @Test
    void rejectsChangedMessageType() throws Exception {
        byte[] gonderilen = istemci.sifrele(MessageType.TEXT_MSG, utf8("metin"));
        assertThrows(AEADBadTagException.class, () -> sunucu.coz(MessageType.FILE_CHUNK, gonderilen));
    }

    @Test
    void rejectsReflectionToSender() throws Exception {
        GuvenliKanal ikinciIstemciUcu = GuvenliKanal.istemci(anahtar);
        byte[] gonderilen = istemci.sifrele(MessageType.TEXT_MSG, utf8("yansit"));
        assertThrows(AEADBadTagException.class, () -> ikinciIstemciUcu.coz(MessageType.TEXT_MSG, gonderilen));
    }

    @Test
    void rejectsWrongKeyAndMalformedLength() throws Exception {
        GuvenliKanal baskaAnahtar = GuvenliKanal.sunucu(rastgeleAnahtar());
        byte[] gonderilen = istemci.sifrele(MessageType.TEXT_MSG, utf8("gizli"));
        assertThrows(AEADBadTagException.class, () -> baskaAnahtar.coz(MessageType.TEXT_MSG, gonderilen));
        assertThrows(AEADBadTagException.class, () -> sunucu.coz(MessageType.TEXT_MSG, new byte[10]));
        assertThrows(AEADBadTagException.class,
                () -> sunucu.coz(MessageType.TEXT_MSG, Arrays.copyOf(gonderilen, gonderilen.length - 1)));
    }

    @Test
    void failedMessageDoesNotAdvanceCounter() throws Exception {
        byte[] gonderilen = istemci.sifrele(MessageType.TEXT_MSG, utf8("dogru"));
        byte[] bozuk = gonderilen.clone();
        bozuk[17] ^= 0x01;
        assertThrows(AEADBadTagException.class, () -> sunucu.coz(MessageType.TEXT_MSG, bozuk));
        assertArrayEquals(utf8("dogru"), sunucu.coz(MessageType.TEXT_MSG, gonderilen));
    }

    @Test
    void manualAndJdkAesInteroperate() throws Exception {
        GuvenliKanal manuel = GuvenliKanal.olustur(anahtar, GuvenliKanal.Taraf.ISTEMCI, new ManualAes128());
        GuvenliKanal jdk = GuvenliKanal.olustur(anahtar, GuvenliKanal.Taraf.SUNUCU, new JdkAes128());
        byte[] mesaj = utf8("manuel AES ile sifrelendi, JDK AES ile cozuldu");
        assertArrayEquals(mesaj, jdk.coz(MessageType.TEXT_MSG, manuel.sifrele(MessageType.TEXT_MSG, mesaj)));
    }

    @Test
    void worksWithEveryKeyExchangeMethod() throws Exception {
        for (KexMethod yontem : KexMethod.values()) {
            KeyExchange kex = yontem.create();
            KeyExchange.ServerSide sunucuUcu = kex.startServer();
            KeyExchange.ClientResult istemciSonucu = kex.respond(sunucuUcu.publicMessage());
            GuvenliKanal i = GuvenliKanal.istemci(istemciSonucu.aesKey());
            GuvenliKanal s = GuvenliKanal.sunucu(sunucuUcu.complete(istemciSonucu.replyMessage()));
            byte[] mesaj = utf8(yontem.name());
            assertArrayEquals(mesaj, s.coz(MessageType.TEXT_MSG, i.sifrele(MessageType.TEXT_MSG, mesaj)), yontem.name());
        }
    }

    @Test
    void derivesSeparateKeys() throws Exception {
        OturumAnahtarlari a = OturumAnahtarlari.turet(anahtar);
        assertEquals(16, a.sifrelemeAnahtari().length);
        assertEquals(32, a.macAnahtari().length);
        assertFalse(Arrays.equals(anahtar.getEncoded(), a.sifrelemeAnahtari()));
        assertFalse(Arrays.equals(a.sifrelemeAnahtari(), Arrays.copyOf(a.macAnahtari(), 16)));
        assertArrayEquals(a.macAnahtari(), OturumAnahtarlari.turet(anahtar).macAnahtari());
        assertThrows(InvalidKeyException.class,
                () -> OturumAnahtarlari.turet(new SecretKeySpec(new byte[32], "AES")));
    }

    private static SecretKey rastgeleAnahtar() {
        byte[] b = new byte[16];
        RNG.nextBytes(b);
        return new SecretKeySpec(b, "AES");
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }
}
