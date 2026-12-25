package ktu.guvenlihaberlesme.ui.servis;

import ktu.guvenlihaberlesme.client.AktarimProtokolu;
import ktu.guvenlihaberlesme.client.ClientConfig;
import ktu.guvenlihaberlesme.client.ClientConnection;
import ktu.guvenlihaberlesme.client.DosyaYonetici;
import ktu.guvenlihaberlesme.client.GuvenliOturumKurucu;
import ktu.guvenlihaberlesme.client.MesajYonetici;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * JavaFX istemcisinin bağlantı ve iletişim işlemlerini yönetir.
 */
public final class ArayuzIstemciServisi implements AutoCloseable {

    private final Dinleyici dinleyici;

    private final ExecutorService islemYurutucusu = Executors.newSingleThreadExecutor();

    private final Set<String> beklenenAktarimlar = ConcurrentHashMap.newKeySet();

    private volatile ClientConnection baglanti;
    private volatile MesajYonetici mesajYonetici;
    private volatile DosyaYonetici dosyaYonetici;
    private volatile ArayuzGelenVeriIsleyici mesajIsleyici;

    private volatile boolean calisiyor;
    private volatile boolean uzaktanKapatildi;
    private volatile boolean karsiTarafHazir;
    private volatile String karsiTarafDurumu = "WAITING";

    public ArayuzIstemciServisi(Dinleyici dinleyici) {
        this.dinleyici = dinleyici;
    }

    /**
     * Sunucuya bağlantıyı başlatır.
     */
    public void baglan(ClientConfig config) {
        islemYurutucusu.execute(() -> baglantiKur(config));
    }

    /**
     * Sunucu bağlantısını ve istemci oturumunu hazırlar.
     */
    private void baglantiKur(ClientConfig config) {

        try {
            dinleyici.bildirim("Sunucuya bağlanılıyor...");

            baglanti = ClientConnection.baglan(config);
            dinleyici.bildirim("TCP bağlantısı kuruldu.");

            baglanti.helloGonder(config);
            dinleyici.bildirim("HELLO mesajı gönderildi.");

            String[] kimlikler = sunucuBilgisiniOku();

            String kimlik = kimlikler[0];
            String hedefKimlik = kimlikler[1];

            dinleyici.bildirim(
                    "Sunucu kimliği alındı. İstemci: " + kimlik
                            + ", hedef: " + hedefKimlik);

            SecretKey aesAnahtari = null;

            if (config.getMod() == ClientConfig.Mod.GUVENLI) {

                if (config.getAnahtarYontemi() == null) {
                    throw new IllegalStateException(
                            "Güvenli mod için anahtar değişim yöntemi seçilmedi.");
                }

                dinleyici.bildirim("Güvenli oturum başlatılıyor.");

                GuvenliOturumKurucu guvenliOturum = new GuvenliOturumKurucu(dinleyici::bildirim);

                dinleyici.bildirim("Sunucudan KEX_INIT bekleniyor.");

                aesAnahtari = guvenliOturum.anahtarKur(
                        baglanti,
                        config,
                        kimlik,
                        hedefKimlik,
                        config.getAnahtarYontemi().create());

                dinleyici.bildirim("Güvenli oturum başarıyla kuruldu.");

            } else {
                dinleyici.bildirim("Güvensiz oturum seçildi.");
            }

            mesajYonetici = new MesajYonetici(
                    baglanti,
                    aesAnahtari,
                    kimlik,
                    hedefKimlik);

            dosyaYonetici = new DosyaYonetici(
                    baglanti,
                    mesajYonetici,
                    kimlik);

            mesajIsleyici = new ArayuzGelenVeriIsleyici(
                    mesajYonetici,
                    dosyaYonetici,
                    mesajOlayDinleyicisiOlustur());

            calisiyor = true;
            uzaktanKapatildi = false;

            dinleyici.baglantiKuruldu(
                    kimlik,
                    hedefKimlik,
                    config.getMod());

            dinleyici.bildirim("Sunucu bağlantısı kuruldu.");

            mesajDinlemeyiBaslat();

        } catch (Exception e) {

            calisiyor = false;

            String hata = hataMesaji(e);

            dinleyici.hata(
                    "Bağlantı kurulamadı: "
                            + e.getClass().getSimpleName()
                            + " - " + hata);

            kaynaklariKapat();
            dinleyici.baglantiKesildi();
        }
    }

    /**
     * Sunucunun atadığı istemci ve hedef kimliklerini okur.
     */
    private String[] sunucuBilgisiniOku() throws IOException {

        Cerceve.Mesaj mesaj = baglanti.mesajOku();

        if (mesaj.tip() == MessageType.ERROR) {
            throw new IOException(
                    new String(mesaj.veri(), StandardCharsets.UTF_8));
        }

        if (mesaj.tip() != MessageType.SERVER_HELLO) {
            throw new IOException(
                    "SERVER_HELLO bekleniyordu: " + mesaj.tip());
        }

        String veri = new String(
                mesaj.veri(),
                StandardCharsets.UTF_8);

        String kimlik = alanOku(veri, "ID");
        String hedefKimlik = alanOku(veri, "TARGET");

        if (!veri.contains("SERVER=OK")
                || kimlik == null
                || hedefKimlik == null) {

            throw new IOException(
                    "Sunucu kimlik bilgileri gecersiz.");
        }

        return new String[] { kimlik, hedefKimlik };
    }

    private String alanOku(String veri, String alan) {

        for (String parca : veri.split(";")) {

            String[] bolumler = parca.split("=", 2);

            if (bolumler.length == 2
                    && bolumler[0].equals(alan)) {
                return bolumler[1];
            }
        }

        return null;
    }

    /**
     * Gelen mesaj işleyicisinin olaylarını arayüze aktarır.
     */
    private ArayuzIstemciDinleyicisi mesajOlayDinleyicisiOlustur() {

        return new ArayuzIstemciDinleyicisi() {

            @Override
            public void mesajGeldi(String metin) {
                dinleyici.mesajGeldi(metin);
            }

            @Override
            public void dosyaGeldi(Path dosyaYolu) {
                dinleyici.dosyaGeldi(dosyaYolu);
            }

            @Override
            public void ackGeldi(AktarimProtokolu.Ack ack) {

                if (beklenenAktarimlar.remove(ack.aktarimId())) {
                    dinleyici.pdfAktarimSonucu(ack);
                }
            }

            @Override
            public void karsiTarafDurumuDegisti(String durum) {

                String durumKodu = durum;

                if (durum != null && durum.contains(";")) {
                    String[] alanlar = durum.split(";");

                    for (String alan : alanlar) {
                        if (alan.startsWith("STATUS=")) {
                            durumKodu = alan.substring("STATUS=".length());
                            break;
                        }
                    }
                }

                karsiTarafDurumu = durumKodu;
                karsiTarafHazir = "READY".equalsIgnoreCase(durumKodu);

                dinleyici.karsiTarafDurumuDegisti(durumKodu);
            }

            @Override
            public void hata(String mesaj) {
                dinleyici.hata(mesaj);
            }

            @Override
            public void baglantiKesildi() {
                uzaktanKapatildi = true;
                calisiyor = false;
                dinleyici.baglantiKesildi();
            }
        };
    }

    /**
     * Gelen mesajları arka planda dinler.
     */
    private void mesajDinlemeyiBaslat() {

        Thread thread = new Thread(() -> {

            try {
                while (calisiyor
                        && baglanti != null
                        && baglanti.baglantiAcikMi()) {

                    Cerceve.Mesaj mesaj = baglanti.mesajOku();
                    mesajIsleyici.isle(mesaj);
                }

            } catch (Exception e) {

                if (calisiyor) {
                    dinleyici.hata(
                            "Baglanti hatasi: " + hataMesaji(e));
                }

            } finally {

                boolean beklenmeyenKapanma = calisiyor;

                calisiyor = false;
                kaynaklariKapat();

                if (beklenmeyenKapanma) {
                    dinleyici.baglantiKesildi();
                }
            }

        }, "arayuz-mesaj-dinleyici");

        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Metin mesajı gönderir.
     */
    public void mesajGonder(String metin) {

        if (metin == null || metin.isBlank()) {
            dinleyici.hata("Mesaj boş olamaz.");
            return;
        }

        islemYurutucusu.execute(() -> {

            try {
                gonderimKontroluYap();

                if (!karsiTarafHazir) {
                    throw new IllegalStateException(
                            "Karşı istemci henüz hazır değil.");
                }

                mesajYonetici.mesajGonder(
                        MessageType.TEXT_MSG,
                        metin.getBytes(StandardCharsets.UTF_8));

                dinleyici.mesajGonderildi(metin);

            } catch (Exception e) {
                dinleyici.hata(
                        "Mesaj gonderilemedi: " + hataMesaji(e));
            }
        });
    }

    /**
     * PDF dosyası gönderir.
     */
    public void pdfGonder(Path dosyaYolu) {

        if (dosyaYolu == null) {
            dinleyici.hata("Dosya secilmedi.");
            return;
        }

        islemYurutucusu.execute(() -> {

            try {
                gonderimKontroluYap();

                if (!karsiTarafHazir) {
                    throw new IllegalStateException(
                            "Karsı istemci henuz hazir degil.");
                }

                if (!Files.exists(dosyaYolu)
                        || !Files.isRegularFile(dosyaYolu)) {

                    throw new IllegalArgumentException(
                            "Secilen dosya bulunamadi.");
                }

                if (!dosyaYolu.getFileName()
                        .toString()
                        .toLowerCase()
                        .endsWith(".pdf")) {

                    throw new IllegalArgumentException(
                            "Yalnizca PDF dosyalari gonderilebilir.");
                }

                String aktarimId = dosyaYonetici.pdfGonder(dosyaYolu);

                beklenenAktarimlar.add(aktarimId);

                dinleyici.bildirim(
                        "PDF gonderildi. alici onayi bekleniyor.");

            } catch (Exception e) {
                dinleyici.hata(
                        "PDF gonderilemedi: " + hataMesaji(e));
            }
        });
    }

    private void gonderimKontroluYap() {

        if (!calisiyor
                || baglanti == null
                || !baglanti.baglantiAcikMi()) {

            throw new IllegalStateException(
                    "Sunucu baglantisi acik degil.");
        }
    }

    private String hataMesaji(Exception e) {
        return e.getMessage() == null
                ? e.getClass().getSimpleName()
                : e.getMessage();
    }

    /**
     * Bağlantıyı kapatır.
     */
    @Override
    public void close() {

        boolean disconnectGonder = calisiyor && !uzaktanKapatildi;

        calisiyor = false;

        if (disconnectGonder && baglanti != null) {
            try {
                baglanti.mesajGonder(
                        MessageType.DISCONNECT,
                        new byte[0]);

            } catch (IOException ignored) {
                // Bağlantı zaten kapanmış olabilir.
            }
        }

        kaynaklariKapat();
        islemYurutucusu.shutdownNow();
    }

    /**
     * Bağlantıyla ilişkili kaynakları kapatır.
     */
    private void kaynaklariKapat() {

        if (dosyaYonetici != null) {
            dosyaYonetici.dosyayiKapat();
            dosyaYonetici = null;
        }

        if (baglanti != null) {

            try {
                baglanti.close();

            } catch (IOException ignored) {
                // Bağlantı zaten kapanmış olabilir.
            }

            baglanti = null;
        }

        mesajYonetici = null;
        mesajIsleyici = null;

        beklenenAktarimlar.clear();
    }

    public interface Dinleyici {

        default void baglantiKuruldu(
                String kimlik,
                String hedefKimlik,
                ClientConfig.Mod mod) {
        }

        default void mesajGeldi(String metin) {
        }

        default void mesajGonderildi(String metin) {
        }

        default void dosyaGeldi(Path dosyaYolu) {
        }

        default void pdfAktarimSonucu(
                AktarimProtokolu.Ack ack) {
        }

        default void karsiTarafDurumuDegisti(String durum) {
        }

        default void bildirim(String mesaj) {
        }

        default void hata(String mesaj) {
        }

        default void baglantiKesildi() {
        }
    }

    public String getKarsiTarafDurumu() {
        return karsiTarafDurumu;
    }
}