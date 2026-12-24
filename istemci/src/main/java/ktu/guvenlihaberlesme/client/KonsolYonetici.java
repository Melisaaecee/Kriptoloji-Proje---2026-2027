
package ktu.guvenlihaberlesme.client;

import java.io.IOException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Set;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.ArrayList;

public final class KonsolYonetici {

    private enum Durum {
        MENU,
        MESAJ_GIRISI,
        PDF_YOLU,
        SONRASI,
        GELENLER_MENU
    }

    private record PeerDurum(String durum, String peer) {
    }

    private final String kimlik;
    private final String hedefKimlik;
    private final ClientConfig.Mod mod;

    private final MesajYonetici mesajYonetici;
    private final DosyaYonetici dosyaYonetici;

    private final KonsolGirdiYonetici girdiYonetici;
    private final KonsolCiktiYonetici ciktiYonetici;

    private final Deque<String> gelenMesajlar = new ArrayDeque<>();
    private final Deque<Path> gelenDosyalar = new ArrayDeque<>();

    private final Set<String> beklenenAktarimlar = ConcurrentHashMap.newKeySet();

    private volatile boolean calisiyor = true;
    private boolean karsiHazirMi;

    private Durum durum = Durum.MENU;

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

        this.girdiYonetici = new KonsolGirdiYonetici();
        this.ciktiYonetici = new KonsolCiktiYonetici();
    }

    public void calistir(Scanner scanner) {

        girdiYonetici.baslat(scanner);

        while (calisiyor) {

            try {
                KonsolGirdiYonetici.Olay olay = girdiYonetici.sonrakiOlayiAl();

                olayiIsle(olay);

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();
                calisiyor = false;
            }
        }
    }

    private void olayiIsle(KonsolGirdiYonetici.Olay olay) {

        if (olay.tur() == KonsolGirdiYonetici.OlayTuru.KULLANICI_GIRDISI) {

            girdiYonetici.girdiBekleniyor(false);
            bekleyenOlaylariIsle();

            if (calisiyor) {
                kullaniciGirdisiniIsle((String) olay.veri());
            }

            return;
        }

        if (olay.tur() == KonsolGirdiYonetici.OlayTuru.GIRDI_SONU) {
            calisiyor = false;
            return;
        }

        if (olay.tur() == KonsolGirdiYonetici.OlayTuru.PEER_STATUS) {

            if (girdiYonetici.girdiBekleniyor()) {

                peerDurumunuGuncelle((String) olay.veri());
                girdiYonetici.bekleyenOlaylariEkle(olay);

            } else {
                peerDurumunuIsle((String) olay.veri());
            }

            return;
        }

        if (olay.tur() == KonsolGirdiYonetici.OlayTuru.BAGLANTI_KAPANDI) {
            agOlayiniIsle(olay);
            return;
        }

        if (girdiYonetici.girdiBekleniyor()) {
            girdiYonetici.bekleyenOlaylariEkle(olay);
        } else {
            agOlayiniIsle(olay);
        }
    }

    private void bekleyenOlaylariIsle() {

        KonsolGirdiYonetici.Olay olay;

        while ((olay = girdiYonetici.bekleyenOlayiAl()) != null) {

            if (olay.tur() == KonsolGirdiYonetici.OlayTuru.PEER_STATUS) {

                peerDurumunuIsle((String) olay.veri());

            } else {

                agOlayiniIsle(olay);
            }

            if (!calisiyor) {
                break;
            }
        }
    }

    private void agOlayiniIsle(KonsolGirdiYonetici.Olay olay) {

        switch (olay.tur()) {

            case GELEN_MESAJ ->
                gelenMesajlar.addLast((String) olay.veri());

            case GELEN_DOSYA ->
                gelenDosyalar.addLast((Path) olay.veri());

            case PDF_ACK ->
                pdfAckIsle((AktarimProtokolu.Ack) olay.veri());

            case HATA ->
                ciktiYonetici.hataGoster(
                        (String) olay.veri());

            case BAGLANTI_KAPANDI -> {
                ciktiYonetici.baglantiKapandi();
                calisiyor = false;
                girdiYonetici.kapat();
            }

            case PEER_STATUS ->
                peerDurumunuIsle((String) olay.veri());

            default -> {
                // Kullanıcı girdisi burada işlenmez.
            }
        }
    }

    private void pdfAckIsle(AktarimProtokolu.Ack ack) {

        // Yalnızca bu istemcinin gönderdiği bir aktarımın ACK'si
        // kabul edilir.
        if (!beklenenAktarimlar.remove(ack.aktarimId())) {
            return;
        }

        ciktiYonetici.pdfAckGoster(ack);
    }

    private void kullaniciGirdisiniIsle(String giris) {

        if (giris.trim().equals("3")) {

            if (durum == Durum.GELENLER_MENU) {
                menuyuGoster();
                return;
            }
        }

        if (giris.trim().equals("0")) {
            calisiyor = false;
            girdiYonetici.kapat();
            return;
        }

        switch (durum) {

            case MENU -> menuSeciminiIsle(giris);

            case MESAJ_GIRISI -> mesajGonder(giris);

            case PDF_YOLU -> pdfGonder(giris);

            case SONRASI -> sonrakiIslemiIsle(giris);

            case GELENLER_MENU -> gelenlerSeciminiIsle(giris);
        }
    }

    private void menuSeciminiIsle(String secim) {

        switch (secim) {

            case "1" -> {

                if (!karsiHazirMi) {
                    ciktiYonetici.gonderimEngellendi();
                    menuyuGoster();
                    return;
                }

                durum = Durum.MESAJ_GIRISI;
                ciktiYonetici.mesajIstegiGoster();
                girdiYonetici.girdiBekleniyor(true);
            }

            case "2" -> {

                if (!karsiHazirMi) {
                    ciktiYonetici.gonderimEngellendi();
                    menuyuGoster();
                    return;
                }

                durum = Durum.PDF_YOLU;
                ciktiYonetici.pdfYoluIstegiGoster();
                girdiYonetici.girdiBekleniyor(true);
            }

            case "3" -> gelenlerMenuGoster();

            default -> {
                ciktiYonetici.gecersizSecim();
                menuyuGoster();
            }
        }
    }

    private void gelenlerMenuGoster() {

        durum = Durum.GELENLER_MENU;

        ciktiYonetici.gelenlerMenuGoster(
                gelenMesajlar.size(),
                gelenDosyalar.size());

        girdiYonetici.girdiBekleniyor(true);
    }

    private void gelenlerSeciminiIsle(String secim) {

        switch (secim) {

            case "1" -> {

                ciktiYonetici.gelenMesajlariGoster(
                        new ArrayList<>(gelenMesajlar));

                gelenlerMenuGoster();
            }

            case "2" -> {

                ciktiYonetici.gelenDosyalariGoster(
                        new ArrayList<>(gelenDosyalar));

                gelenlerMenuGoster();
            }

            default -> {
                ciktiYonetici.gecersizSecim();
                gelenlerMenuGoster();
            }
        }
    }

    private void mesajGonder(String metin) {

        if (metin.isBlank()) {
            ciktiYonetici.bosMesajUyarisi();
            sonrakiIslemEkraniniGoster();
            return;
        }

        if (!karsiHazirMi) {
            ciktiYonetici.gonderimEngellendi();
            sonrakiIslemEkraniniGoster();
            return;
        }

        try {
            mesajYonetici.metinGonder(metin);

        } catch (IOException | GeneralSecurityException e) {

            ciktiYonetici.hataGoster(
                    "Mesaj gönderilemedi: " + e.getMessage());
        }

        sonrakiIslemEkraniniGoster();
    }

    private void pdfGonder(String yol) {

        if (yol.isBlank()) {
            ciktiYonetici.pdfYoluBosUyarisi();
            sonrakiIslemEkraniniGoster();
            return;
        }

        if (!karsiHazirMi) {
            ciktiYonetici.gonderimEngellendi();
            sonrakiIslemEkraniniGoster();
            return;
        }

        try {
            String aktarimId = dosyaYonetici.pdfGonder(Path.of(yol.trim()));

            beklenenAktarimlar.add(aktarimId);

            ciktiYonetici.pdfGonderimiBekleniyor();

        } catch (IOException | GeneralSecurityException
                | RuntimeException e) {

            ciktiYonetici.hataGoster(
                    "PDF gönderilemedi: " + e.getMessage());
        }

        sonrakiIslemEkraniniGoster();
    }

    private void sonrakiIslemiIsle(String giris) {

        if (giris.isBlank()) {
            menuyuGoster();

        } else {
            ciktiYonetici.gecersizSecim();
            sonrakiIslemEkraniniGoster();
        }
    }

    private void sonrakiIslemEkraniniGoster() {

        durum = Durum.SONRASI;

        ciktiYonetici.sonrakiIslemIstegiGoster();
        girdiYonetici.girdiBekleniyor(true);
    }

    private void menuyuGoster() {

        if (!calisiyor) {
            girdiYonetici.girdiBekleniyor(false);
            return;
        }

        if (!karsiHazirMi) {
            durum = Durum.MENU;
            girdiYonetici.girdiBekleniyor(false);
            return;
        }

        durum = Durum.MENU;

        ciktiYonetici.menuyuGoster(
                kimlik,
                hedefKimlik,
                mod,
                karsiHazirMi);

        girdiYonetici.girdiBekleniyor(true);
    }

    private void peerDurumunuGuncelle(String veri) {

        try {
            PeerDurum peerDurum = peerDurumunuCoz(veri);
            karsiHazirMi = peerDurum.durum().equals("READY");

        } catch (IllegalArgumentException e) {
            karsiHazirMi = false;
        }
    }

    private void peerDurumunuIsle(String veri) {

        try {
            PeerDurum peerDurum = peerDurumunuCoz(veri);

            karsiHazirMi = peerDurum.durum().equals("READY");

            ciktiYonetici.karsiDurumunuGoster(
                    peerDurum.durum(),
                    peerDurum.peer());

            if (karsiHazirMi && durum == Durum.MENU) {
                menuyuGoster();
            }

        } catch (IllegalArgumentException e) {

            karsiHazirMi = false;
            ciktiYonetici.hataGoster(e.getMessage());
        }
    }

    private PeerDurum peerDurumunuCoz(String veri) {

        if (veri == null || veri.isBlank()) {
            throw new IllegalArgumentException(
                    "Karşı istemciden geçersiz durum bilgisi geldi.");
        }

        String durumBilgisi = null;
        String peerBilgisi = null;

        for (String parca : veri.split(";")) {

            String[] alan = parca.split("=", 2);

            if (alan.length != 2) {
                continue;
            }

            if (alan[0].equals("STATUS")) {
                durumBilgisi = alan[1];

            } else if (alan[0].equals("PEER")) {
                peerBilgisi = alan[1];
            }
        }

        if (durumBilgisi == null
                || peerBilgisi == null
                || !peerBilgisi.equals(hedefKimlik)) {

            throw new IllegalArgumentException(
                    "Karşı istemci durum bilgisi doğrulanamadı.");
        }

        if (!durumBilgisi.equals("READY")
                && !durumBilgisi.equals("WAITING")
                && !durumBilgisi.equals("DISCONNECTED")) {

            throw new IllegalArgumentException(
                    "Geçersiz istemci durumu: " + durumBilgisi);
        }

        return new PeerDurum(durumBilgisi, peerBilgisi);
    }

    public void gelenMesaj(String mesaj) {

        girdiYonetici.olayEkle(
                KonsolGirdiYonetici.OlayTuru.GELEN_MESAJ,
                mesaj);
    }

    public void gelenDosya(Path dosya) {

        girdiYonetici.olayEkle(
                KonsolGirdiYonetici.OlayTuru.GELEN_DOSYA,
                dosya);
    }

    public void pdfAck(AktarimProtokolu.Ack ack) {

        girdiYonetici.olayEkle(
                KonsolGirdiYonetici.OlayTuru.PDF_ACK,
                ack);
    }

    public void hata(String mesaj) {

        girdiYonetici.olayEkle(
                KonsolGirdiYonetici.OlayTuru.HATA,
                mesaj);
    }

    public void baglantiKapandi() {

        girdiYonetici.olayEkle(
                KonsolGirdiYonetici.OlayTuru.BAGLANTI_KAPANDI,
                null);
    }

    public void karsiDurumuGuncelle(String veri) {

        girdiYonetici.olayEkle(
                KonsolGirdiYonetici.OlayTuru.PEER_STATUS,
                veri);
    }

    public void kapat() {

        calisiyor = false;
        girdiYonetici.kapat();
    }
}
