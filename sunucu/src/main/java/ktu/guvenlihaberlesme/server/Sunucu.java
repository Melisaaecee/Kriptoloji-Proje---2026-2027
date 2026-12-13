package ktu.guvenlihaberlesme.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;
import ktu.guvenlihaberlesme.server.session.Oturum;
import ktu.guvenlihaberlesme.server.session.OturumAyarlari;

public class Sunucu {

    static final int PORT = 5000;
    private static final OturumAyarlari AYARLAR = new OturumAyarlari(
            Path.of("alinan"),
            50L * 1024 * 1024,   // tek dosya için en fazla 50 MB
            30_000);             // HELLO ve anahtar kurulumu için 30 sn

    public static void main(String[] args) throws IOException {
        Yonlendirici yonlendirici = new Yonlendirici();
        // ManualAes128'e ya da başka bir moda geçerken değişecek tek satır:
        MesajSifreleyici sifreleyici = new AesCbc(new JdkAes128());

        try (ServerSocket ss = new ServerSocket(PORT)) {
            System.out.println("Sunucu " + PORT + " portunda dinliyor (en fazla "
                    + Yonlendirici.KAPASITE + " istemci)...");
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
        }
    }
}