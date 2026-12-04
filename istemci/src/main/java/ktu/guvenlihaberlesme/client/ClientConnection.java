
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
import java.util.Objects;

/**
 * Istemci ile sunucu arasindaki TCP baglantisini
 * ve cerceve alisverisini yonetir.
 */
public class ClientConnection implements AutoCloseable {

    private static final int BAGLANTI_ZAMAN_ASIMI_MS = 5000;
    private static final int OKUMA_ZAMAN_ASIMI_MS = 15000;

    private final Socket soket;
    private final DataInputStream giris;
    private final DataOutputStream cikis;

    /**
     * TCP soketinden giris ve cikis akislari olusturur.
     */
    private ClientConnection(Socket soket) throws IOException {
        this.soket = Objects.requireNonNull(
                soket,
                "Soket bos olamaz."
        );

        this.giris = new DataInputStream(
                new BufferedInputStream(soket.getInputStream())
        );

        this.cikis = new DataOutputStream(
                new BufferedOutputStream(soket.getOutputStream())
        );
    }

    /**
     * ClientConfig icindeki sunucu adresi ve portuna
     * zaman asimi kontrollu TCP baglantisi kurar.
     */
    public static ClientConnection baglan(
            ClientConfig config
    ) throws IOException {

        Objects.requireNonNull(
                config,
                "ClientConfig bos olamaz."
        );

        Socket soket = new Socket();

        try {
            InetSocketAddress adres = new InetSocketAddress(
                    config.getSunucuHost(),
                    config.getSunucuPort()
            );

            soket.connect(
                    adres,
                    BAGLANTI_ZAMAN_ASIMI_MS
            );

            soket.setSoTimeout(OKUMA_ZAMAN_ASIMI_MS);

            return new ClientConnection(soket);

        } catch (IOException | RuntimeException e) {

            try {
                soket.close();
            } catch (IOException kapatmaHatasi) {
                e.addSuppressed(kapatmaHatasi);
            }

            throw e;
        }
    }

    /**
     * Istemcinin calisma modunu ve anahtar degisim
     * yontemini bildiren HELLO mesajini sunucuya gonderir.
     */
    public void helloGonder(
            ClientConfig config
    ) throws IOException {

        Objects.requireNonNull(
                config,
                "ClientConfig bos olamaz."
        );

        String anahtarYontemi =
                config.getAnahtarYontemi() == null
                        ? "YOK"
                        : config.getAnahtarYontemi().name();

        String tanitimMetni =
                "MODE=" + config.getMod().name()
                        + ";KEX=" + anahtarYontemi;

        byte[] veri = tanitimMetni.getBytes(
                StandardCharsets.UTF_8
        );

        Cerceve.yaz(
                cikis,
                MessageType.HELLO,
                veri
        );
    }

    /**
     * Hazirlanan mesaj cercevesini sunucuya gonderir.
     */
    public void cerceveGonder(
            Cerceve.Mesaj mesaj
    ) throws IOException {

        Objects.requireNonNull(
                mesaj,
                "Gonderilecek mesaj bos olamaz."
        );

        Cerceve.yaz(cikis, mesaj);
    }

    /**
     * Sunucudan gelen tek bir mesaj cercevesini okur.
     */
    public Cerceve.Mesaj cerceveOku() throws IOException {
        return Cerceve.oku(giris);
    }

    /**
     * TCP baglantisinin acik olup olmadigini kontrol eder.
     */
    public boolean baglantiAcikMi() {
        return soket.isConnected()
                && !soket.isClosed()
                && !soket.isInputShutdown()
                && !soket.isOutputShutdown();
    }

    /**
     * Giris ve cikis akislarini ve TCP soketini kapatir.
     */
    @Override
    public void close() throws IOException {

        IOException ilkHata = null;

        try {
            giris.close();
        } catch (IOException e) {
            ilkHata = e;
        }

        try {
            cikis.close();
        } catch (IOException e) {

            if (ilkHata == null) {
                ilkHata = e;
            } else {
                ilkHata.addSuppressed(e);
            }
        }

        try {
            soket.close();
        } catch (IOException e) {

            if (ilkHata == null) {
                ilkHata = e;
            } else {
                ilkHata.addSuppressed(e);
            }
        }

        if (ilkHata != null) {
            throw ilkHata;
        }
    }
}
