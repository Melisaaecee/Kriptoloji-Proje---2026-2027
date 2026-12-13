package ktu.guvenlihaberlesme.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;
import ktu.guvenlihaberlesme.server.session.Oturum;

public class Sunucu {

    static final int PORT = 5000;
    private static final Path KAYIT_KLASORU = Path.of("alinan");

    public static void main(String[] args) throws IOException {
        Yonlendirici yonlendirici = new Yonlendirici();
        // ManualAes128'e ya da başka bir moda geçerken değişecek tek satır:
        MesajSifreleyici sifreleyici = new AesCbc(new JdkAes128());

        try (ServerSocket ss = new ServerSocket(PORT)) {
            System.out.println("Sunucu " + PORT + " portunda dinliyor (en fazla "
                    + Yonlendirici.KAPASITE + " istemci)...");
            int sayac = 1;
            while (true) {
                Oturum oturum = new Oturum(sayac++, ss.accept(), yonlendirici, sifreleyici, KAYIT_KLASORU);
                String kimlik = yonlendirici.kaydet(oturum);
                if (kimlik == null) {
                    new Thread(() -> oturum.reddet(
                            "Sunucu dolu: en fazla " + Yonlendirici.KAPASITE + " istemci kabul edilir")).start();
                    continue;
                }
                oturum.kimlikAta(kimlik);
                new Thread(oturum, "oturum-" + oturum.id()).start();
            }
        }
    }
}