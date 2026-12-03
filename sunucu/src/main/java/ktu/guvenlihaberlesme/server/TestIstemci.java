package ktu.guvenlihaberlesme.server;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.kex.KexMethod;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;

public class TestIstemci {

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

        new Thread(() -> {
            try {
                while (true) {
                    Cerceve.Mesaj m = Cerceve.oku(in);
                    byte[] duz = k != null ? aes.decrypt(k, m.veri()) : m.veri();
                    System.out.println("Gelen: " + new String(duz, StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                System.out.println("Bağlantı koptu");
            }
        }).start();

        Scanner sc = new Scanner(System.in);
        while (true) {
            byte[] duz = sc.nextLine().getBytes(StandardCharsets.UTF_8);
            Cerceve.yaz(out, Cerceve.TEXT, k != null ? aes.encrypt(k, duz) : duz);
        }
    }
}
