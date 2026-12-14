
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import javax.crypto.SecretKey;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Scanner;

public final class Istemci {

    private static final int DOSYA_PARCA_BOYUTU = 64 * 1024;

    private final ClientConnection baglanti;
    private final AesCbc sifreleyici;
    private final byte[] aesAnahtari;
    private final String kimlik;
    private final String hedefKimlik;

    private volatile boolean calisiyor = true;
    private BufferedOutputStream alinanDosya;

    private Istemci(ClientConnection baglanti, AesCbc sifreleyici, SecretKey aesAnahtari, String kimlik, String hedefKimlik) {
        this.baglanti = baglanti;
        this.sifreleyici = sifreleyici;
        this.aesAnahtari = aesAnahtari == null ? null : aesAnahtari.getEncoded();
        this.kimlik = kimlik;
        this.hedefKimlik = hedefKimlik;
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            ClientConfig config = ClientConfig.argumanlardanVeyaKonsoldanOlustur(args, scanner);

            try (ClientConnection baglanti = ClientConnection.baglan(config)) {
                System.out.println("[+] Sunucuya bağlanıldı.");

                baglanti.helloGonder(config);
                String[] atama = sunucuBilgisiniOku(baglanti);

                System.out.println("[+] İstemci: " + atama[0] + " | Hedef: " + atama[1]);

                SecretKey aesAnahtari = null;

                if (config.getMod() == ClientConfig.Mod.GUVENLI) {
                    KeyExchange keyExchange = config.getAnahtarYontemi().create();
                    GuvenliOturumKurucu kurucu = new GuvenliOturumKurucu();
                    aesAnahtari = kurucu.anahtarKur(baglanti, config, atama[0], atama[1], keyExchange);
                }

                Istemci istemci = new Istemci(baglanti, new AesCbc(new JdkAes128()), aesAnahtari, atama[0], atama[1]);
                istemci.mesajDinlemeyiBaslat();
                istemci.konsolDongusu(scanner);
                istemci.kapat();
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
            throw new IOException("SERVER_HELLO bekleniyordu: " + mesaj.tip());
        }

        String veri = new String(mesaj.veri(), StandardCharsets.UTF_8);
        String kimlik = alanOku(veri, "ID");
        String hedef = alanOku(veri, "TARGET");

        if (!veri.contains("SERVER=OK") || kimlik == null || hedef == null) {
            throw new IOException("Sunucu kimlik bilgisi geçersiz.");
        }

        return new String[]{kimlik, hedef};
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

    private void mesajDinlemeyiBaslat() {
        Thread dinleyici = new Thread(() -> {
            try {
                while (calisiyor && baglanti.baglantiAcikMi()) {
                    gelenMesajiIsle(baglanti.mesajOku());
                }
            } catch (IOException | GeneralSecurityException e) {
                if (calisiyor) {
                    System.err.println("[!] Bağlantı hatası: " + e.getMessage());
                }
            } finally {
                calisiyor = false;
                dosyayiKapat();
            }
        }, "istemci-mesaj-dinleyici");

        dinleyici.setDaemon(true);
        dinleyici.start();
    }

    private void gelenMesajiIsle(Cerceve.Mesaj mesaj) throws IOException, GeneralSecurityException {
        byte[] veri = mesaj.veri();

        switch (mesaj.tip()) {
            case TEXT_MSG -> System.out.println("\n[" + hedefKimlik + "] " + new String(coz(veri), StandardCharsets.UTF_8));
            case FILE_META -> dosyaAlmayaBasla(coz(veri));
            case FILE_CHUNK -> {
                if (alinanDosya == null) {
                    throw new IOException("Dosya META mesajı alınmadan parça geldi.");
                }
                alinanDosya.write(coz(veri));
            }
            case FILE_END -> {
                coz(veri);
                dosyaAlmayiBitir();
            }
            case ERROR -> System.err.println("[Sunucu] " + new String(veri, StandardCharsets.UTF_8));
            case DISCONNECT -> calisiyor = false;
            default -> System.out.println("[!] Beklenmeyen mesaj: " + mesaj.tip());
        }
    }

    private byte[] coz(byte[] veri) throws GeneralSecurityException {
        return aesAnahtari == null ? veri : sifreleyici.decrypt(aesAnahtari, veri);
    }

    private byte[] sifrele(byte[] veri) throws GeneralSecurityException {
        return aesAnahtari == null ? veri : sifreleyici.encrypt(aesAnahtari, veri);
    }

    private void konsolDongusu(Scanner scanner) {
        while (calisiyor) {
            System.out.println("\n1 - Metin gönder\n2 - PDF gönder\n0 - Çıkış");
            System.out.print("Seçiminiz: ");

            if (!scanner.hasNextLine()) {
                break;
            }

            String secim = scanner.nextLine().trim();

            try {
                switch (secim) {
                    case "1" -> {
                        System.out.print("Mesaj: ");
                        metinGonder(scanner.nextLine());
                    }
                    case "2" -> {
                        System.out.print("PDF yolu: ");
                        pdfGonder(Path.of(scanner.nextLine().trim()));
                    }
                    case "0" -> {
                        calisiyor = false;
                        return;
                    }
                    default -> System.out.println("[!] Geçersiz seçim.");
                }
            } catch (Exception e) {
                System.err.println("[!] " + e.getMessage());
            }
        }
    }

    private void metinGonder(String metin) throws IOException, GeneralSecurityException {
        baglanti.mesajGonder(MessageType.TEXT_MSG, sifrele(metin.getBytes(StandardCharsets.UTF_8)));
    }

    private void pdfGonder(Path dosya) throws IOException, GeneralSecurityException {
        if (!Files.isRegularFile(dosya) || !dosya.getFileName().toString().toLowerCase().endsWith(".pdf")) {
            throw new IOException("Geçerli bir PDF dosyası seçilmelidir.");
        }

        if (Files.size(dosya) == 0) {
            throw new IOException("Boş PDF gönderilemez.");
        }

        baglanti.mesajGonder(MessageType.FILE_META, sifrele(dosya.getFileName().toString().getBytes(StandardCharsets.UTF_8)));

        try (BufferedInputStream akis = new BufferedInputStream(Files.newInputStream(dosya))) {
            byte[] tampon = new byte[DOSYA_PARCA_BOYUTU];
            int okunan;

            while ((okunan = akis.read(tampon)) != -1) {
                byte[] parca = Arrays.copyOf(tampon, okunan);
                baglanti.mesajGonder(MessageType.FILE_CHUNK, sifrele(parca));
            }
        }

        baglanti.mesajGonder(MessageType.FILE_END, sifrele(new byte[0]));
        System.out.println("[+] PDF gönderildi.");
    }

    private synchronized void dosyaAlmayaBasla(byte[] dosyaAdi) throws IOException {
        dosyayiKapat();

        String ad = Path.of(new String(dosyaAdi, StandardCharsets.UTF_8)).getFileName().toString();

        if (!ad.toLowerCase().endsWith(".pdf")) {
            throw new IOException("Gelen dosya PDF değil.");
        }

        Path klasor = Path.of("alinan");
        Files.createDirectories(klasor);

        Path hedef = klasor.resolve(ad);
        int sayac = 1;

        while (Files.exists(hedef)) {
            hedef = klasor.resolve(ad.substring(0, ad.length() - 4) + "(" + sayac++ + ").pdf");
        }

        alinanDosya = new BufferedOutputStream(Files.newOutputStream(hedef));
        System.out.println("[+] PDF alınıyor: " + hedef);
    }

    private synchronized void dosyaAlmayiBitir() throws IOException {
        if (alinanDosya == null) {
            throw new IOException("Tamamlanacak PDF bulunamadı.");
        }

        alinanDosya.close();
        alinanDosya = null;
        System.out.println("[+] PDF başarıyla alındı.");
    }

    private synchronized void dosyayiKapat() {
        if (alinanDosya != null) {
            try {
                alinanDosya.close();
            } catch (IOException ignored) {
            }
            alinanDosya = null;
        }
    }

    private void kapat() {
        calisiyor = false;
        try {
            baglanti.mesajGonder(MessageType.DISCONNECT, new byte[0]);
        } catch (IOException ignored) {
        }
        dosyayiKapat();
    }
}
