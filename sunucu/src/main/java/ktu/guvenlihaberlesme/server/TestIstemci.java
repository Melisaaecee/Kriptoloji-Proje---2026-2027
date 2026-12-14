package ktu.guvenlihaberlesme.server;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Scanner;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.kex.KexMethod;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;

/**
 * Geçici test istemcisi (sunucuyu denemek için, gerçek istemci yerine geçmez).
 * Argümanlar: g|d (güvenli|güvensiz), yöntem sırası (0-3), sunucu adresi, port.
 * Örnek: g 0 192.168.1.20 5000   (adres ve port yazılmazsa 127.0.0.1 ve 5000)
 * Komutlar: düz metin gönderir, /dosya <yol> dosya gönderir, /cik bağlantıyı kapatır.
 * Bu istemci bilerek JdkAes128 kullanır: sunucudaki ManualAes128 ile çapraz doğrulama sağlar.
 */
public class TestIstemci {

    static final int PARCA = 4096;

    public static void main(String[] args) throws Exception {
        boolean guvenli = args.length > 0 && args[0].equals("g");
        KexMethod yontem = KexMethod.values()[args.length > 1 ? Integer.parseInt(args[1]) : 0];
        String host = args.length > 2 ? args[2] : "127.0.0.1";
        int port = args.length > 3 ? Integer.parseInt(args[3]) : 5000;
        AesCbc aes = new AesCbc(new JdkAes128());

        Socket s = new Socket(host, port);
        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));

        String hello = guvenli ? "MODE=GUVENLI;KEX=" + yontem.name() : "MODE=GUVENSIZ;KEX=YOK";
        Cerceve.yaz(out, MessageType.HELLO, hello.getBytes(StandardCharsets.UTF_8));
        Cerceve.Mesaj sh = bekle(in, MessageType.SERVER_HELLO);
        System.out.println("Sunucu: " + new String(sh.veri(), StandardCharsets.UTF_8));

        byte[] anahtar = null;
        if (guvenli) {
            Cerceve.Mesaj init = bekle(in, MessageType.KEX_INIT);
            KeyExchange.ClientResult r = yontem.create().respond(init.veri());
            Cerceve.yaz(out, MessageType.KEX_PAYLOAD, r.replyMessage());
            anahtar = r.aesKey().getEncoded();
            bekle(in, MessageType.ACK);
            System.out.println("Anahtar kuruldu.");
        }
        final byte[] k = anahtar;

        new Thread(() -> dinle(in, aes, k)).start();

        System.out.println("Metin yaz, /dosya <yol> ile dosya gönder, /cik ile çık.");
        Scanner sc = new Scanner(System.in);
        while (true) {
            String satir = sc.nextLine();
            if (satir.equals("/cik")) {
                Cerceve.yaz(out, MessageType.DISCONNECT, new byte[0]);
                s.close();
                return;
            } else if (satir.startsWith("/dosya ")) {
                dosyaGonder(out, aes, k, Path.of(satir.substring(7).trim()));
            } else {
                gonder(out, aes, k, MessageType.TEXT_MSG, satir.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    static Cerceve.Mesaj bekle(DataInputStream in, MessageType beklenen) throws IOException {
        Cerceve.Mesaj m = Cerceve.oku(in);
        if (m.tip() == MessageType.ERROR) {
            throw new IOException("Sunucu hatası: " + new String(m.veri(), StandardCharsets.UTF_8));
        }
        if (m.tip() != beklenen) {
            throw new IOException(beklenen + " bekleniyordu, " + m.tip() + " geldi");
        }
        return m;
    }

    /** Sadece bu tiplerin verisi güvenli modda şifrelidir. */
    static boolean sifreliTip(MessageType t) {
        return t == MessageType.TEXT_MSG || t == MessageType.FILE_META
                || t == MessageType.FILE_CHUNK || t == MessageType.FILE_END;
    }

    static void gonder(DataOutputStream out, AesCbc aes, byte[] k, MessageType tip, byte[] duz)
            throws IOException, GeneralSecurityException {
        Cerceve.yaz(out, tip, k != null ? aes.encrypt(k, duz) : duz);
    }

    static void dosyaGonder(DataOutputStream out, AesCbc aes, byte[] k, Path yol)
            throws IOException, GeneralSecurityException {
        gonder(out, aes, k, MessageType.FILE_META, yol.getFileName().toString().getBytes(StandardCharsets.UTF_8));
        try (InputStream is = Files.newInputStream(yol)) {
            byte[] tampon = new byte[PARCA];
            int n;
            while ((n = is.read(tampon)) > 0) {
                gonder(out, aes, k, MessageType.FILE_CHUNK, Arrays.copyOf(tampon, n));
            }
        }
        gonder(out, aes, k, MessageType.FILE_END, new byte[0]);
        System.out.println("Dosya gönderildi: " + yol);
    }

    static void dinle(DataInputStream in, AesCbc aes, byte[] k) {
        OutputStream dosya = null;
        try {
            while (true) {
                Cerceve.Mesaj m = Cerceve.oku(in);
                byte[] duz = (k != null && sifreliTip(m.tip())) ? aes.decrypt(k, m.veri()) : m.veri();
                switch (m.tip()) {
                    case TEXT_MSG -> System.out.println("Gelen: " + new String(duz, StandardCharsets.UTF_8));
                    case FILE_META -> {
                        Files.createDirectories(Path.of("test_gelen"));
                        String ad = Path.of(new String(duz, StandardCharsets.UTF_8)).getFileName().toString();
                        dosya = Files.newOutputStream(Path.of("test_gelen", ad));
                        System.out.println("Dosya geliyor: " + ad);
                    }
                    case FILE_CHUNK -> dosya.write(duz);
                    case FILE_END -> {
                        dosya.close();
                        dosya = null;
                        System.out.println("Dosya alındı (test_gelen klasörü).");
                    }
                    case ERROR -> System.out.println("Sunucu hatası: " + new String(duz, StandardCharsets.UTF_8));
                    default -> { }
                }
            }
        } catch (IOException | GeneralSecurityException e) {
            System.out.println("Bağlantı koptu: " + e.getMessage());
        }
    }
}