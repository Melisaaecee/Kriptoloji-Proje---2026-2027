
package ktu.guvenlihaberlesme.client;

import java.nio.file.Path;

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
                        + (karsiHazirMi ? " hazır" : " hazır değil"));

        System.out.println("Mod: " + mod);
        System.out.println();
        System.out.println("1 - Mesaj gönder");
        System.out.println("2 - PDF gönder");
        System.out.println("0 - Çıkış");
        System.out.print("Seçiminiz: ");
    }

    public void mesajIstegiGoster() {
        System.out.print("Mesaj: ");
    }

    public void pdfYoluIstegiGoster() {
        System.out.print("PDF dosyasının yolu: ");
    }

    public void gonderimBasarili() {
        System.out.println(">>> Gönderildi");
    }

    public void pdfGonderimiBekleniyor() {
        System.out.println(
                ">>> PDF sunucuya gönderildi. Alıcı onayı bekleniyor.");
    }

    public void pdfAckGoster(AktarimProtokolu.Ack ack) {

        System.out.println();

        if (ack.basarili()) {
            System.out.println(
                    ">>> PDF alıcıya başarıyla teslim edildi.");
            System.out.println(
                    ">>> Alıcının SHA-256 ve boyut doğrulaması başarılı.");
        } else {
            System.err.println(
                    "[PDF TESLİM EDİLEMEDİ] " + ack.mesaj());
        }

        System.out.println();
    }

    public void gelenMesajiGoster(String gonderen, String mesaj) {

        System.out.println();
        System.out.println("[" + gonderen + "]");
        System.out.println(mesaj);
        System.out.println();
    }

    public void gelenDosyayiGoster(String gonderen, Path dosya) {

        System.out.println();
        System.out.println("[" + gonderen + "]");
        System.out.println("PDF alındı.");
        System.out.println(">>> Kaydedildi: " + dosya);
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
                                    + " hazır. Mesaj ve dosya gönderebilirsiniz.]");

            case "WAITING" ->
                    System.out.println(
                            "\n[" + peer + " henüz hazır değil.]");

            case "DISCONNECTED" ->
                    System.out.println(
                            "\n[" + peer + " bağlantıyı kapattı.]");

            default ->
                    System.err.println(
                            "\n[HATA] Bilinmeyen istemci durumu.");
        }
    }

    public void baglantiKapandi() {

        System.out.println();
        System.out.println("Sunucu bağlantısı kapandı.");
    }

    public void gonderimEngellendi() {

        System.out.println();
        System.out.println(
                "Karşı istemci hazır olmadığı için gönderim yapılamıyor.");
    }

    public void gecersizSecim() {
        System.out.println("Geçersiz seçim. Tekrar deneyin.");
    }

    public void bosMesajUyarisi() {
        System.out.println("Mesaj boş olamaz.");
    }

    public void pdfYoluBosUyarisi() {
        System.out.println("PDF dosyasının yolu boş olamaz.");
    }

    public void sonrakiIslemIstegiGoster() {
        System.out.print("Menü için Enter, çıkış için 0: ");
    }
}
