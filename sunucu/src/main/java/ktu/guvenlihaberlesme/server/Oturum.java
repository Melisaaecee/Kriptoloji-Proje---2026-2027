package ktu.guvenlihaberlesme.server;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.SecretKey;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.kex.KexMethod;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;

/** Bir istemcinin bağlantısı: mod, anahtar değişimi, çözme ve yeniden şifreleme. */
final class Oturum implements Runnable {

    // ManualAes128 bitince sadece bu satır değişir.
    private static final AesCbc AES = new AesCbc(new JdkAes128());

    final int id;
    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;

    private volatile boolean helloAlindi;
    private volatile boolean guvenli;
    private volatile byte[] anahtar;
    private KeyExchange.ServerSide kex;
    private KexMethod yontem;

    Oturum(int id, Socket socket) throws IOException {
        this.id = id;
        this.socket = socket;
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }

    boolean hazirMi() {
        return helloAlindi && (!guvenli || anahtar != null);
    }

    private synchronized void gonder(byte tip, byte[] veri) {
        try {
            Cerceve.yaz(out, tip, veri);
        } catch (IOException e) {
            System.out.println("[" + id + "] gönderilemedi: " + e.getMessage());
        }
    }

    /** Düz veriyi bu istemcinin moduna göre (gerekirse kendi anahtarıyla şifreleyip) gönderir. */
    void gonderDuz(byte tip, byte[] duzVeri) {
        gonder(tip, guvenli ? AES.encrypt(anahtar, duzVeri) : duzVeri);
    }

    @Override
    public void run() {
        System.out.println("[+] İstemci " + id + " bağlandı: " + socket.getRemoteSocketAddress());
        try {
            while (true) {
                isle(Cerceve.oku(in));
            }
        } catch (IOException e) {
            // bağlantı koptu
        } catch (GeneralSecurityException | RuntimeException e) {
            System.out.println("[" + id + "] hata: " + e);
        } finally {
            Sunucu.oturumlar.remove(this);
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            System.out.println("[-] İstemci " + id + " ayrıldı");
        }
    }

    private void isle(Cerceve.Mesaj m) throws IOException, GeneralSecurityException {
        switch (m.tip()) {
            case Cerceve.HELLO -> hello(m.veri());
            case Cerceve.KEY_EXCHANGE -> anahtarTamamla(m.veri());
            case Cerceve.TEXT -> {
                byte[] duz = coz(m.veri());
                System.out.println("[" + id + "] metin: " + new String(duz, StandardCharsets.UTF_8));
                Sunucu.digerlerineIlet(this, Cerceve.TEXT, duz);
            }
            default -> System.out.println("[" + id + "] bilinmeyen tip: " + m.tip());
        }
    }

    private void hello(byte[] veri) throws IOException, GeneralSecurityException {
        if (veri.length < 2 || veri[1] < 0 || veri[1] >= KexMethod.values().length) {
            throw new IOException("Geçersiz HELLO");
        }
        guvenli = veri[0] == 1;
        System.out.println("[" + id + "] HELLO: mod=" + (guvenli ? "güvenli" : "güvensiz"));
        if (guvenli) {
            yontem = KexMethod.values()[veri[1]];
            long t0 = System.nanoTime();
            kex = yontem.create().startServer();
            double uretimMs = (System.nanoTime() - t0) / 1e6;
            byte[] acik = kex.publicMessage();
            System.out.printf("[%d] %s anahtar üretimi: %.2f ms, sunucu mesajı: %d bayt%n",
                    id, yontem, uretimMs, acik.length);
            gonder(Cerceve.KEY_EXCHANGE, acik);
        }
        helloAlindi = true;
    }

    private void anahtarTamamla(byte[] istemciMesaji) throws IOException, GeneralSecurityException {
        if (kex == null) {
            throw new IOException("Beklenmeyen KEY_EXCHANGE");
        }
        long t0 = System.nanoTime();
        SecretKey k = kex.complete(istemciMesaji);
        double ms = (System.nanoTime() - t0) / 1e6;
        anahtar = k.getEncoded();
        kex = null;
        System.out.printf("[%d] %s anahtar tamamlama: %.2f ms, istemci mesajı: %d bayt%n",
                id, yontem, ms, istemciMesaji.length);
        gonder(Cerceve.ACK, new byte[0]);
    }

    /** Gelen veriyi moda göre çözer. */
    private byte[] coz(byte[] veri) throws IOException {
        if (!guvenli) {
            return veri;
        }
        if (anahtar == null) {
            throw new IOException("Anahtar henüz kurulmadı");
        }
        return AES.decrypt(anahtar, veri);
    }
}