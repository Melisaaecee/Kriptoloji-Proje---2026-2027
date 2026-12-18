

package ktu.guvenlihaberlesme.server;

import java.io.IOException;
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

import ktu.guvenlihaberlesme.crypto.aes.Aes128BlockCipher;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.aes.ManualAes128;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.crypto.sig.ServerIdentity;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;
import ktu.guvenlihaberlesme.server.session.Oturum;
import ktu.guvenlihaberlesme.server.session.OturumAyarlari;

public class Sunucu {

    private static final OturumAyarlari AYARLAR = new OturumAyarlari(
            Path.of("alinan"),
            50L * 1024 * 1024,
            30_000);

    public static void main(String[] args)
            throws IOException, GeneralSecurityException {

        SunucuAyarlari ayarlar;

        try {
            ayarlar = SunucuAyarlari.coz(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Yapılandırma hatası: " + e.getMessage());
            System.err.println("Kullanım: Sunucu [--port 5000] [--aes manuel|jdk]");
            return;
        }

        // Sunucunun kalıcı ML-DSA-65 kimliği.
        // İlk çalıştırmada oluşturulur, sonraki çalıştırmalarda aynı kimlik yüklenir.
        ServerIdentity sunucuKimligi = ServerIdentity.loadOrCreate(
                Path.of("kimlik/sunucu-mldsa.key"),
                Path.of("kimlik/sunucu-mldsa.pub"));

        Yonlendirici yonlendirici = new Yonlendirici();

        // Tüm oturumlar aynı AES şifreleyicisini kullanır.
        MesajSifreleyici sifreleyici =
                new AesCbc(blokSifresi(ayarlar.aes()));

        try (ServerSocket ss = new ServerSocket(ayarlar.port())) {

            // Sunucu başlangıç bilgileri
            System.out.println();
            System.out.println("==================================================");
            System.out.println("             GÜVENLİ HABERLEŞME SUNUCUSU");
            System.out.println("==================================================");

            System.out.println();
            System.out.println("[ KİMLİK DOĞRULAMA ]");
            System.out.println("  Algoritma : ML-DSA-65");
            System.out.println("  Durum     : Başarılı");
            System.out.println("  Parmak İzi: "
                    + sunucuKimligi.publicKey().fingerprint());

            System.out.println();
            System.out.println("[ SUNUCU YAPILANDIRMASI ]");
            System.out.println("  Durum          : Çalışıyor");
            System.out.println("  Port           : " + ayarlar.port());
            System.out.println("  İstemci Limiti : " + Yonlendirici.KAPASITE);
            System.out.println("  AES            : " + ayarlar.aes());
            System.out.println("  Mod            : CBC");
            System.out.println("  Dolgulama      : PKCS7");

            System.out.println();
            System.out.println("[ BAĞLANTI ADRESLERİ ]");
            adresleriYazdir(ayarlar.port());

            System.out.println();
            System.out.println("==================================================");
            System.out.println("       İSTEMCİLERDEN BAĞLANTI BEKLENİYOR");
            System.out.println("==================================================");
            System.out.println();

            int sayac = 1;

            while (true) {
                Socket soket = ss.accept();

                try {
                    Oturum oturum = new Oturum(
                            sayac++,
                            soket,
                            yonlendirici,
                            sifreleyici,
                            AYARLAR,
                            sunucuKimligi);

                    Yonlendirici.Atama atama = yonlendirici.kaydet(oturum);

                    if (atama == null) {
                        new Thread(() -> oturum.reddet(
                                "Sunucu dolu: en fazla "
                                + Yonlendirici.KAPASITE
                                + " istemci kabul edilir")).start();
                        continue;
                    }

                    oturum.kimlikAta(
                            atama.kimlik(),
                            atama.karsiKimlik());

                    new Thread(
                            oturum,
                            "oturum-" + oturum.id()).start();

                } catch (IOException e) {
                    System.out.println("[HATA] Bağlantı hazırlanamadı: " + e.getMessage());

                    try {
                        soket.close();
                    } catch (IOException ignored) {
                    }
                }
            }

        } catch (BindException e) {
            System.err.println();
            System.err.println("[ HATA ]");
            System.err.println("Port " + ayarlar.port() + " açılamadı.");
            System.err.println("Başka bir sunucu çalışıyor olabilir "
                    + "ya da port başka bir program tarafından kullanılıyor.");
            System.err.println("Ayrıntı: " + e.getMessage());
        }
    }

    private static Aes128BlockCipher blokSifresi(
            SunucuAyarlari.AesTuru tur) {

        return switch (tur) {
            case MANUEL -> new ManualAes128();
            case JDK -> new JdkAes128();
        };
    }

    /** İkinci bilgisayardaki istemcinin bağlanabileceği adresleri gösterir. */
    private static void adresleriYazdir(int port) {

        try {
            for (NetworkInterface ag :
                    Collections.list(NetworkInterface.getNetworkInterfaces())) {

                if (!ag.isUp() || ag.isLoopback()) {
                    continue;
                }

                for (InetAddress adres :
                        Collections.list(ag.getInetAddresses())) {

                    if (adres instanceof Inet4Address) {
                        System.out.println(
                                "  " + adres.getHostAddress()
                                + ":" + port
                                + "  (" + ag.getDisplayName() + ")");
                    }
                }
            }

        } catch (SocketException e) {
            System.out.println(
                    "  Ağ adresleri okunamadı: " + e.getMessage());
        }
    }
}
