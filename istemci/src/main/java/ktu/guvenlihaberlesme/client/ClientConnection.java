package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public final class ClientConnection implements AutoCloseable {

    private static final int BAGLANTI_ZAMAN_ASIMI_MS = 5000;

    private final Socket socket;
    private final DataInputStream giris;
    private final DataOutputStream cikis;
    private byte[] helloVerisi;

    private ClientConnection(Socket socket) throws IOException {
        this.socket = socket;
        this.giris = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.cikis = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }

    public static ClientConnection baglan(ClientConfig config) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(config.getSunucuHost(), config.getSunucuPort()), BAGLANTI_ZAMAN_ASIMI_MS);
            socket.setKeepAlive(true);
            return new ClientConnection(socket);
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }

    public void helloGonder(ClientConfig config) throws IOException {
        String mod = config.getMod() == ClientConfig.Mod.GUVENLI ? "GUVENLI" : "GUVENSIZ";
        String kex = config.getAnahtarYontemi() == null ? "YOK" : config.getAnahtarYontemi().name();
        helloVerisi = ("MODE=" + mod + ";KEX=" + kex).getBytes(StandardCharsets.UTF_8);
        mesajGonder(MessageType.HELLO, helloVerisi);
    }

    public synchronized void mesajGonder(MessageType tip, byte[] veri) throws IOException {
        Cerceve.yaz(cikis, tip, veri);
    }

    public Cerceve.Mesaj mesajOku() throws IOException {
        return Cerceve.oku(giris);
    }

    public byte[] helloVerisi() {
        if (helloVerisi == null) {
            throw new IllegalStateException("HELLO mesajı henüz gönderilmedi.");
        }
        return helloVerisi.clone();
    }

    public boolean baglantiAcikMi() {
        return socket.isConnected() && !socket.isClosed() && !socket.isInputShutdown() && !socket.isOutputShutdown();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
