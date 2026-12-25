
package ktu.guvenlihaberlesme.ui.servis;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;

public class ParolaServisi {

    private static final Path AYAR_DOSYASI =
            Path.of("ayarlar", "sunucu-guvenlik.properties");

    private static final int SALT_UZUNLUGU = 16;
    private static final int HASH_UZUNLUGU = 256;
    private static final int ITERASYON = 600_000;

    private final SecureRandom secureRandom = new SecureRandom();

    public boolean parolaDahaOnceBelirlenmisMi() {
        if (!Files.isRegularFile(AYAR_DOSYASI)) {
            return false;
        }

        Properties ayarlar = ayarlariOku();

        return ayarlar.getProperty("passwordHash") != null
                && ayarlar.getProperty("salt") != null;
    }

    public void parolaBelirle(char[] parola)
            throws GeneralSecurityException, IOException {

        if (parolaDahaOnceBelirlenmisMi()) {
            throw new IllegalStateException(
                    "Sunucu paroladi daha once belirlenmis."
            );
        }

        byte[] salt = new byte[SALT_UZUNLUGU];
        secureRandom.nextBytes(salt);

        byte[] hash = hashOlustur(parola, salt);

        Properties ayarlar = new Properties();

        ayarlar.setProperty(
                "passwordHash",
                Base64.getEncoder().encodeToString(hash)
        );

        ayarlar.setProperty(
                "salt",
                Base64.getEncoder().encodeToString(salt)
        );

        Files.createDirectories(AYAR_DOSYASI.getParent());

        try (var cikti = Files.newOutputStream(AYAR_DOSYASI)) {
            ayarlar.store(cikti, "Sunucu guvenlik ayarlari");
        }
    }

    public boolean parolaDogruMu(char[] parola)
            throws GeneralSecurityException {

        if (!parolaDahaOnceBelirlenmisMi()) {
            return false;
        }

        Properties ayarlar = ayarlariOku();

        byte[] kayitliHash = Base64.getDecoder().decode(
                ayarlar.getProperty("passwordHash")
        );

        byte[] salt = Base64.getDecoder().decode(
                ayarlar.getProperty("salt")
        );

        byte[] girilenHash = hashOlustur(parola, salt);

        return MessageDigest.isEqual(kayitliHash, girilenHash);
    }

    private byte[] hashOlustur(char[] parola, byte[] salt)
            throws GeneralSecurityException {

        PBEKeySpec spec = new PBEKeySpec(
                parola,
                salt,
                ITERASYON,
                HASH_UZUNLUGU
        );

        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(
                    "PBKDF2WithHmacSHA256"
            );

            return factory.generateSecret(spec).getEncoded();

        } finally {
            spec.clearPassword();
        }
    }

    private Properties ayarlariOku() {
        Properties ayarlar = new Properties();

        try (var girdi = Files.newInputStream(AYAR_DOSYASI)) {
            ayarlar.load(girdi);
            return ayarlar;

        } catch (IOException e) {
            throw new IllegalStateException("Sunucu guvenlik ayarlari okunamadi.",e
            );
        }
    }
}
