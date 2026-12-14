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
import java.util.Collections;
import ktu.guvenlihaberlesme.crypto.aes.Aes128BlockCipher;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.aes.ManualAes128;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;
import ktu.guvenlihaberlesme.server.session.Oturum;
import ktu.guvenlihaberlesme.server.session.OturumAyarlari;

public class Sunucu {

    private static final OturumAyarlari AYARLAR = new OturumAyarlari(
            Path.of("alinan"),
            50L * 1024 * 1024,   // tek dosya için en fazla 50 MB
            30_000);             // HELLO ve anahtar kurulumu için 30 sn

    public static void main(String[] args) throws IOException {
        SunucuAyarlari ayarlar;
        try {
            ayarlar = SunucuAyarlari.coz(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Yapılandırma hatası: " + e.getMessage());
            System.err.println("Kullanım: Sunucu [--port 5000] [--aes manuel|jdk]");
            return;
        }

        Yonlendirici yonlendirici = new Yonlendirici();
        // Tüm oturumlar bu nesneyi paylaşır; blok şifresinin thread-safe (durumsuz) olması gerekir.
        MesajSifreleyici sifreleyici = new AesCbc(blokSifresi(ayarlar.aes()));

        try (ServerSocket ss = new ServerSocket(ayarlar.port())) {
            System.out.println("Sunucu " + ayarlar.port() + " portunda dinliyor (en fazla "
                    + Yonlendirici.KAPASITE + " istemci)...");
            System.out.println("AES: " + ayarlar.aes() + " (CBC, PKCS7)");
            adresleriYazdir(ayarlar.port());

            int sayac = 1;
            while (true) {
                Socket soket = ss.accept();
                try {
                    Oturum oturum = new Oturum(sayac++, soket, yonlendirici, sifreleyici, AYARLAR);
                    Yonlendirici.Atama atama = yonlendirici.kaydet(oturum);
                    if (atama == null) {
                        new Thread(() -> oturum.reddet(
                                "Sunucu dolu: en fazla " + Yonlendirici.KAPASITE + " istemci kabul edilir")).start();
                        continue;
                    }
                    oturum.kimlikAta(atama.kimlik(), atama.karsiKimlik());
                    new Thread(oturum, "oturum-" + oturum.id()).start();
                } catch (IOException e) {
                    // Tek bir bağlantının hazırlanamaması sunucuyu durdurmamalı.
                    System.out.println("[!] Bağlantı hazırlanamadı: " + e.getMessage());
                    try {
                        soket.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        } catch (BindException e) {
            System.err.println("Port " + ayarlar.port() + " açılamadı: " + e.getMessage());
            System.err.println("Başka bir sunucu çalışıyor olabilir ya da port başka bir program tarafından kullanılıyor.");
        }
    }

    private static Aes128BlockCipher blokSifresi(SunucuAyarlari.AesTuru tur) {
        return switch (tur) {
            case MANUEL -> new ManualAes128();
            case JDK -> new JdkAes128();
        };
    }

    /** İkinci bilgisayardaki istemcinin hangi adrese bağlanacağını görmek için. */
    private static void adresleriYazdir(int port) {
        try {
            for (NetworkInterface ag : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ag.isUp() || ag.isLoopback()) {
                    continue;
                }
                for (InetAddress adres : Collections.list(ag.getInetAddresses())) {
                    if (adres instanceof Inet4Address) {
                        System.out.println("  istemciler bağlanabilir: " + adres.getHostAddress()
                                + ":" + port + "  (" + ag.getDisplayName() + ")");
                    }
                }
            }
        } catch (SocketException e) {
            System.out.println("  (ağ adresleri okunamadı: " + e.getMessage() + ")");
        }
    }
}