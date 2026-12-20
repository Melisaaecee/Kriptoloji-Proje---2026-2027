
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import java.net.SocketException;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Scanner;

public final class Istemci {

    private final ClientConnection baglanti;
    private final MesajYonetici mesajYonetici;
    private final DosyaYonetici dosyaYonetici;
    private final KonsolYonetici konsolYonetici;

    private volatile boolean calisiyor = true;
    private volatile boolean uzaktanKapatildi = false;

    private Istemci(ClientConnection baglanti, SecretKey aesAnahtari, String kimlik, String hedefKimlik,
            ClientConfig.Mod mod) throws GeneralSecurityException {

        this.baglanti = baglanti;
        this.mesajYonetici = new MesajYonetici(baglanti, aesAnahtari, kimlik, hedefKimlik);
        this.dosyaYonetici = new DosyaYonetici(baglanti, mesajYonetici, kimlik);
        this.konsolYonetici = new KonsolYonetici(kimlik, hedefKimlik, mod, mesajYonetici, dosyaYonetici);
    }

    public static void main(String[] args) {

        try (Scanner scanner = new Scanner(System.in)) {

            ClientConfig config = ClientConfig.argumanlardanVeyaKonsoldanOlustur(args, scanner);

            try (ClientConnection baglanti = ClientConnection.baglan(config)) {

                System.out.println("[+] Sunucuya bağlanıldı.");
                baglanti.helloGonder(config);
                String[] atama = sunucuBilgisiniOku(baglanti);
                SecretKey aesAnahtari = null;

                if (config.getMod() == ClientConfig.Mod.GUVENLI) {

                    KeyExchange keyExchange = config.getAnahtarYontemi().create();
                    GuvenliOturumKurucu kurucu = new GuvenliOturumKurucu(config.getSunucuParmakIzi());

                    aesAnahtari = kurucu.anahtarKur(baglanti, config, atama[0], atama[1], keyExchange);
                }

                Istemci istemci = new Istemci(baglanti, aesAnahtari, atama[0], atama[1], config.getMod());

                istemci.baslat(scanner);
            }

        } catch (Exception e) {
            System.err.println("[!] İstemci hatası: " + e.getMessage());
        }
    }

    private static String[] sunucuBilgisiniOku(ClientConnection baglanti) throws IOException {

        Cerceve.Mesaj mesaj = baglanti.mesajOku();

        if (mesaj.tip() == MessageType.ERROR) {
            throw new IOException(new String(mesaj.veri(), StandardCharsets.UTF_8));
        }

        if (mesaj.tip() != MessageType.SERVER_HELLO) {
            throw new IOException(
                    "SERVER_HELLO bekleniyordu: " + mesaj.tip());
        }

        String veri = new String(mesaj.veri(), StandardCharsets.UTF_8);

        String kimlik = alanOku(veri, "ID");
        String hedef = alanOku(veri, "TARGET");

        if (!veri.contains("SERVER=OK") || kimlik == null || hedef == null) {

            throw new IOException("Sunucu kimlik bilgisi geçersiz.");
        }

        return new String[] { kimlik, hedef };
    }

    private static String alanOku(String veri, String alan) {

        for (String parca : veri.split(";")) {

            String[] bolum = parca.split("=", 2);

            if (bolum.length == 2 && bolum[0].equals(alan)) {

                return bolum[1];
            }
        }

        return null;
    }

    private void baslat(Scanner scanner) {

        mesajDinlemeyiBaslat();

        try {
            konsolYonetici.calistir(scanner);
        } finally {
            kapat();
        }
    }

    private void mesajDinlemeyiBaslat() {

        Thread dinleyici = new Thread(() -> {

            try {
                while (calisiyor && baglanti.baglantiAcikMi()) {
                    gelenMesajiIsle(baglanti.mesajOku());
                }

            } catch (SocketException e) {

                // İstemci normal şekilde kapatıldıysa hata gösterme.
                if (calisiyor) {
                    konsolYonetici.hata("Bağlantı kesildi: " + e.getMessage());
                }

            } catch (IOException | GeneralSecurityException e) {

                if (calisiyor) {
                    konsolYonetici.hata("Bağlantı hatası: " + e.getMessage());
                }

            } finally {

                calisiyor = false;
                dosyaYonetici.dosyayiKapat();
                konsolYonetici.baglantiKapandi();
            }

        }, "istemci-mesaj-dinleyici");

        dinleyici.setDaemon(true);
        dinleyici.start();
    }

    private void gelenMesajiIsle(Cerceve.Mesaj mesaj) throws IOException, GeneralSecurityException {

        byte[] veri = mesaj.veri();

        switch (mesaj.tip()) {

            case TEXT_MSG -> {
                String metin = mesajYonetici.gelenMesajiCoz(
                        MessageType.TEXT_MSG,
                        veri);

                konsolYonetici.gelenMesaj(metin);
            }

            case FILE_META -> {
                byte[] cozulmusVeri = mesajYonetici.coz(
                        MessageType.FILE_META,
                        veri);

                dosyaYonetici.dosyaAlmayaBasla(cozulmusVeri);
            }

            case FILE_CHUNK -> {
                byte[] cozulmusVeri = mesajYonetici.coz(
                        MessageType.FILE_CHUNK,
                        veri);

                dosyaYonetici.dosyaParcasiAl(cozulmusVeri);
            }

            case FILE_END -> {

                byte[] cozulmusVeri = mesajYonetici.coz(
                        MessageType.FILE_END,
                        veri);

                String aktarimId = dosyaYonetici.aktifAktarimId();

                try {
                    Path dosya = dosyaYonetici.dosyaAlmayiBitir(cozulmusVeri);

                    if (aktarimId == null) {
                        throw new IOException(
                                "PDF aktarım ID'si bulunamadı.");
                    }

                    ackGonder(
                            aktarimId,
                            true,
                            "PDF başarıyla alındı ve SHA-256 doğrulandı.");

                    konsolYonetici.gelenDosya(dosya);

                } catch (IOException e) {

                    if (aktarimId != null) {
                        ackGonder(
                                aktarimId,
                                false,
                                "PDF doğrulanamadı: " + e.getMessage());
                    }

                    konsolYonetici.hata(
                            "PDF alınamadı: " + e.getMessage());
                }
            }

            case ACK -> {

                byte[] cozulmusAck = mesajYonetici.coz(
                        MessageType.ACK,
                        veri);

                AktarimProtokolu.Ack ack = AktarimProtokolu.ackCoz(cozulmusAck);

                konsolYonetici.pdfAck(ack);
            }

            case PEER_STATUS -> {
                String durum = new String(
                        veri,
                        StandardCharsets.UTF_8).trim();

                konsolYonetici.karsiDurumuGuncelle(durum);
            }

            case ERROR ->
                konsolYonetici.hata(
                        new String(veri, StandardCharsets.UTF_8));

            case DISCONNECT -> {
                uzaktanKapatildi = true;
                calisiyor = false;
            }

            default ->
                konsolYonetici.hata(
                        "Beklenmeyen mesaj: " + mesaj.tip());
        }
    }

    private void ackGonder(String aktarimId, boolean basarili, String mesaj)
            throws IOException, GeneralSecurityException {

        byte[] ackVerisi = AktarimProtokolu.ackOlustur(aktarimId, basarili, mesaj);

        mesajYonetici.mesajGonder(MessageType.ACK, ackVerisi);
    }

    private void kapat() {

        boolean kapatmaBildirimiGonder = calisiyor && !uzaktanKapatildi;

        calisiyor = false;

        konsolYonetici.kapat();
        dosyaYonetici.dosyayiKapat();

        if (kapatmaBildirimiGonder) {
            try {
                baglanti.mesajGonder(
                        MessageType.DISCONNECT,
                        new byte[0]);

            } catch (IOException ignored) {
                // Bağlantı zaten kapanmış olabilir.
            }
        }
    }
}
