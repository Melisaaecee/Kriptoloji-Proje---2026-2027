
package ktu.guvenlihaberlesme.ui.ekranlar;

import ktu.guvenlihaberlesme.client.AktarimProtokolu;
import ktu.guvenlihaberlesme.client.ClientConfig;
import ktu.guvenlihaberlesme.ui.servis.ArayuzIstemciServisi;
import ktu.guvenlihaberlesme.ui.tasarim.ArayuzStilleri;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class IstemciAnaEkrani {

    private final ArayuzIstemciServisi servis;
    private final String kimlik, hedefKimlik;
    private final ClientConfig.Mod mod;
    private final Runnable cikis;
    private final BorderPane anaPanel = new BorderPane();
    private final List<String> gelenDosyalar = new ArrayList<>();

    private VBox anaIcerik;
    private ScrollPane ortaKaydirma;
    private Label baglantiDurumu, karsiTarafDurumu;
    private Label beklemeBaslik, beklemeAciklama;
    private TextArea mesajGecmisi;
    private TextField mesajAlani;
    private ListView<String> gelenDosyaListesi;
    private Button mesajButonu, dosyaButonu, gelenDosyalarButonu;

    public IstemciAnaEkrani(ArayuzIstemciServisi servis, String kimlik, String hedefKimlik,
                            ClientConfig.Mod mod, Runnable cikis) {
        this.servis = servis;
        this.kimlik = kimlik;
        this.hedefKimlik = hedefKimlik;
        this.mod = mod;
        this.cikis = cikis;
    }

    public Parent olustur() {
        anaPanel.setTop(ustBolumOlustur());
        anaIcerik = anaIcerikOlustur();
        ortaKaydirma = ArayuzStilleri.ekraniKaydirilabilirYap(anaIcerik);
        anaPanel.setCenter(ortaKaydirma);
        anaPanel.setStyle(ArayuzStilleri.anaPanel());
        menuDurumunuGuncelle(false);
        return anaPanel;
    }

    private VBox ustBolumOlustur() {
        Label baslik = new Label("Güvenli Haberleşme");
        baslik.setStyle(ArayuzStilleri.baslik());

        baglantiDurumu = new Label(kimlik + "  |  " + mod);
        baglantiDurumu.setStyle(ArayuzStilleri.basariliDurum());

        karsiTarafDurumu = new Label(hedefKimlik + " - Bekleniyor");
        karsiTarafDurumu.setStyle(ArayuzStilleri.aciklama());

        VBox bilgiAlani = new VBox(5, baslik, baglantiDurumu, karsiTarafDurumu);

        mesajButonu = menuButonu("Mesaj Gönder");
        dosyaButonu = menuButonu("Dosya Gönder");
        gelenDosyalarButonu = menuButonu("Gelen Dosyalar");

        Button cikisButonu = new Button("Çıkış Yap");
        cikisButonu.setStyle(ArayuzStilleri.ikincilButon());

        mesajButonu.setOnAction(e -> mesajEkraniniGoster());
        dosyaButonu.setOnAction(e -> dosyaEkraniniGoster());
        gelenDosyalarButonu.setOnAction(e -> gelenDosyalarEkraniniGoster());

        cikisButonu.setOnAction(e -> {
            servis.close();
            cikis.run();
        });

        HBox menu = new HBox(10, mesajButonu, dosyaButonu, gelenDosyalarButonu, cikisButonu);
        menu.setAlignment(Pos.CENTER_LEFT);

        VBox ustBolum = new VBox(15, bilgiAlani, menu);
        ustBolum.setPadding(new Insets(22, 28, 18, 28));
        ustBolum.setStyle(ArayuzStilleri.ustBolum());

        return ustBolum;
    }

    private Button menuButonu(String metin) {
        Button buton = new Button(metin);
        buton.setStyle(ArayuzStilleri.birincilButon());
        return buton;
    }

    private VBox anaIcerikOlustur() {
        Label baslik = new Label("Mesajlaşma");
        baslik.setStyle(ArayuzStilleri.altBaslik());

        Label aciklama = new Label("Karşı tarafla mesajlarınızı buradan takip edebilirsiniz.");
        aciklama.setStyle(ArayuzStilleri.aciklama());

        mesajGecmisi = new TextArea();
        mesajGecmisi.setEditable(false);
        mesajGecmisi.setWrapText(true);
        mesajGecmisi.setPromptText("Henüz mesaj bulunmuyor.");
        mesajGecmisi.setPrefHeight(350);
        mesajGecmisi.setStyle(ArayuzStilleri.metinAlani());

        mesajAlani = new TextField();
        mesajAlani.setPromptText("Mesajınızı yazın...");
        mesajAlani.setStyle(ArayuzStilleri.metinGirisi());

        Button gonderButonu = menuButonu("Gönder");
        gonderButonu.setOnAction(e -> mesajGonder());
        mesajAlani.setOnAction(e -> mesajGonder());

        HBox gonderimAlani = new HBox(10, mesajAlani, gonderButonu);
        gonderimAlani.setAlignment(Pos.CENTER);
        HBox.setHgrow(mesajAlani, Priority.ALWAYS);

        beklemeBaslik = new Label("Karşı istemci bekleniyor...");
        beklemeBaslik.setStyle(ArayuzStilleri.aciklama());

        beklemeAciklama = new Label("Mesaj ve dosya aktarımı için iki istemcinin de bağlanması gerekiyor.");
        beklemeAciklama.setWrapText(true);
        beklemeAciklama.setStyle(ArayuzStilleri.aciklama());

        VBox durumAlani = new VBox(5, beklemeBaslik, beklemeAciklama);
        VBox icerik = new VBox(12, baslik, aciklama, mesajGecmisi, gonderimAlani, durumAlani);
        icerik.setPadding(new Insets(28));
        VBox.setVgrow(mesajGecmisi, Priority.ALWAYS);

        return icerik;
    }

    private void menuDurumunuGuncelle(boolean hazir) {
        if (mesajButonu == null || dosyaButonu == null || gelenDosyalarButonu == null) return;

        mesajButonu.setVisible(hazir);
        mesajButonu.setManaged(hazir);
        dosyaButonu.setVisible(hazir);
        dosyaButonu.setManaged(hazir);
        gelenDosyalarButonu.setVisible(hazir);
        gelenDosyalarButonu.setManaged(hazir);

        if (beklemeBaslik != null) {
            beklemeBaslik.setText(hazir ? "Haberleşme hazır" : "Karşı istemci bekleniyor...");
            beklemeAciklama.setText(hazir
                    ? "Mesaj ve dosya aktarımına başlayabilirsiniz."
                    : "İşlemleri kullanabilmek için iki istemcinin de hazır olması gerekiyor.");
            beklemeBaslik.setStyle(hazir
                    ? ArayuzStilleri.basariliDurum()
                    : ArayuzStilleri.aciklama());
        }
    }

    private void mesajEkraniniGoster() {
        ortaKaydirma.setContent(anaIcerik);
        ortaKaydirma.setVvalue(0);
        if (mesajAlani != null) mesajAlani.requestFocus();
    }

    private void mesajGonder() {
        String metin = mesajAlani.getText();
        if (metin == null || metin.isBlank()) return;
        servis.mesajGonder(metin);
        mesajAlani.clear();
    }

    private void dosyaEkraniniGoster() {
        Label baslik = new Label("PDF Dosyası Gönder");
        baslik.setStyle(ArayuzStilleri.altBaslik());

        Label aciklama = new Label("Karşı tarafa göndermek istediğiniz PDF dosyasını seçin.");
        aciklama.setStyle(ArayuzStilleri.aciklama());

        Label secilenDosya = new Label("Henüz dosya seçilmedi.");
        secilenDosya.setStyle(ArayuzStilleri.aciklama());

        Button dosyaSec = menuButonu("PDF Seç");
        Button gonder = menuButonu("Dosyayı Gönder");
        Button geriDon = new Button("Mesajlaşmaya Dön");
        geriDon.setStyle(ArayuzStilleri.ikincilButon());

        final Path[] secilenYol = new Path[1];

        dosyaSec.setOnAction(e -> {
            FileChooser secici = new FileChooser();
            secici.setTitle("PDF Dosyası Seç");
            secici.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Dosyaları", "*.pdf"));

            File dosya = secici.showOpenDialog(anaPanel.getScene().getWindow());
            if (dosya != null) {
                secilenYol[0] = dosya.toPath();
                secilenDosya.setText(dosya.getName());
            }
        });

        gonder.setOnAction(e -> {
            if (secilenYol[0] == null) {
                bilgiGoster("Lütfen önce bir PDF dosyası seçin.");
                return;
            }
            servis.pdfGonder(secilenYol[0]);
        });

        geriDon.setOnAction(e -> mesajEkraniniGoster());

        VBox icerik = new VBox(18, baslik, aciklama, secilenDosya, dosyaSec, gonder, geriDon);
        icerik.setAlignment(Pos.CENTER);
        icerik.setPadding(new Insets(30));

        ortaKaydirma.setContent(icerik);
        ortaKaydirma.setVvalue(0);
    }

    private void gelenDosyalarEkraniniGoster() {
        Label baslik = new Label("Gelen Dosyalar");
        baslik.setStyle(ArayuzStilleri.altBaslik());

        Label aciklama = new Label("Karşı taraftan aldığınız PDF dosyaları.");
        aciklama.setStyle(ArayuzStilleri.aciklama());

        gelenDosyaListesi = new ListView<>();
        gelenDosyaListesi.getItems().setAll(gelenDosyalar);
        gelenDosyaListesi.setPlaceholder(new Label("Henüz alınan PDF dosyası bulunmuyor."));
        gelenDosyaListesi.setStyle(ArayuzStilleri.liste());

        Button geriDon = new Button("Mesajlaşmaya Dön");
        geriDon.setStyle(ArayuzStilleri.ikincilButon());
        geriDon.setOnAction(e -> mesajEkraniniGoster());

        VBox icerik = new VBox(12, baslik, aciklama, gelenDosyaListesi, geriDon);
        icerik.setPadding(new Insets(28));
        VBox.setVgrow(gelenDosyaListesi, Priority.ALWAYS);

        ortaKaydirma.setContent(icerik);
        ortaKaydirma.setVvalue(0);
    }

    private void bilgiGoster(String metin) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Bilgi");
        alert.setHeaderText(null);
        alert.setContentText(metin);
        alert.show();
    }

    public void mesajGeldi(String metin) {
        Platform.runLater(() -> {
            if (mesajGecmisi == null) return;
            mesajGecmisi.appendText("Karşı taraf: " + metin + "\n\n");
            mesajGecmisi.positionCaret(mesajGecmisi.getLength());
        });
    }

    public void mesajGonderildi(String metin) {
        Platform.runLater(() -> {
            if (mesajGecmisi == null) return;
            mesajGecmisi.appendText("Ben: " + metin + "\n\n");
            mesajGecmisi.positionCaret(mesajGecmisi.getLength());
        });
    }

    public void dosyaGeldi(Path dosyaYolu) {
        Platform.runLater(() -> {
            String dosyaAdi = dosyaYolu.getFileName().toString();
            gelenDosyalar.add(dosyaAdi);
            if (gelenDosyaListesi != null) gelenDosyaListesi.getItems().setAll(gelenDosyalar);
        });
    }

    public void pdfAktarimSonucu(AktarimProtokolu.Ack ack) {
        Platform.runLater(() -> {
            String sonuc = ack.basarili()
                    ? "PDF alıcıya ulaştı."
                    : "PDF aktarımı başarısız: " + ack.mesaj();
            bilgiGoster(sonuc);
        });
    }

    public void karsiTarafDurumuDegisti(String durum) {
        Platform.runLater(() -> {
            boolean hazir = "READY".equalsIgnoreCase(durum);

            if (karsiTarafDurumu != null) {
                String gorunenDurum = hazir ? "Hazır"
                        : "DISCONNECTED".equalsIgnoreCase(durum) ? "Bağlantı kesildi"
                        : "Bekleniyor";

                karsiTarafDurumu.setText(hedefKimlik + " - " + gorunenDurum);
                karsiTarafDurumu.setStyle(hazir
                        ? ArayuzStilleri.basariliDurum()
                        : ArayuzStilleri.aciklama());
            }

            menuDurumunuGuncelle(hazir);
        });
    }

    public void bildirim(String metin) {
        Platform.runLater(() -> bilgiGoster(metin));
    }

    public void hata(String metin) {
        Platform.runLater(() -> bilgiGoster(metin));
    }

    public void baglantiKesildi() {
        Platform.runLater(() -> {
            if (baglantiDurumu != null) {
                baglantiDurumu.setText("Sunucu bağlantısı kesildi.");
                baglantiDurumu.setStyle(ArayuzStilleri.hataliDurum());
            }
            menuDurumunuGuncelle(false);
            bilgiGoster("Sunucu bağlantısı kesildi.");
        });
    }
}
