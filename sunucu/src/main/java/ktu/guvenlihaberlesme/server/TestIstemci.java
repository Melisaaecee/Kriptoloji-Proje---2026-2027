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

/** Geçici test istemcisi. Argümanlar: g|d (güvenli|güvensiz) ve yöntem sırası (0-3). */
public class TestIstemci {

    static final int PARCA = 4096;

    public static void main(String[] args) throws Exception {
        boolean guvenli = args.length > 0 && args[0].equals("g");
        int yontem = args.length > 1 ? Integer.parseInt(args[1]) : 0;
        AesCbc aes = new AesCbc(new JdkAes128());

        Socket s = new Socket("127.0.0.1", 5000);
        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));

        Cerceve.yaz(out, Cerceve.HELLO, new byte[]{(byte) (guvenli ? 1 : 0), (byte) yontem});
        byte[] anahtar = null;
        if (guvenli) {
            Cerceve.Mesaj m = Cerceve.oku(in);
            KeyExchange.ClientResult r = KexMethod.values()[yontem].create().respond(m.veri());
            Cerceve.yaz(out, Cerceve.KEY_EXCHANGE, r.replyMessage());
            anahtar = r.aesKey().getEncoded();
            Cerceve.oku(in); // ACK
            System.out.println("Anahtar kuruldu.");
        }
        final byte[] k = anahtar;

        new Thread(() -> dinle(in, aes, k)).start();

        System.out.println("Metin yaz ya da: /dosya <yol>");
        Scanner sc = new Scanner(System.in);
        while (true) {
            String satir = sc.nextLine();
            if (satir.startsWith("/dosya ")) {
                dosyaGonder(out, aes, k, Path.of(satir.substring(7).trim()));
            } else {
                gonder(out, aes, k, Cerceve.TEXT, satir.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    static void gonder(DataOutputStream out, AesCbc aes, byte[] k, byte tip, byte[] duz)
            throws IOException, GeneralSecurityException {
        Cerceve.yaz(out, tip, k != null ? aes.encrypt(k, duz) : duz);
    }

    static void dosyaGonder(DataOutputStream out, AesCbc aes, byte[] k, Path yol)
            throws IOException, GeneralSecurityException {
        gonder(out, aes, k, Cerceve.FILE_START, yol.getFileName().toString().getBytes(StandardCharsets.UTF_8));
        try (InputStream is = Files.newInputStream(yol)) {
            byte[] tampon = new byte[PARCA];
            int n;
            while ((n = is.read(tampon)) > 0) {
                gonder(out, aes, k, Cerceve.FILE_CHUNK, Arrays.copyOf(tampon, n));
            }
        }
        gonder(out, aes, k, Cerceve.FILE_END, new byte[0]);
        System.out.println("Dosya gönderildi: " + yol);
    }

    static void dinle(DataInputStream in, AesCbc aes, byte[] k) {
        OutputStream dosya = null;
        try {
            while (true) {
                Cerceve.Mesaj m = Cerceve.oku(in);
                byte[] duz = k != null ? aes.decrypt(k, m.veri()) : m.veri();
                switch (m.tip()) {
                    case Cerceve.TEXT -> System.out.println("Gelen: " + new String(duz, StandardCharsets.UTF_8));
                    case Cerceve.FILE_START -> {
                        Files.createDirectories(Path.of("test_gelen"));
                        String ad = Path.of(new String(duz, StandardCharsets.UTF_8)).getFileName().toString();
                        dosya = Files.newOutputStream(Path.of("test_gelen", ad));
                        System.out.println("Dosya geliyor: " + ad);
                    }
                    case Cerceve.FILE_CHUNK -> dosya.write(duz);
                    case Cerceve.FILE_END -> {
                        dosya.close();
                        dosya = null;
                        System.out.println("Dosya alındı (test_gelen klasörü).");
                    }
                    default -> { }
                }
            }
        } catch (IOException | GeneralSecurityException e) {
            System.out.println("Bağlantı koptu: " + e.getMessage());
        }
    }
}