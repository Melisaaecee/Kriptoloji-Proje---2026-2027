package ktu.guvenlihaberlesme.protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Mesaj çerçevesi: [4 bayt uzunluk][1 bayt tip][veri]. Uzunluk = tip + veri baytları. */
public final class Cerceve {

    public static final byte HELLO = 0x01;        // veri: [mod: 0 güvensiz, 1 güvenli][yöntem: KexMethod sırası]
    public static final byte KEY_EXCHANGE = 0x02; // veri: anahtar değişimi baytları
    public static final byte ACK = 0x03;          // veri: boş
    public static final byte TEXT = 0x10;         // güvensiz: UTF-8 metin, güvenli: IV + şifreli metin
    public static final byte FILE_START = 0x11;   // dosya adı (sonraki adımda)
    public static final byte FILE_CHUNK = 0x12;
    public static final byte FILE_END = 0x13;

    private static final int MAX_BOYUT = 16 * 1024 * 1024;

    public record Mesaj(byte tip, byte[] veri) {
    }

    private Cerceve() {
    }

    public static void yaz(DataOutputStream out, byte tip, byte[] veri) throws IOException {
        out.writeInt(1 + veri.length);
        out.writeByte(tip);
        out.write(veri);
        out.flush();
    }

    public static Mesaj oku(DataInputStream in) throws IOException {
        int uzunluk = in.readInt();
        if (uzunluk < 1 || uzunluk > MAX_BOYUT) {
            throw new IOException("Geçersiz uzunluk: " + uzunluk);
        }
        byte tip = in.readByte();
        byte[] veri = new byte[uzunluk - 1];
        in.readFully(veri);
        return new Mesaj(tip, veri);
    }
}