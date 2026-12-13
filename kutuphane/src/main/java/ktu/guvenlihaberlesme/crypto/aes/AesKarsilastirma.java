package ktu.guvenlihaberlesme.crypto.aes;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Rapordaki "Manuel AES" bolumu icin: ayni girdiyi hem bizim AES'imizle hem JDK ile sifreleyip
 * ciktilari yan yana yazar. Sonra padding, calisma modu ve IV yuzunden neden farkli
 * ciktilar gorulebilecegini orneklerle gosterir.
 *
 * Calistirma (depo kokunde):
 *   ./mvnw -q -pl kutuphane compile exec:java -Dexec.mainClass=ktu.guvenlihaberlesme.crypto.aes.AesKarsilastirma
 */
public final class AesKarsilastirma {

    private static final HexFormat HEX = HexFormat.of();

    public static void main(String[] args) throws GeneralSecurityException {
        Aes128BlockCipher manuel = new ManualAes128();
        Aes128BlockCipher jdk = new JdkAes128();

        System.out.println("=== 1) Tek blok, ayni anahtar ve ayni girdi ===");
        // FIPS 197 dokumanindaki resmi ornek (Ek C.1)
        tekBlok("FIPS 197 C.1 ornegi",
                HEX.parseHex("000102030405060708090a0b0c0d0e0f"),
                HEX.parseHex("00112233445566778899aabbccddeeff"),
                manuel, jdk);
        // Tam 16 karakterlik bir metin
        tekBlok("16 karakterlik metin",
                "kriptoloji-2026!".getBytes(StandardCharsets.US_ASCII),
                "Merhaba Dunya!!!".getBytes(StandardCharsets.US_ASCII),
                manuel, jdk);

        System.out.println("=== 2) Rastgele 1000 blok ===");
        rastgeleBloklar(manuel, jdk, 1000);

        byte[] anahtar = "kriptoloji-2026!".getBytes(StandardCharsets.US_ASCII);

        System.out.println("=== 3) Padding: 16'nin kati olmayan mesaj ===");
        padding(anahtar, "Merhaba".getBytes(StandardCharsets.UTF_8), manuel);

        System.out.println("=== 4) Mod: ayni iki blok ECB'de ayni cikar ===");
        ecbTekrar(anahtar, manuel);

        System.out.println("=== 5) IV: CBC'de ayni mesaj her seferinde farkli cikar ===");
        cbcIv(anahtar);
    }

    private static void tekBlok(String baslik, byte[] anahtar, byte[] blok,
                                Aes128BlockCipher manuel, Aes128BlockCipher jdk) {
        byte[] m = manuel.encryptBlock(anahtar, blok);
        byte[] j = jdk.encryptBlock(anahtar, blok);
        byte[] geriCozulen = manuel.decryptBlock(anahtar, m);

        System.out.println(baslik);
        System.out.println("  anahtar     : " + HEX.formatHex(anahtar));
        System.out.println("  duz metin   : " + HEX.formatHex(blok));
        System.out.println("  manuel AES  : " + HEX.formatHex(m));
        System.out.println("  JDK AES     : " + HEX.formatHex(j));
        System.out.println("  ayni mi?    : " + (Arrays.equals(m, j) ? "EVET" : "HAYIR"));
        System.out.println("  geri cozuldu: " + (Arrays.equals(geriCozulen, blok) ? "EVET" : "HAYIR"));
        System.out.println();
    }

    private static void rastgeleBloklar(Aes128BlockCipher manuel, Aes128BlockCipher jdk, int adet) {
        SecureRandom rastgele = new SecureRandom();
        int ayni = 0;
        for (int i = 0; i < adet; i++) {
            byte[] anahtar = new byte[16];
            byte[] blok = new byte[16];
            rastgele.nextBytes(anahtar);
            rastgele.nextBytes(blok);
            if (Arrays.equals(manuel.encryptBlock(anahtar, blok), jdk.encryptBlock(anahtar, blok))) {
                ayni++;
            }
        }
        System.out.println("  " + adet + " blogun " + ayni + " tanesinde manuel ve JDK ciktisi ayni");
        System.out.println();
    }

    /**
     * AES sadece 16 baytlik blok sifreler. "Merhaba" 7 bayt, o yuzden doldurulmasi gerekir.
     * PKCS#7'de eksik bayt sayisi kadar, o sayinin degeriyle doldurulur (9 eksik -> 9 tane 0x09).
     * JDK'de bunun adi "PKCS5Padding"; 16 baytlik blokta ikisi ayni sey.
     */
    private static void padding(byte[] anahtar, byte[] mesaj, Aes128BlockCipher manuel)
            throws GeneralSecurityException {
        int eksik = 16 - (mesaj.length % 16);
        byte[] dolu = Arrays.copyOf(mesaj, mesaj.length + eksik);
        Arrays.fill(dolu, mesaj.length, dolu.length, (byte) eksik);

        byte[] m = manuel.encryptBlock(anahtar, dolu);

        Cipher ecbPadding = Cipher.getInstance("AES/ECB/PKCS5Padding");
        ecbPadding.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(anahtar, "AES"));
        byte[] j = ecbPadding.doFinal(mesaj);

        System.out.println("  mesaj (" + mesaj.length + " bayt)    : " + HEX.formatHex(mesaj));
        System.out.println("  PKCS#7 ile dolu  : " + HEX.formatHex(dolu));
        System.out.println("  manuel AES       : " + HEX.formatHex(m));
        System.out.println("  JDK ECB/PKCS5    : " + HEX.formatHex(j));
        System.out.println("  ayni mi?         : " + (Arrays.equals(m, j) ? "EVET" : "HAYIR"));
        System.out.println("  Not: JDK'yi NoPadding ile cagirsaydik 7 baytlik mesaji hic kabul etmezdi;");
        System.out.println("  iki taraf farkli padding kullanirsa ciktilar da farkli olur.");
        System.out.println();
    }

    /** ECB'de her blok ayri ayri sifrelenir, bu yuzden ayni duz blok hep ayni sifreli blogu verir. */
    private static void ecbTekrar(byte[] anahtar, Aes128BlockCipher manuel) {
        byte[] blok = "AYNI BLOK AYNI!!".getBytes(StandardCharsets.US_ASCII);
        byte[] c1 = manuel.encryptBlock(anahtar, blok);
        byte[] c2 = manuel.encryptBlock(anahtar, blok);
        System.out.println("  1. blok: " + HEX.formatHex(c1));
        System.out.println("  2. blok: " + HEX.formatHex(c2));
        System.out.println("  Desen gizlenmiyor; bu yuzden iletisimde ECB yerine CBC gibi bir mod kullanilir.");
        System.out.println();
    }

    /**
     * CBC'de her blok, sifrelenmeden once bir onceki sifreli blokla XOR'lanir. Ilk blok icin
     * rastgele bir IV kullanilir. IV her seferinde degistigi icin ayni mesaj farkli cikar;
     * cozerken ayni IV gerektiginden IV sifreli verinin basina eklenip gonderilir.
     */
    private static void cbcIv(byte[] anahtar) throws GeneralSecurityException {
        byte[] mesaj = "Merhaba".getBytes(StandardCharsets.UTF_8);
        SecureRandom rastgele = new SecureRandom();
        for (int i = 1; i <= 2; i++) {
            byte[] iv = new byte[16];
            rastgele.nextBytes(iv);
            Cipher cbc = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cbc.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(anahtar, "AES"), new IvParameterSpec(iv));
            System.out.println("  " + i + ". deneme IV  : " + HEX.formatHex(iv));
            System.out.println("  " + i + ". deneme cikti: " + HEX.formatHex(cbc.doFinal(mesaj)));
        }
        System.out.println("  Ayni anahtar ve ayni mesaj, ama IV farkli oldugu icin cikti farkli.");
        System.out.println("  Manuel ve kutuphaneli CBC'yi karsilastirirken ayni IV verilmesi gerekir.");
    }
}
