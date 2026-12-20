
package ktu.guvenlihaberlesme.server;

/**
 * Sunucunun komut satırı ayarları.
 * Kullanım: --port 5000
 */
record SunucuAyarlari(int port) {

    static final int VARSAYILAN_PORT = 5000;

    static SunucuAyarlari coz(String[] args) {
        int port = VARSAYILAN_PORT;

        for (int i = 0; i < args.length; i++) {
            String anahtar = args[i];

            if (i + 1 >= args.length) {
                throw new IllegalArgumentException(
                        "Parametre için değer girilmelidir: " + anahtar);
            }

            String deger = args[++i];

            switch (anahtar) {
                case "--port" -> port = portAyristir(deger);
                default -> throw new IllegalArgumentException(
                        "Bilinmeyen parametre: " + anahtar);
            }
        }

        return new SunucuAyarlari(port);
    }

    private static int portAyristir(String deger) {
        try {
            int port = Integer.parseInt(deger.trim());

            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException(
                        "Port 1-65535 arasında olmalı: " + port);
            }

            return port;

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Port sayısal bir değer olmalı: " + deger);
        }
    }
}
