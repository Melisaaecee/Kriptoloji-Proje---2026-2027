package ktu.guvenlihaberlesme.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import ktu.guvenlihaberlesme.protocol.Cerceve;

public class Sunucu {

    static final int PORT = 5000;
    static final Set<Oturum> oturumlar = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) throws IOException {
        try (ServerSocket ss = new ServerSocket(PORT)) {
            System.out.println("Sunucu " + PORT + " portunda dinliyor...");
            int sayac = 1;
            while (true) {
                Socket s = ss.accept();
                Oturum o = new Oturum(sayac++, s);
                oturumlar.add(o);
                new Thread(o, "oturum-" + o.id).start();
            }
        }
    }

    /** Düz veriyi göndericiden başka her hazır istemciye, o istemcinin moduna göre iletir. */
    static void digerlerineIlet(Oturum gonderen, byte tip, byte[] duzVeri) {
        boolean iletildi = false;
        for (Oturum o : oturumlar) {
            if (o != gonderen && o.hazirMi()) {
                o.gonderDuz(tip, duzVeri);
                iletildi = true;
            }
        }
        if (!iletildi) {
            System.out.println("[!] Hazır başka istemci yok, mesaj iletilemedi.");
        }
    }
}