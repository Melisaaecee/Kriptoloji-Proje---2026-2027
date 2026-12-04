package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.kex.KexMethod;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

/**
 * İstemcinin çalışma ayarlarını tutar ve doğrular.
 * Sunucu adresi, port, çalışma modu, anahtar kurulum yöntemi ve
 * kaynak/hedef istemci kimliklerini içerir.
 */
public class ClientConfig {

    public enum Mod {
        GUVENSIZ,
        GUVENLI;

        public static Mod parse(String deger) {
            if (deger == null || deger.isBlank()) {
                throw new IllegalArgumentException("Mod boş olamaz.");
            }
            return switch (deger.trim().toUpperCase(Locale.ROOT)) {
                case "GUVENSIZ", "UNSAFE", "1" -> GUVENSIZ;
                case "GUVENLI", "SAFE", "2" -> GUVENLI;
                default -> throw new IllegalArgumentException("Geçersiz mod: " + deger);
            };
        }
    }

    private static final String VARSAYILAN_HOST = "127.0.0.1";
    private static final int VARSAYILAN_PORT = 5000;
    private static final String VARSAYILAN_KIMLIK = "istemci-1";
    private static final String VARSAYILAN_HEDEF = "istemci-2";

    private static final Set<String> GECERLI_ARGUMANLAR = Set.of(
            "--host", "--port", "--mode", "--kex", "--id", "--target"
    );

    private final String sunucuHost;
    private final int sunucuPort;
    private final Mod mod;
    private final KexMethod anahtarYontemi;
    private final String istemciKimligi;
    private final String hedefKimligi;

    /**
     * Yapılandırma nesnesini oluşturur ve gelen değerleri doğrular.
     */
    public ClientConfig(
            String sunucuHost,
            int sunucuPort,
            Mod mod,
            KexMethod anahtarYontemi,
            String istemciKimligi,
            String hedefKimligi
    ) {
        if (sunucuHost == null || sunucuHost.isBlank()) {
            throw new IllegalArgumentException("Sunucu adresi boş olamaz.");
        }
        if (sunucuPort < 1 || sunucuPort > 65535) {
            throw new IllegalArgumentException("Geçersiz port numarası: " + sunucuPort);
        }
        if (mod == null) {
            throw new IllegalArgumentException("Çalışma modu boş olamaz.");
        }
        if (mod == Mod.GUVENLI && anahtarYontemi == null) {
            throw new IllegalArgumentException("GÜVENLİ mod için anahtar yöntemi seçilmelidir.");
        }
        if (mod == Mod.GUVENSIZ && anahtarYontemi != null) {
            throw new IllegalArgumentException("GÜVENSİZ modda anahtar yöntemi kullanılamaz.");
        }

        this.sunucuHost = sunucuHost.trim();
        this.sunucuPort = sunucuPort;
        this.mod = mod;
        this.anahtarYontemi = anahtarYontemi;
        this.istemciKimligi = bosSaVarsayilan(istemciKimligi, VARSAYILAN_KIMLIK);
        this.hedefKimligi = bosSaVarsayilan(hedefKimligi, VARSAYILAN_HEDEF);

        if (this.istemciKimligi.equals(this.hedefKimligi)) {
            throw new IllegalArgumentException("İstemci ve hedef kimliği aynı olamaz.");
        }
    }

    /**
     * Komut satırı argümanlarını okur, eksik kalan alanları konsoldan tamamlar.
     */
    public static ClientConfig argumanlardanVeyaKonsoldanOlustur(
            String[] args,
            Scanner scanner
    ) {
        if (scanner == null) {
            throw new IllegalArgumentException("Scanner nesnesi boş olamaz.");
        }

        Map<String, String> argMap = argumanlariAyristir(args);

        String host = argMap.containsKey("--host")
                ? argMap.get("--host")
                : varsayilanliOku(scanner, "Sunucu IP / adresi", VARSAYILAN_HOST);

        int port = argMap.containsKey("--port")
                ? portuAyristir(argMap.get("--port"))
                : portuAyristir(varsayilanliOku(scanner, "Sunucu portu", String.valueOf(VARSAYILAN_PORT)));

        Mod mod = argMap.containsKey("--mode")
                ? Mod.parse(argMap.get("--mode"))
                : Mod.parse(varsayilanliOku(scanner, "Mod (1: GUVENSIZ, 2: GUVENLI)", "1"));

        KexMethod kex = null;
        if (mod == Mod.GUVENLI) {
            kex = argMap.containsKey("--kex")
                    ? kexParse(argMap.get("--kex"))
                    : kexParse(varsayilanliOku(
                            scanner,
                            "Anahtar yöntemi (1: RSA_2048, 2: DH_2048, 3: ECDH_P256, 4: ML_KEM_768)",
                            "1"
                    ));
        } else if (argMap.containsKey("--kex")) {
            throw new IllegalArgumentException("GÜVENSİZ modda --kex parametresi kullanılamaz.");
        }

        String kimlik = argMap.containsKey("--id")
                ? argMap.get("--id")
                : varsayilanliOku(scanner, "Bu istemcinin kimliği", VARSAYILAN_KIMLIK);

        String hedef = argMap.containsKey("--target")
                ? argMap.get("--target")
                : varsayilanliOku(scanner, "Hedef istemcinin kimliği", VARSAYILAN_HEDEF);

        return new ClientConfig(host, port, mod, kex, kimlik, hedef);
    }

    /**
     * Kullanıcı girdisini {@link KexMethod} değerine dönüştürür.
     */
    public static KexMethod kexParse(String deger) {
        if (deger == null || deger.isBlank()) {
            throw new IllegalArgumentException("Anahtar yöntemi boş olamaz.");
        }

        String norm = deger.trim()
                .toUpperCase(Locale.ROOT)
                .replace("-", "")
                .replace("_", "");

        return switch (norm) {
            case "RSA2048", "RSA", "1" -> KexMethod.RSA_2048;
            case "DH2048", "DH", "DIFFIEHELLMAN", "DIFFIEHELLMAN2048", "2" -> KexMethod.DH_2048;
            case "ECDH", "ECDHP256", "ECC", "3" -> KexMethod.ECDH_P256;
            case "MLKEM768", "MLKEM", "KYBER", "KYBER768", "4" -> KexMethod.ML_KEM_768;
            default -> throw new IllegalArgumentException("Geçersiz anahtar yöntemi: " + deger);
        };
    }

    private static Map<String, String> argumanlariAyristir(String[] args) {
        if (args == null) {
            throw new IllegalArgumentException("Argüman dizisi boş olamaz.");
        }

        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            String anahtar = args[i];

            if (anahtar == null || !anahtar.startsWith("--")) {
                throw new IllegalArgumentException("Geçersiz argüman: " + anahtar);
            }
            if (!GECERLI_ARGUMANLAR.contains(anahtar)) {
                throw new IllegalArgumentException("Bilinmeyen parametre: " + anahtar);
            }
            if (map.containsKey(anahtar)) {
                throw new IllegalArgumentException("Parametre birden fazla kullanılamaz: " + anahtar);
            }
            if (i + 1 >= args.length || args[i + 1] == null || args[i + 1].startsWith("--")) {
                throw new IllegalArgumentException("Parametre için değer girilmelidir: " + anahtar);
            }

            map.put(anahtar, args[++i]);
        }
        return map;
    }

    private static int portuAyristir(String deger) {
        try {
            return Integer.parseInt(deger.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Port sayısal bir değer olmalıdır: " + deger, e);
        }
    }

    private static String varsayilanliOku(Scanner scanner, String etiket, String varsayilan) {
        System.out.printf("%s [%s]: ", etiket, varsayilan);
        if (!scanner.hasNextLine()) {
            return varsayilan;
        }
        String giris = scanner.nextLine().trim();
        return giris.isEmpty() ? varsayilan : giris;
    }

    private static String bosSaVarsayilan(String deger, String varsayilan) {
        return (deger == null || deger.isBlank()) ? varsayilan : deger.trim();
    }

    public String getSunucuHost() {
        return sunucuHost;
    }

    public int getSunucuPort() {
        return sunucuPort;
    }

    public Mod getMod() {
        return mod;
    }

    public KexMethod getAnahtarYontemi() {
        return anahtarYontemi;
    }

    public String getIstemciKimligi() {
        return istemciKimligi;
    }

    public String getHedefKimligi() {
        return hedefKimligi;
    }
}