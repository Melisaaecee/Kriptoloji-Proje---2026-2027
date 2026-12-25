
package ktu.guvenlihaberlesme.server;

import java.io.IOException;
import java.util.Scanner;
import java.net.BindException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.function.Consumer;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.crypto.sig.ServerIdentity;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;
import ktu.guvenlihaberlesme.server.session.Oturum;
import ktu.guvenlihaberlesme.server.session.OturumAyarlari;

public class Sunucu {

    private static final OturumAyarlari AYARLAR = new OturumAyarlari(
            Path.of("alinan"),
            50L * 1024 * 1024,
            30_000);

    // Sunucunun yaşam döngüsü
    private volatile ServerSocket sunucuSoketi;
    private volatile boolean calisiyor;
    private Thread kabulThread;

    // Sunucuya ait ortak bağlantı yöneticisi
    private final Yonlendirici yonlendirici = new Yonlendirici();

    // Oturum numarası
    private int sayac = 1;

    // Sunucunun kalıcı ML-DSA kimliği
    private ServerIdentity sunucuKimligi;
    // Sunucu olaylarını dinleyen arayüz bileşeni.
    private volatile Consumer<String> olayDinleyicisi = mesaj -> {
    };

    /**
     * Sunucu olaylarını dinleyecek bileşeni belirler.
     */
    public void olayDinleyicisiAta(Consumer<String> dinleyici) {
        olayDinleyicisi = dinleyici != null ? dinleyici : mesaj -> {
        };
    }

    /**
     * Olayı hem terminale hem arayüz dinleyicisine iletir.
     */
    private void logYaz(String mesaj) {
        System.out.println(mesaj);
        olayDinleyicisi.accept(mesaj);
    }

    /**
     * Sunucuyu belirtilen portta başlatır.
     */
    public synchronized void baslat(int port)
            throws IOException, GeneralSecurityException {

        if (calisiyor) {
            throw new IllegalStateException("Sunucu zaten çalışıyor.");
        }

        sunucuKimligi = ServerIdentity.loadOrCreate(
                Path.of("kimlik/sunucu-mldsa.key"),
                Path.of("kimlik/sunucu-mldsa.pub"));

        sunucuSoketi = new ServerSocket(port);
        calisiyor = true;

        kabulThread = new Thread(
                this::baglantiKabulDongusu,
                "sunucu-baglanti-kabul");

        kabulThread.start();

        baslangicBilgileriniYaz(port);
    }

    /**
     * Sunucu başlangıç bilgilerini gösterir.
     */
    private void baslangicBilgileriniYaz(int port) {

        logYaz("");
        logYaz("==================================================");
        logYaz("             GÜVENLİ HABERLEŞME SUNUCUSU");
        logYaz("==================================================");

        logYaz("");
        logYaz("[ KİMLİK DOĞRULAMA ]");
        logYaz("  Algoritma : ML-DSA-65");
        logYaz("  Durum     : Başarılı");
        logYaz("  Parmak İzi: "
                + sunucuKimligi.publicKey().fingerprint());

        logYaz("");
        logYaz("[ SUNUCU YAPILANDIRMASI ]");
        logYaz("  Durum          : Çalışıyor");
        logYaz("  Port           : " + port);
        logYaz("  İstemci Limiti : " + Yonlendirici.KAPASITE);
        logYaz("  AES            : MANUEL");
        logYaz("  Mod            : CBC");
        logYaz("  Dolgulama      : PKCS7");

        logYaz("");
        logYaz("[ BAĞLANTI ADRESLERİ ]");
        adresleriYazdir(port);

        logYaz("");
        logYaz("==================================================");
        logYaz("       İSTEMCİLERDEN BAĞLANTI BEKLENİYOR");
        logYaz("==================================================");
    }

    /**
     * İstemcilerin bağlanabileceği IPv4 adreslerini gösterir.
     */
    private void adresleriYazdir(int port) {

        try {
            for (NetworkInterface ag : Collections.list(NetworkInterface.getNetworkInterfaces())) {

                if (!ag.isUp() || ag.isLoopback()) {
                    continue;
                }

                for (InetAddress adres : Collections.list(ag.getInetAddresses())) {

                    if (adres instanceof Inet4Address) {
                        logYaz("  " + adres.getHostAddress()
                                + ":" + port
                                + " (" + ag.getDisplayName() + ")");
                    }
                }
            }

        } catch (SocketException e) {
            logYaz("  Ağ adresleri okunamadı: " + e.getMessage());
        }
    }

    /**
     * Gelen istemci bağlantılarını arka planda kabul eder.
     */
    private void baglantiKabulDongusu() {

        while (calisiyor) {
            try {
                Socket soket = sunucuSoketi.accept();

                if (!calisiyor) {
                    soket.close();
                    break;
                }

                try {
                    Oturum oturum = new Oturum(
                            sayac++,
                            soket,
                            yonlendirici,
                            AYARLAR,
                            sunucuKimligi,
                            this::logYaz);

                    Yonlendirici.Atama atama = yonlendirici.kaydet(oturum);

                    if (atama == null) {
                        new Thread(() -> oturum.reddet(
                                "Sunucu dolu: en fazla "
                                        + Yonlendirici.KAPASITE
                                        + " istemci kabul edilir"))
                                .start();
                        continue;
                    }

                    oturum.kimlikAta(
                            atama.kimlik(),
                            atama.karsiKimlik());

                    new Thread(
                            oturum,
                            "oturum-" + oturum.id()).start();

                    logYaz("[SUNUCU] Yeni istemci kabul edildi: "
                            + atama.kimlik());

                    logYaz("[SUNUCU] Bağlı istemci sayısı: "
                            + bagliIstemciSayisi() + " / " + Yonlendirici.KAPASITE);

                } catch (IOException e) {
                    logYaz(
                            "[HATA] Bağlantı hazırlanamadı: "
                                    + e.getMessage());
                    soket.close();
                }

            } catch (IOException e) {
                if (calisiyor) {
                    logYaz(
                            "[SUNUCU] Bağlantı kabul hatası: "
                                    + e.getMessage());
                }
                break;
            }
        }

        logYaz("[SUNUCU] Bağlantı kabul döngüsü sona erdi.");
    }

    /**
     * Sunucuyu ve bağlı istemcilerin oturumlarını kapatır.
     */
    public synchronized void durdur() {

        if (!calisiyor) {
            return;
        }

        calisiyor = false;

        // Yeni bağlantı bekleyişini sonlandır.
        try {
            if (sunucuSoketi != null && !sunucuSoketi.isClosed()) {
                sunucuSoketi.close();
            }
        } catch (IOException e) {
            logYaz("[SUNUCU] Soket kapatılırken hata: " + e.getMessage());
        }

        // Bağlı istemcilerin oturumlarını sonlandır.
        for (Alici alici : yonlendirici.kayitliAlicilariGetir()) {
            if (alici instanceof Oturum oturum) {
                oturum.durdur();
            }
        }

        logYaz("[SUNUCU] Sunucu durduruldu.");
    }

    /**
     * Sunucunun çalışıp çalışmadığını bildirir.
     */
    public boolean calisiyorMu() {
        return calisiyor;
    }

    /**
     * Sunucuya bağlı istemci sayısını döndürür.
     */
    public int bagliIstemciSayisi() {
        return yonlendirici.kayitliAlicilariGetir().length;
    }

    public static void main(String[] args)
            throws IOException, GeneralSecurityException {

        SunucuAyarlari ayarlar;

        try {
            ayarlar = SunucuAyarlari.coz(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Yapılandırma hatası: " + e.getMessage());
            System.err.println("Kullanım: Sunucu [--port 5000]");
            return;
        }

        Sunucu sunucu = new Sunucu();

        try {
            sunucu.baslat(ayarlar.port());

            System.out.println();
            System.out.println("Sunucuyu durdurmak için 'durdur' yazın.");

            try (Scanner scanner = new Scanner(System.in)) {

                while (sunucu.calisiyor && scanner.hasNextLine()) {

                    String komut = scanner.nextLine().trim();

                    if (komut.equalsIgnoreCase("durdur")
                            || komut.equalsIgnoreCase("exit")) {

                        sunucu.durdur();
                        break;

                    } else if (!komut.isEmpty()) {
                        System.out.println(
                                "Bilinmeyen komut. Sunucuyu kapatmak için 'durdur' yazın.");
                    }
                }
            }

            // Bağlantı kabul iş parçacığının tamamlanmasını bekle.
            if (sunucu.kabulThread != null) {
                sunucu.kabulThread.join();
            }

            // Terminal girdisi sona erdiyse de sunucuyu kapat.
            sunucu.durdur();

        } catch (BindException e) {
            System.err.println("Port " + ayarlar.port() + " açılamadı.");
            System.err.println(
                    "Port başka bir program tarafından kullanılıyor olabilir.");
            System.err.println("Ayrıntı: " + e.getMessage());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            sunucu.durdur();
        }
    }

}
/*
 * public static void main(String[] args)
 * throws IOException, GeneralSecurityException {
 * 
 * SunucuAyarlari ayarlar;
 * 
 * try {
 * ayarlar = SunucuAyarlari.coz(args);
 * } catch (IllegalArgumentException e) {
 * System.err.println("Yapılandırma hatası: " + e.getMessage());
 * System.err.println("Kullanım: Sunucu [--port 5000]");
 * return;
 * }
 * 
 * // Sunucunun kalıcı ML-DSA-65 kimliği.
 * // İlk çalıştırmada oluşturulur, sonraki çalıştırmalarda aynı kimlik
 * yüklenir.
 * ServerIdentity sunucuKimligi = ServerIdentity.loadOrCreate(
 * Path.of("kimlik/sunucu-mldsa.key"),
 * Path.of("kimlik/sunucu-mldsa.pub"));
 * 
 * Yonlendirici yonlendirici = new Yonlendirici();
 * 
 * try (ServerSocket ss = new ServerSocket(ayarlar.port())) {
 * 
 * // Sunucu başlangıç bilgileri
 * System.out.println();
 * System.out.println("==================================================");
 * System.out.println("             GÜVENLİ HABERLEŞME SUNUCUSU");
 * System.out.println("==================================================");
 * 
 * System.out.println();
 * System.out.println("[ KİMLİK DOĞRULAMA ]");
 * System.out.println("  Algoritma : ML-DSA-65");
 * System.out.println("  Durum     : Başarılı");
 * System.out.println("  Parmak İzi: "
 * + sunucuKimligi.publicKey().fingerprint());
 * 
 * System.out.println();
 * System.out.println("[ SUNUCU YAPILANDIRMASI ]");
 * System.out.println("  Durum          : Çalışıyor");
 * System.out.println("  Port           : " + ayarlar.port());
 * System.out.println("  İstemci Limiti : " + Yonlendirici.KAPASITE);
 * System.out.println("  AES            : MANUEL");
 * System.out.println("  Mod            : CBC");
 * System.out.println("  Dolgulama      : PKCS7");
 * 
 * System.out.println();
 * System.out.println("[ BAĞLANTI ADRESLERİ ]");
 * adresleriYazdir(ayarlar.port());
 * 
 * System.out.println();
 * System.out.println("==================================================");
 * System.out.println("       İSTEMCİLERDEN BAĞLANTI BEKLENİYOR");
 * System.out.println("==================================================");
 * System.out.println();
 * 
 * int sayac = 1;
 * 
 * while (true) {
 * Socket soket = ss.accept();
 * 
 * try {
 * Oturum oturum = new Oturum(
 * sayac++,
 * soket,
 * yonlendirici,
 * AYARLAR,
 * sunucuKimligi);
 * 
 * Yonlendirici.Atama atama = yonlendirici.kaydet(oturum);
 * 
 * if (atama == null) {
 * new Thread(() -> oturum.reddet(
 * "Sunucu dolu: en fazla "
 * + Yonlendirici.KAPASITE
 * + " istemci kabul edilir"))
 * .start();
 * continue;
 * }
 * 
 * oturum.kimlikAta(
 * atama.kimlik(),
 * atama.karsiKimlik());
 * 
 * new Thread(
 * oturum,
 * "oturum-" + oturum.id()).start();
 * 
 * } catch (IOException e) {
 * System.out.println("[HATA] Bağlantı hazırlanamadı: " + e.getMessage());
 * 
 * try {
 * soket.close();
 * } catch (IOException ignored) {
 * }
 * }
 * }
 * 
 * } catch (BindException e) {
 * System.err.println();
 * System.err.println("[ HATA ]");
 * System.err.println("Port " + ayarlar.port() + " açılamadı.");
 * System.err.println("Başka bir sunucu çalışıyor olabilir "
 * + "ya da port başka bir program tarafından kullanılıyor.");
 * System.err.println("Ayrıntı: " + e.getMessage());
 * }
 * }
 * 
 * 
 * /** İkinci bilgisayardaki istemcinin bağlanabileceği adresleri gösterir.
 * 
 * private static void adresleriYazdir(int port) {
 * 
 * try {
 * for (NetworkInterface ag :
 * Collections.list(NetworkInterface.getNetworkInterfaces())) {
 * 
 * if (!ag.isUp() || ag.isLoopback()) {
 * continue;
 * }
 * 
 * for (InetAddress adres : Collections.list(ag.getInetAddresses())) {
 * 
 * if (adres instanceof Inet4Address) {
 * System.out.println(
 * "  " + adres.getHostAddress()
 * + ":" + port
 * + "  (" + ag.getDisplayName() + ")");
 * }
 * }
 * }
 * 
 * } catch (SocketException e) {
 * System.out.println(
 * "  Ağ adresleri okunamadı: " + e.getMessage());
 * }
 * }
 * 
 */
