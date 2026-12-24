
package ktu.guvenlihaberlesme.client;

import java.nio.file.Path;
import java.util.List;

public final class KonsolCiktiYonetici {

    public void menuyuGoster(
            String kimlik,
            String hedefKimlik,
            ClientConfig.Mod mod,
            boolean karsiHazirMi) {

        System.out.println();
        System.out.println("[" + kimlik + " -> " + hedefKimlik + "]");

        System.out.println(
                "Durum: " + hedefKimlik
                        + (karsiHazirMi ? " hazir" : " hazir degil"));

        System.out.println("Mod: " + mod);
        System.out.println();
        System.out.println("1 - Mesaj gonder");
        System.out.println("2 - PDF gonder");
        System.out.println("3 - Gelen mesajlar ve dosyalar");
        System.out.println("0 - Cikis");
        System.out.print("Seciminiz: ");
    }

    public void gelenlerMenuGoster(int mesajSayisi, int dosyaSayisi) {

        System.out.println();
        System.out.println("========== GELENLER ==========");
        System.out.println("1 - Gelen mesajlari goruntule ( " + mesajSayisi + ")");
        System.out.println("2 - Gelen PDF dosyalarini goruntule ( " + dosyaSayisi + ")");
        System.out.println("3 - Ana menuye don");
        System.out.print("Seciminiz: ");
    }

    public void gelenMesajlariGoster(List<String> mesajlar) {

        System.out.println();
        System.out.println("========== GELEN MESAJLAR ==========");

        if (mesajlar.isEmpty()) {
            System.out.println("Henuz gelen mesaj yok.");
            return;
        }

        int sayac = 1;

        for (String mesaj : mesajlar) {
            System.out.println();
            System.out.println("Mesaj " + sayac++);
            System.out.println("------------------------------");
            System.out.println(mesaj);
        }

        System.out.println();
        System.out.println("Toplam mesaj: " + mesajlar.size());
    }

    public void gelenDosyalariGoster(List<Path> dosyalar) {

        System.out.println();
        System.out.println("========== GELEN PDF DOSYALARI ==========");

        if (dosyalar.isEmpty()) {
            System.out.println("Henuz gelen PDF yok.");
            return;
        }

        int sayac = 1;

        for (Path dosya : dosyalar) {
            System.out.println();
            System.out.println("Dosya " + sayac++);
            System.out.println("Ad: " + dosya.getFileName());
            System.out.println("Kayit yolu: " + dosya);
        }

        System.out.println();
        System.out.println("Toplam PDF: " + dosyalar.size());
    }

    public void mesajIstegiGoster() {
        System.out.print("Mesaj: ");
    }

    public void sunucuImzasiDogrulandi() {
        System.out.println("[+] Sunucu ML-DSA-65 imzasi dogrulandi.");
    }

    public void oturumAnahtariKuruldu() {
        System.out.println("[+] AES-128 oturum anahtari kuruldu.");
    }

    public void pdfYoluIstegiGoster() {
        System.out.print("PDF dosyasinin yolu: ");
    }

    public void gonderimBasarili() {
        System.out.println(">>> Gonderildi");
    }

    public void pdfGonderimiBekleniyor() {
        System.out.println(
                ">>> PDF sunucuya gonderildi. Alici onayi bekleniyor.");
    }

    public void pdfAckGoster(AktarimProtokolu.Ack ack) {

        System.out.println();

        if (ack.basarili()) {
            System.out.println(
                    ">>> PDF aliciya basariyla teslim edildi.");
            System.out.println(
                    ">>> Alicinin SHA-256 ve boyut dogrulamasi basarili.");
        } else {
            System.err.println(
                    "[PDF TESLIM EDILEMEDI] " + ack.mesaj());
        }

        System.out.println();
    }

    public void hataGoster(String mesaj) {

        System.out.println();
        System.err.println("[HATA] " + mesaj);
    }

    public void karsiDurumunuGoster(String durum, String peer) {

        switch (durum) {

            case "READY" ->
                System.out.println(
                        "\n[" + peer
                                + " hazir. Mesaj ve dosya gonderebilirsiniz.]");

            case "WAITING" ->
                System.out.println(
                        "\n[" + peer + " henuz hazir degil.]");

            case "DISCONNECTED" ->
                System.out.println(
                        "\n[" + peer + " baglantiyi kapatti.]");

            default ->
                System.err.println(
                        "\n[HATA] Bilinmeyen istemci durumu.");
        }
    }

    public void sunucuAnahtariYuklendi(String parmakIzi) {
        System.out.println();
        System.out.println("[+] Sunucu acik anahtari dosyadan yuklendi.");
        System.out.println("[+] Sunucu parmak izi: " + parmakIzi);
    }

    public void baglantiKapandi() {
        System.out.println();
        System.out.println("Sunucu baglantisi kapandi.");
    }

    public void gonderimEngellendi() {

        System.out.println();
        System.out.println(
                "Karsi istemci hazir olmadigi icin gonderim yapilamiyor.");
    }

    public void gecersizSecim() {
        System.out.println("Gecersiz secim. Tekrar deneyin.");
    }

    public void bosMesajUyarisi() {
        System.out.println("Mesaj bos olamaz.");
    }

    public void pdfYoluBosUyarisi() {
        System.out.println("PDF dosyasinin yolu bos olamaz.");
    }

    public void sonrakiIslemIstegiGoster() {
        System.out.print("Menu icin Enter, cikis icin 0: ");
    }
}
