
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.ManualAes128;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Scanner;

public final class Istemci {

    private final ClientConnection baglanti;
    private final MesajYonetici mesajYonetici;
    private final DosyaYonetici dosyaYonetici;
    private final KonsolYonetici konsolYonetici;

    private volatile boolean calisiyor = true;

    private Istemci(
            ClientConnection baglanti,
            SecretKey aesAnahtari,
            String kimlik,
            String hedefKimlik,
            ClientConfig.Mod mod) {

        this.baglanti = baglanti;

        // GÜVENLİ modda manuel olarak yazılmış AES-128 kullanılır.
        // CBC işlemleri de bu blok şifreleme uygulaması üzerinden yürütülür.
        AesCbc sifreleyici = new AesCbc(new ManualAes128());

        this.mesajYonetici = new MesajYonetici(
                baglanti,
                sifreleyici,
                aesAnahtari,
                kimlik,
                hedefKimlik);

        this.dosyaYonetici = new DosyaYonetici(
                baglanti,
                mesajYonetici,
                kimlik);

        this.konsolYonetici = new KonsolYonetici(
                kimlik,
                hedefKimlik,
                mod,
                mesajYonetici,
                dosyaYonetici);
    }

    public static void main(String[] args) {

        try (Scanner scanner = new Scanner(System.in)) {

            ClientConfig config = ClientConfig.argumanlardanVeyaKonsoldanOlustur(
                    args, scanner);

            try (ClientConnection baglanti = ClientConnection.baglan(config)) {

                System.out.println("[+] Sunucuya bağlanıldı.");

                baglanti.helloGonder(config);

                String[] atama = sunucuBilgisiniOku(baglanti);

                SecretKey aesAnahtari = null;

                if (config.getMod() == ClientConfig.Mod.GUVENLI) {

                    KeyExchange keyExchange = config.getAnahtarYontemi().create();

                    GuvenliOturumKurucu kurucu = new GuvenliOturumKurucu(
                            config.getSunucuParmakIzi());

                    aesAnahtari = kurucu.anahtarKur(
                            baglanti,
                            config,
                            atama[0],
                            atama[1],
                            keyExchange);
                }

                Istemci istemci = new Istemci(
                        baglanti,
                        aesAnahtari,
                        atama[0],
                        atama[1],
                        config.getMod());

                istemci.baslat(scanner);
            }

        } catch (Exception e) {
            System.err.println(
                    "[!] İstemci hatası: " + e.getMessage());
        }
    }

    private static String[] sunucuBilgisiniOku(
            ClientConnection baglanti) throws IOException {

        Cerceve.Mesaj mesaj = baglanti.mesajOku();

        if (mesaj.tip() == MessageType.ERROR) {
            throw new IOException(
                    new String(
                            mesaj.veri(),
                            StandardCharsets.UTF_8));
        }

        if (mesaj.tip() != MessageType.SERVER_HELLO) {
            throw new IOException(
                    "SERVER_HELLO bekleniyordu: " + mesaj.tip());
        }

        String veri = new String(
                mesaj.veri(),
                StandardCharsets.UTF_8);

        String kimlik = alanOku(veri, "ID");
        String hedef = alanOku(veri, "TARGET");

        if (!veri.contains("SERVER=OK")
                || kimlik == null
                || hedef == null) {

            throw new IOException(
                    "Sunucu kimlik bilgisi geçersiz.");
        }

        return new String[] { kimlik, hedef };
    }

    private static String alanOku(
            String veri,
            String alan) {

        for (String parca : veri.split(";")) {

            String[] bolum = parca.split("=", 2);

            if (bolum.length == 2
                    && bolum[0].equals(alan)) {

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

            } catch (IOException | GeneralSecurityException e) {

                if (calisiyor) {
                    konsolYonetici.hata(e.getMessage());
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

    private void gelenMesajiIsle(Cerceve.Mesaj mesaj)
            throws IOException, GeneralSecurityException {

        byte[] veri = mesaj.veri();

        switch (mesaj.tip()) {

            case TEXT_MSG -> {
                String metin = mesajYonetici.gelenMesajiCoz(veri);
                konsolYonetici.gelenMesaj(metin);
            }

            case FILE_META ->
                dosyaYonetici.dosyaAlmayaBasla(veri);

            case FILE_CHUNK ->
                dosyaYonetici.dosyaParcasiAl(veri);

            case FILE_END -> {
                java.nio.file.Path dosya = dosyaYonetici.dosyaAlmayiBitir(veri);

                konsolYonetici.gelenDosya(dosya);
            }

            case PEER_STATUS -> {
                String durum = new String(veri, StandardCharsets.UTF_8).trim();

                konsolYonetici.karsiDurumuGuncelle(durum);
            }

            case ERROR ->
                konsolYonetici.hata(
                        new String(veri, StandardCharsets.UTF_8));

            case DISCONNECT ->
                calisiyor = false;

            default ->
                konsolYonetici.hata(
                        "Beklenmeyen mesaj: " + mesaj.tip());
        }
    }

    private void kapat() {

        calisiyor = false;

        konsolYonetici.kapat();
        dosyaYonetici.dosyayiKapat();

        try {
            baglanti.mesajGonder(
                    MessageType.DISCONNECT,
                    new byte[0]);
        } catch (IOException ignored) {
        }
    }
}
