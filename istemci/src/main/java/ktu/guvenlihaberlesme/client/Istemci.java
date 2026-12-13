
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.JdkAes128;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

public class Istemci {

    private static final int DOSYA_PARCA_BOYUTU = 4096;
    private static final Path GELEN_DOSYA_KLASORU = Path.of("alinan");

    private record IstemciAtamasi(String kimlik, String hedefKimligi) {}

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            ClientConfig config = ClientConfig.argumanlardanVeyaKonsoldanOlustur(args, scanner);
            ayarlariYazdir(config);

            KeyExchange keyExchange = config.getAnahtarYontemi() == null
                    ? null
                    : config.getAnahtarYontemi().create();

            if (keyExchange != null) {
                System.out.println("\nKEX yöntemi: " + keyExchange.name());
            }

            try (ClientConnection baglanti = ClientConnection.baglan(config)) {
                System.out.println("\nSunucuya bağlantı kuruldu.");

                baglanti.helloGonder(config);
                System.out.println("HELLO mesajı gönderildi.");

                Cerceve.Mesaj yanit = baglanti.cerceveOku();
                IstemciAtamasi atama = yanitiKontrolEt(yanit);

                System.out.println("\nSunucudan alınan istemci kimliği: " + atama.kimlik());
                System.out.println("Hedef istemci: " + atama.hedefKimligi());

                SecretKey anahtar = null;
                if (keyExchange != null) {
                    anahtar = anahtarDegisiminiBaslat(baglanti, keyExchange);
                }

                final SecretKey oturumAnahtari = anahtar;
                if (oturumAnahtari != null) {
                    System.out.println("\nAES oturum anahtarı başarıyla oluşturuldu.");
                }

                MesajSifreleyici sifreleyici = new AesCbc(new JdkAes128());

                System.out.println("\nMesajlaşma başlatıldı.");
                System.out.println("Metin göndermek için mesajını yaz.");
                System.out.println("PDF göndermek için: /dosya dosya_yolu.pdf");
                System.out.println("Çıkmak için: /cikis");

                Thread dinleyici = new Thread(
                        () -> gelenMesajlariDinle(baglanti, config, oturumAnahtari, sifreleyici),
                        "Mesaj-Dinleyici"
                );

                dinleyici.setDaemon(true);
                dinleyici.start();

                mesajGonderDongusu(scanner, baglanti, config, oturumAnahtari, sifreleyici);
            }

        } catch (IllegalArgumentException e) {
            System.err.println("Yapılandırma hatası: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("Bağlantı veya iletişim hatası: " + e.getMessage());
        } catch (GeneralSecurityException e) {
            System.err.println("Kriptografik işlem hatası: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Beklenmeyen hata: " + e.getMessage());
        }
    }

    private static void ayarlariYazdir(ClientConfig config) {
        System.out.println("\n================================");
        System.out.println(" Güvenli Haberleşme İstemcisi");
        System.out.println("================================");
        System.out.println("Sunucu: " + config.getSunucuHost() + ":" + config.getSunucuPort());
        System.out.println("Çalışma modu: " + config.getMod());

        if (config.getAnahtarYontemi() != null) {
            System.out.println("Anahtar yöntemi: " + config.getAnahtarYontemi());
        }
    }

    private static IstemciAtamasi yanitiKontrolEt(Cerceve.Mesaj yanit) throws IOException {
        System.out.println("\n--- Sunucu Yanıtı ---");
        System.out.println("Mesaj türü: " + yanit.tip());

        String veri = new String(yanit.veri(), StandardCharsets.UTF_8);

        if (yanit.tip() == MessageType.ERROR) {
            throw new IOException("Sunucu bağlantıyı reddetti: " + veri);
        }

        if (yanit.tip() != MessageType.SERVER_HELLO) {
            throw new IOException("SERVER_HELLO bekleniyordu ancak " + yanit.tip() + " alındı.");
        }

        Map<String, String> alanlar = new HashMap<>();

        for (String parca : veri.split(";")) {
            int ayirac = parca.indexOf('=');
            if (ayirac > 0) {
                String anahtar = parca.substring(0, ayirac).trim().toUpperCase(Locale.ROOT);
                String deger = parca.substring(ayirac + 1).trim();
                alanlar.put(anahtar, deger);
            }
        }

        if (!"OK".equalsIgnoreCase(alanlar.get("SERVER"))) {
            throw new IOException("Sunucu yanıtı geçersiz: " + veri);
        }

        String kimlik = alanlar.get("ID");
        if (kimlik == null || kimlik.isBlank()) {
            throw new IOException("Sunucu istemci kimliği göndermedi.");
        }

        kimlik = kimligiDuzenle(kimlik);

        String hedef = alanlar.get("TARGET");
        hedef = (hedef == null || hedef.isBlank())
                ? "Henüz sunucu tarafından atanmadı"
                : kimligiDuzenle(hedef);

        if (!hedef.equals("Henüz sunucu tarafından atanmadı") && kimlik.equals(hedef)) {
            throw new IOException("İstemci ve hedef kimlikleri aynı olamaz.");
        }

        System.out.println("Sunucu tanıtımı alındı.");
        System.out.println("Yanıt: " + veri);

        return new IstemciAtamasi(kimlik, hedef);
    }

    private static String kimligiDuzenle(String kimlik) {
        String deger = kimlik.trim();
        return deger.matches("\\d+") ? "istemci-" + deger : deger;
    }

    private static SecretKey anahtarDegisiminiBaslat(
            ClientConnection baglanti,
            KeyExchange keyExchange
    ) throws IOException, GeneralSecurityException {
        System.out.println("\nAnahtar değişimi başlatılıyor...");

        Cerceve.Mesaj mesaj = baglanti.cerceveOku();

        if (mesaj.tip() == MessageType.ERROR) {
            throw new IOException(new String(mesaj.veri(), StandardCharsets.UTF_8));
        }

        if (mesaj.tip() != MessageType.KEX_INIT) {
            throw new IOException("KEX_INIT bekleniyordu ancak " + mesaj.tip() + " alındı.");
        }

        KeyExchange.ClientResult sonuc = keyExchange.respond(mesaj.veri());

        baglanti.cerceveGonder(
                new Cerceve.Mesaj(MessageType.KEX_PAYLOAD, sonuc.replyMessage())
        );
        System.out.println("KEX_PAYLOAD mesajı gönderildi.");

        Cerceve.Mesaj ack = baglanti.cerceveOku();

        if (ack.tip() == MessageType.ERROR) {
            throw new IOException("Anahtar kurulumu başarısız: "
                    + new String(ack.veri(), StandardCharsets.UTF_8));
        }

        if (ack.tip() != MessageType.ACK) {
            throw new IOException("ACK bekleniyordu ancak " + ack.tip() + " alındı.");
        }

        System.out.println("Sunucu AES anahtar kurulumunu onayladı.");
        return sonuc.aesKey();
    }

    private static void mesajGonderDongusu(
            Scanner scanner,
            ClientConnection baglanti,
            ClientConfig config,
            SecretKey oturumAnahtari,
            MesajSifreleyici sifreleyici
    ) throws IOException, GeneralSecurityException {
        while (baglanti.baglantiAcikMi() && scanner.hasNextLine()) {
            String metin = scanner.nextLine();

            if (metin.isBlank()) {
                continue;
            }

            if (metin.equalsIgnoreCase("/cikis")) {
                baglanti.cerceveGonder(new Cerceve.Mesaj(MessageType.DISCONNECT, new byte[0]));
                System.out.println("Bağlantı kapatılıyor...");
                break;
            }

            if (metin.equalsIgnoreCase("/dosya")) {
                System.out.println("Kullanım: /dosya dosya_yolu.pdf");
                continue;
            }

            if (metin.length() >= 7 && metin.regionMatches(true, 0, "/dosya ", 0, 7)) {
                String yolMetni = metin.substring(7).trim();

                if (yolMetni.length() >= 2 && yolMetni.startsWith("\"") && yolMetni.endsWith("\"")) {
                    yolMetni = yolMetni.substring(1, yolMetni.length() - 1);
                }

                try {
                    dosyaGonder(baglanti, config, oturumAnahtari, sifreleyici, Path.of(yolMetni));
                } catch (IllegalArgumentException e) {
                    System.err.println("Dosya yolu geçersiz: " + e.getMessage());
                }

                continue;
            }

            byte[] veri = metin.getBytes(StandardCharsets.UTF_8);
            uygulamaMesajiGonder(baglanti, config, oturumAnahtari, sifreleyici, MessageType.TEXT_MSG, veri);
        }
    }

    private static void dosyaGonder(
            ClientConnection baglanti,
            ClientConfig config,
            SecretKey oturumAnahtari,
            MesajSifreleyici sifreleyici,
            Path yol
    ) throws IOException, GeneralSecurityException {
        if (!Files.isRegularFile(yol) || !Files.isReadable(yol)) {
            System.err.println("Dosya bulunamadı veya okunamıyor: " + yol);
            return;
        }

        String dosyaAdi = yol.getFileName().toString();

        if (!dosyaAdi.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            System.err.println("Yalnızca PDF dosyaları gönderilebilir.");
            return;
        }

        long toplamBoyut = Files.size(yol);

        uygulamaMesajiGonder(
                baglanti, config, oturumAnahtari, sifreleyici,
                MessageType.FILE_META,
                dosyaAdi.getBytes(StandardCharsets.UTF_8)
        );

        long gonderilenBoyut = 0;

        try (InputStream akis = Files.newInputStream(yol)) {
            byte[] tampon = new byte[DOSYA_PARCA_BOYUTU];
            int okunan;

            while ((okunan = akis.read(tampon)) != -1) {
                if (okunan == 0) {
                    continue;
                }

                byte[] parca = Arrays.copyOf(tampon, okunan);

                uygulamaMesajiGonder(
                        baglanti, config, oturumAnahtari, sifreleyici,
                        MessageType.FILE_CHUNK, parca
                );

                gonderilenBoyut += okunan;
            }
        }

        uygulamaMesajiGonder(
                baglanti, config, oturumAnahtari, sifreleyici,
                MessageType.FILE_END, new byte[0]
        );

        System.out.printf(
                "PDF gönderildi: %s (%d bayt)%n",
                dosyaAdi, gonderilenBoyut
        );

        if (gonderilenBoyut != toplamBoyut) {
            System.out.println("Uyarı: Dosya boyutu aktarım sırasında değişmiş olabilir.");
        }
    }

    private static void uygulamaMesajiGonder(
            ClientConnection baglanti,
            ClientConfig config,
            SecretKey oturumAnahtari,
            MesajSifreleyici sifreleyici,
            MessageType tip,
            byte[] duzVeri
    ) throws IOException, GeneralSecurityException {
        byte[] gonderilecekVeri = duzVeri;

        if (config.getMod() == ClientConfig.Mod.GUVENLI) {
            if (oturumAnahtari == null) {
                throw new GeneralSecurityException("AES oturum anahtarı bulunamadı.");
            }

            gonderilecekVeri = sifreleyici.encrypt(oturumAnahtari.getEncoded(), duzVeri);
        }

        baglanti.cerceveGonder(new Cerceve.Mesaj(tip, gonderilecekVeri));
    }

    private static void gelenMesajlariDinle(
            ClientConnection baglanti,
            ClientConfig config,
            SecretKey oturumAnahtari,
            MesajSifreleyici sifreleyici
    ) {
        OutputStream dosya = null;
        Path aktifDosya = null;
        long alinanBoyut = 0;

        try {
            while (baglanti.baglantiAcikMi()) {
                Cerceve.Mesaj mesaj = baglanti.cerceveOku();
                byte[] veri = uygulamaVerisiniCoz(mesaj, config, oturumAnahtari, sifreleyici);

                switch (mesaj.tip()) {
                    case TEXT_MSG -> {
                        String metin = new String(veri, StandardCharsets.UTF_8);
                        System.out.println("\n\nGelen mesaj: " + metin);
                        System.out.print("> ");
                    }

                    case FILE_META -> {
                        if (dosya != null) {
                            throw new IOException("Önceki dosya aktarımı tamamlanmadan yeni dosya geldi.");
                        }

                        String dosyaAdi = guvenliDosyaAdiAl(veri);
                        Files.createDirectories(GELEN_DOSYA_KLASORU);

                        aktifDosya = benzersizDosyaYolu(GELEN_DOSYA_KLASORU, dosyaAdi);
                        dosya = Files.newOutputStream(
                                aktifDosya,
                                StandardOpenOption.CREATE_NEW,
                                StandardOpenOption.WRITE
                        );

                        alinanBoyut = 0;
                        System.out.println("\nPDF alınıyor: " + aktifDosya);
                    }

                    case FILE_CHUNK -> {
                        if (dosya == null) {
                            throw new IOException("FILE_META gelmeden dosya parçası alındı.");
                        }

                        dosya.write(veri);
                        alinanBoyut += veri.length;
                    }

                    case FILE_END -> {
                        if (dosya == null || aktifDosya == null) {
                            throw new IOException("Aktif dosya olmadan FILE_END alındı.");
                        }

                        dosya.close();
                        dosya = null;

                        System.out.printf(
                                "\nPDF başarıyla alındı: %s (%d bayt)%n",
                                aktifDosya, alinanBoyut
                        );

                        aktifDosya = null;
                        alinanBoyut = 0;
                    }

                    case ERROR -> {
                        String hata = new String(veri, StandardCharsets.UTF_8);
                        System.err.println("\nSunucu hatası: " + hata);
                    }

                    case DISCONNECT -> {
                        System.out.println("\nSunucu bağlantıyı sonlandırdı.");
                        return;
                    }

                    default -> System.out.println("\nBeklenmeyen mesaj türü: " + mesaj.tip());
                }
            }

        } catch (IOException | GeneralSecurityException e) {
            if (baglanti.baglantiAcikMi()) {
                System.err.println("\nMesaj dinleme hatası: " + e.getMessage());
            }
        } finally {
            if (dosya != null) {
                try {
                    dosya.close();
                } catch (IOException ignored) {
                }
            }

            if (aktifDosya != null) {
                try {
                    Files.deleteIfExists(aktifDosya);
                    System.out.println("Tamamlanmamış PDF silindi: " + aktifDosya);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static byte[] uygulamaVerisiniCoz(
            Cerceve.Mesaj mesaj,
            ClientConfig config,
            SecretKey oturumAnahtari,
            MesajSifreleyici sifreleyici
    ) throws GeneralSecurityException {
        byte[] veri = mesaj.veri();

        if (config.getMod() == ClientConfig.Mod.GUVENLI && sifreliTip(mesaj.tip())) {
            if (oturumAnahtari == null) {
                throw new GeneralSecurityException("AES oturum anahtarı bulunamadı.");
            }

            return sifreleyici.decrypt(oturumAnahtari.getEncoded(), veri);
        }

        return veri;
    }

    private static boolean sifreliTip(MessageType tip) {
        return tip == MessageType.TEXT_MSG
                || tip == MessageType.FILE_META
                || tip == MessageType.FILE_CHUNK
                || tip == MessageType.FILE_END;
    }

    private static String guvenliDosyaAdiAl(byte[] veri) throws IOException {
        String kaynak = new String(veri, StandardCharsets.UTF_8).trim().replace('\\', '/');
        int sonAyirac = kaynak.lastIndexOf('/');
        String ad = sonAyirac >= 0 ? kaynak.substring(sonAyirac + 1) : kaynak;

        ad = ad.replaceAll("[<>:\"|?*]", "_");

        if (ad.isBlank() || ad.equals(".") || ad.equals("..")) {
            throw new IOException("Geçersiz dosya adı alındı.");
        }

        if (!ad.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new IOException("Gelen dosya PDF değil.");
        }

        return ad;
    }

    private static Path benzersizDosyaYolu(Path klasor, String dosyaAdi) {
        Path hedef = klasor.resolve(dosyaAdi);

        if (!Files.exists(hedef)) {
            return hedef;
        }

        int nokta = dosyaAdi.lastIndexOf('.');
        String govde = dosyaAdi.substring(0, nokta);
        String uzanti = dosyaAdi.substring(nokta);

        int sira = 1;
        do {
            hedef = klasor.resolve(govde + " (" + sira++ + ")" + uzanti);
        } while (Files.exists(hedef));

        return hedef;
    }
}
