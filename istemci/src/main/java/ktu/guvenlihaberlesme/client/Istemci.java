
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Scanner;

/**
 * Istemci uygulamasinin giris noktasi.
 *
 * Yapilandirma ayarlarini alir, sunucuya baglanir,
 * HELLO mesajini gonderir ve secilen moda gore
 * anahtar degisimi surecini baslatir.
 */
public class Istemci {

    public static void main(String[] args) {

        try (Scanner scanner = new Scanner(System.in)) {

            // 1. Istemci ayarlarini al.
            ClientConfig config =
                    ClientConfig.argumanlardanVeyaKonsoldanOlustur(
                            args,
                            scanner
                    );

            ayarlariYazdir(config);

            // 2. Guvenli modda anahtar degisimi nesnesini olustur.
            KeyExchange keyExchange = null;

            if (config.getAnahtarYontemi() != null) {
                keyExchange = config.getAnahtarYontemi().create();

                System.out.println(
                        "\nKEX yontemi: " + keyExchange.name()
                );
            }

            // 3. Sunucuya baglan.
            try (ClientConnection baglanti =
                         ClientConnection.baglan(config)) {

                System.out.println("\nSunucuya baglanti kuruldu.");

                // 4. HELLO mesajini gonder.
                baglanti.helloGonder(config);

                System.out.println("HELLO mesaji gonderildi.");

                // 5. Sunucudan ilk yaniti oku.
                Cerceve.Mesaj yanit = baglanti.cerceveOku();

                yanitiKontrolEt(yanit);

                // 6. Guvenli modda anahtar degisimini gerceklestir.
                SecretKey oturumAnahtari = null;

                if (keyExchange != null) {
                    oturumAnahtari = anahtarDegisiminiBaslat(
                            baglanti,
                            keyExchange
                    );
                }

                if (oturumAnahtari != null) {
                    System.out.println(
                            "\nAES oturum anahtari basariyla olusturuldu."
                    );
                }

                System.out.println(
                        "\nIstemci baglanti islemleri tamamlandi."
                );

                // TODO:
                // Burada metin mesajlasma ve dosya aktarim dongusu
                // gerceklestirilecek.
            }

        } catch (IllegalArgumentException e) {

            System.err.println(
                    "Yapilandirma hatasi: " + e.getMessage()
            );

        } catch (IOException e) {

            System.err.println(
                    "Baglanti veya iletisim hatasi: " + e.getMessage()
            );

        } catch (GeneralSecurityException e) {

            System.err.println(
                    "Kriptografik islem hatasi: " + e.getMessage()
            );

        } catch (Exception e) {

            System.err.println(
                    "Beklenmeyen hata: " + e.getMessage()
            );
        }
    }

    /**
     * Istemci yapilandirma bilgilerini ekrana yazdirir.
     */
    private static void ayarlariYazdir(ClientConfig config) {

        System.out.println("\n================================");
        System.out.println(" Guvenli Haberlesme Istemcisi");
        System.out.println("================================");

        System.out.println(
                "Sunucu: "
                        + config.getSunucuHost()
                        + ":"
                        + config.getSunucuPort()
        );

        System.out.println(
                "Istemci kimligi: "
                        + config.getIstemciKimligi()
        );

        System.out.println(
                "Hedef kimligi: "
                        + config.getHedefKimligi()
        );

        System.out.println(
                "Calisma modu: " + config.getMod()
        );

        if (config.getAnahtarYontemi() != null) {
            System.out.println(
                    "Anahtar yontemi: "
                            + config.getAnahtarYontemi()
            );
        }
    }

    /**
     * Sunucudan gelen ilk mesaji kontrol eder.
     */
    private static void yanitiKontrolEt(Cerceve.Mesaj yanit)
            throws IOException {

        System.out.println("\n--- Sunucu Yaniti ---");
        System.out.println("Mesaj turu: " + yanit.tip());

        String veri = new String(
                yanit.veri(),
                StandardCharsets.UTF_8
        );

        switch (yanit.tip()) {

            case SERVER_HELLO -> {
                System.out.println("Sunucu tanitimi alindi.");
                System.out.println("Yanıt: " + veri);
            }

            case ERROR -> throw new IOException(
                    "Sunucu hata bildirdi: " + veri
            );

            case KEX_INIT -> {
                // KEX_INIT mesajinin anahtar degisim metoduna
                // aktarilmasi icin burada hata firlatmiyoruz.
                System.out.println("Sunucu KEX_INIT gonderdi.");
            }

            default -> throw new IOException(
                    "Beklenmeyen sunucu mesaji: " + yanit.tip()
            );
        }
    }

    /**
     * Sunucudan gelen KEX_INIT verisini kullanarak
     * istemci tarafinda anahtar degisimini gerceklestirir.
     */
    private static SecretKey anahtarDegisiminiBaslat(
            ClientConnection baglanti,
            KeyExchange keyExchange
    ) throws IOException, GeneralSecurityException {

        System.out.println("\nAnahtar degisimi baslatiliyor...");

        // Sunucunun KEX_INIT mesajini gondermesi beklenir.
        // Ilk mesaj zaten KEX_INIT ise yeniden okumadan kullanilmalidir.
        Cerceve.Mesaj mesaj = baglanti.cerceveOku();

        if (mesaj.tip() != MessageType.KEX_INIT) {
            throw new IOException(
                    "KEX_INIT bekleniyordu ancak "
                            + mesaj.tip() + " alindi."
            );
        }

        // Sunucunun gonderdigi acik anahtar / parametre verisi.
        KeyExchange.ClientResult sonuc =
                keyExchange.respond(mesaj.veri());

        // Istemcinin anahtar degisim yanitini gonder.
        baglanti.cerceveGonder(
                new Cerceve.Mesaj(
                        MessageType.KEX_PAYLOAD,
                        sonuc.replyMessage()
                )
        );

        System.out.println("KEX_PAYLOAD mesaji gonderildi.");

        // Olusturulan AES oturum anahtarini dondur.
        return sonuc.aesKey();
    }
}
