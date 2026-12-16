
package ktu.guvenlihaberlesme.client;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public final class KonsolYonetici {

    private final String kimlik;
    private final String hedefKimlik;
    private final ClientConfig.Mod mod;
    private final MesajYonetici mesajYonetici;
    private final DosyaYonetici dosyaYonetici;

    private final BlockingQueue<KonsolOlayi> olayKuyrugu = new LinkedBlockingQueue<>();

    private final Deque<KonsolOlayi> bekleyenOlaylar = new ArrayDeque<>();

    private volatile boolean calisiyor = true;

    // Karşı istemcinin hazır olup olmadığı.
    private volatile boolean karsiHazirMi = false;

    private enum OlayTuru {
        KULLANICI_GIRDISI,
        GELEN_MESAJ,
        GELEN_DOSYA,
        HATA,
        BAGLANTI_KAPANDI,
        PEER_STATUS,
        GIRDI_SONU
    }

    private enum Durum {
        MENU,
        MESAJ_GIRISI,
        PDF_YOLU,
        SONRASI
    }

    private record KonsolOlayi(OlayTuru tur, Object veri) {
    }

    public KonsolYonetici(
            String kimlik,
            String hedefKimlik,
            ClientConfig.Mod mod,
            MesajYonetici mesajYonetici,
            DosyaYonetici dosyaYonetici) {

        this.kimlik = kimlik;
        this.hedefKimlik = hedefKimlik;
        this.mod = mod;
        this.mesajYonetici = mesajYonetici;
        this.dosyaYonetici = dosyaYonetici;
    }

    public void gelenMesaj(String mesaj) {
        olayEkle(OlayTuru.GELEN_MESAJ, mesaj);
    }

    public void gelenDosya(Path dosya) {
        olayEkle(OlayTuru.GELEN_DOSYA, dosya);
    }

    public void hata(String mesaj) {
        olayEkle(OlayTuru.HATA, mesaj);
    }

    public void baglantiKapandi() {
        olayEkle(OlayTuru.BAGLANTI_KAPANDI, "");
    }

    /**
     * Sunucudan gelen PEER_STATUS mesajını işler.
     * Bu olay diğer ağ olayları gibi Enter beklemez.
     */
    public void karsiDurumuGuncelle(String durum) {
        olayEkle(OlayTuru.PEER_STATUS, durum);
    }

    private void olayEkle(OlayTuru tur, Object veri) {
        olayKuyrugu.offer(new KonsolOlayi(tur, veri));
    }

    public void calistir(Scanner scanner) {

        Durum durum = Durum.MENU;

        menuyuGoster();
        girdiOkumayiBaslat(scanner);

        while (calisiyor) {
            try {
                KonsolOlayi olay = olayKuyrugu.take();

                if (olay.tur() == OlayTuru.GIRDI_SONU) {
                    calisiyor = false;
                    continue;
                }

                // Karşı tarafın durumu anında güncellenir.
                if (olay.tur() == OlayTuru.PEER_STATUS) {
                    String peerDurumu = olay.veri().toString();

                    switch (peerDurumu) {
                        case "READY" -> {
                            karsiHazirMi = true;
                            System.out.println();
                            System.out.println(
                                    "[+] Karşı istemci hazır. "
                                            + "Mesaj ve PDF gönderebilirsiniz.");
                        }

                        case "WAITING" -> {
                            karsiHazirMi = false;
                            System.out.println();
                            System.out.println(
                                    "[*] Karşı istemci bekleniyor. "
                                            + "Gönderim seçenekleri kapalı.");
                        }

                        case "DISCONNECTED" -> {
                            karsiHazirMi = false;
                            System.out.println();
                            System.out.println(
                                    "[!] Karşı istemci bağlantıyı kesti. "
                                            + "Gönderim seçenekleri kapatıldı.");
                        }

                        default -> {
                            karsiHazirMi = false;
                            System.out.println();
                            System.out.println(
                                    "[!] Bilinmeyen karşı istemci durumu: "
                                            + peerDurumu);
                        }
                    }

                    if (durum == Durum.MENU) {
                        menuyuGoster();
                    }

                    continue;
                }

                // Gelen mesaj, dosya ve hata olayları Enter'a kadar bekletilir.
                if (konsolOlayiMi(olay.tur())) {
                    bekleyenOlaylar.offerLast(olay);
                    continue;
                }

                if (olay.tur() == OlayTuru.KULLANICI_GIRDISI) {

                    bekleyenOlaylariGoster();

                    if (!calisiyor) {
                        break;
                    }

                    String giris = ((String) olay.veri()).trim();

                    switch (durum) {

                        case MENU -> {
                            switch (giris) {

                                case "1" -> {
                                    if (!karsiHazirMi) {
                                        gonderimEngeliniGoster();
                                        menuyuGoster();
                                    } else {
                                        durum = Durum.MESAJ_GIRISI;
                                        System.out.print("Mesaj: ");
                                    }
                                }

                                case "2" -> {
                                    if (!karsiHazirMi) {
                                        gonderimEngeliniGoster();
                                        menuyuGoster();
                                    } else {
                                        durum = Durum.PDF_YOLU;
                                        System.out.print(
                                                "PDF dosyasının yolu: ");
                                    }
                                }

                                case "0" -> calisiyor = false;

                                default -> {
                                    System.out.println(
                                            "[!] Geçersiz seçim.");
                                    menuyuGoster();
                                }
                            }
                        }

                        case MESAJ_GIRISI -> {
                            if (!karsiHazirMi) {
                                gonderimEngeliniGoster();
                                durum = Durum.MENU;
                                menuyuGoster();
                                continue;
                            }

                            try {
                                mesajYonetici.metinGonder(
                                        (String) olay.veri());

                                durum = Durum.SONRASI;
                                sonrakiIslemMesajiniGoster();

                            } catch (Exception e) {
                                System.out.println(
                                        "[!] " + e.getMessage());

                                durum = Durum.MENU;
                                menuyuGoster();
                            }
                        }

                        case PDF_YOLU -> {
                            if (!karsiHazirMi) {
                                gonderimEngeliniGoster();
                                durum = Durum.MENU;
                                menuyuGoster();
                                continue;
                            }

                            try {
                                dosyaYonetici.pdfGonder(
                                        Path.of(
                                                olay.veri().toString().trim()));

                                durum = Durum.SONRASI;
                                sonrakiIslemMesajiniGoster();

                            } catch (Exception e) {
                                System.out.println(
                                        "[!] " + e.getMessage());

                                durum = Durum.MENU;
                                menuyuGoster();
                            }
                        }

                        case SONRASI -> {
                            if (giris.isEmpty()) {
                                durum = Durum.MENU;
                                menuyuGoster();

                            } else if (giris.equals("0")) {
                                calisiyor = false;

                            } else {
                                sonrakiIslemMesajiniGoster();
                            }
                        }
                    }
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                calisiyor = false;
            }
        }
    }

    private void gonderimEngeliniGoster() {
        System.out.println();
        System.out.println(
                "[!] Karşı istemci hazır değil. "
                        + "Şu anda mesaj veya PDF gönderemezsiniz.");
    }

    private boolean konsolOlayiMi(OlayTuru tur) {
        return tur == OlayTuru.GELEN_MESAJ
                || tur == OlayTuru.GELEN_DOSYA
                || tur == OlayTuru.HATA
                || tur == OlayTuru.BAGLANTI_KAPANDI;
    }

    private void bekleyenOlaylariGoster() {

        while (!bekleyenOlaylar.isEmpty() && calisiyor) {

            KonsolOlayi olay = bekleyenOlaylar.pollFirst();

            switch (olay.tur()) {

                case GELEN_MESAJ -> {
                    System.out.println();
                    System.out.println("--------------------------------");
                    System.out.println("GELEN MESAJ");
                    System.out.println(
                            "[" + hedefKimlik + "] " + olay.veri());
                    System.out.println("--------------------------------");
                }

                case GELEN_DOSYA -> {
                    System.out.println();
                    System.out.println(
                            "[" + hedefKimlik + "] PDF alındı.");
                    System.out.println(
                            ">>> Kaydedildi: " + olay.veri());
                }

                case HATA -> {
                    System.out.println();
                    System.out.println("[!] " + olay.veri());
                }

                case BAGLANTI_KAPANDI -> {
                    System.out.println();
                    System.out.println(
                            "[!] Sunucu bağlantısı kapandı.");
                    calisiyor = false;
                }

                default -> {
                    // Diğer olaylar burada işlenmez.
                }
            }
        }
    }

    private void girdiOkumayiBaslat(Scanner scanner) {

        Thread okuyucu = new Thread(() -> {
            try {
                while (calisiyor && scanner.hasNextLine()) {
                    olayEkle(
                            OlayTuru.KULLANICI_GIRDISI,
                            scanner.nextLine());
                }
            } finally {
                olayEkle(OlayTuru.GIRDI_SONU, "");
            }
        }, "istemci-konsol-girdi");

        okuyucu.setDaemon(true);
        okuyucu.start();
    }

    private void menuyuGoster() {

        System.out.println();
        System.out.println("========== HABERLEŞME ==========");
        System.out.println("İstemci: " + kimlik);
        System.out.println("Hedef  : " + hedefKimlik);
        System.out.println(
                "Mod    : "
                        + (mod == ClientConfig.Mod.GUVENLI
                                ? "GÜVENLİ"
                                : "GÜVENSİZ"));

        System.out.println();

        if (karsiHazirMi) {
            System.out.println("Karşı istemci: HAZIR");
            System.out.println("1 - Mesaj gönder");
            System.out.println("2 - PDF gönder");
        } else {
            System.out.println("Karşı istemci: BEKLENİYOR");
            System.out.println("Mesaj ve PDF gönderimi şu anda kapalı.");
        }

        System.out.println("0 - Çıkış");
        System.out.println();
        System.out.print("Seçiminiz: ");
    }

    private void sonrakiIslemMesajiniGoster() {
        System.out.println();
        System.out.println("Menü için Enter, çıkış için 0:");
    }

    public void kapat() {
        calisiyor = false;
    }
}
