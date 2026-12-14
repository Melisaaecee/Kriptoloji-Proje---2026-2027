package ktu.guvenlihaberlesme.server;

import java.util.Locale;

/**
 * Sunucunun komut satırı ayarları.
 * Kullanım: --port 5000 --aes manuel|jdk
 */
record SunucuAyarlari(int port, AesTuru aes) {

    /** Blok şifresi seçimi: MANUEL kütüphanesiz AES, JDK karşılaştırma ve yedek için. */
    enum AesTuru { MANUEL, JDK }

    static final int VARSAYILAN_PORT = 5000;
    static final AesTuru VARSAYILAN_AES = AesTuru.MANUEL;

    static SunucuAyarlari coz(String[] args) {
        int port = VARSAYILAN_PORT;
        AesTuru aes = VARSAYILAN_AES;
        for (int i = 0; i < args.length; i++) {
            String anahtar = args[i];
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("Parametre için değer girilmelidir: " + anahtar);
            }
            String deger = args[++i];
            switch (anahtar) {
                case "--port" -> port = portAyristir(deger);
                case "--aes" -> aes = aesAyristir(deger);
                default -> throw new IllegalArgumentException("Bilinmeyen parametre: " + anahtar);
            }
        }
        return new SunucuAyarlari(port, aes);
    }

    private static int portAyristir(String deger) {
        try {
            int port = Integer.parseInt(deger.trim());
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Port 1-65535 arasında olmalı: " + port);
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Port sayısal bir değer olmalı: " + deger);
        }
    }

    private static AesTuru aesAyristir(String deger) {
        return switch (deger.trim().toLowerCase(Locale.ROOT)) {
            case "manuel" -> AesTuru.MANUEL;
            case "jdk" -> AesTuru.JDK;
            default -> throw new IllegalArgumentException("--aes değeri manuel ya da jdk olmalı: " + deger);
        };
    }
}