
package ktu.guvenlihaberlesme.ui.ekranlar;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

import ktu.guvenlihaberlesme.ui.servis.SunucuYonetimServisi;
import ktu.guvenlihaberlesme.ui.tasarim.ArayuzStilleri;

public class SunucuYonetimEkrani {

        private final SunucuYonetimServisi sunucuServisi;
        private final Runnable cikis;

        private Label durum;
        private Label baglantiSayisi;
        private Label mesaj;

        private TextField portAlani;

        private Button baslatButonu;
        private Button durdurButonu;
        private Button cikisButonu;

        private Timeline durumGuncelleme;
        private TextArea islemGunlugu;

        public SunucuYonetimEkrani(
                        SunucuYonetimServisi sunucuServisi,
                        Runnable cikis) {
                this.sunucuServisi = sunucuServisi;
                this.cikis = cikis;
        }

        public Parent olustur() {

                BorderPane anaPanel = new BorderPane();
                anaPanel.setStyle(ArayuzStilleri.anaPanel());
                anaPanel.setTop(ustBolumOlustur());

                ScrollPane kaydirma = ArayuzStilleri.ekraniKaydirilabilirYap(
                                anaIcerikOlustur());

                anaPanel.setCenter(kaydirma);

                return anaPanel;
        }

        private HBox ustBolumOlustur() {

                Label baslik = new Label("Güvenli Haberleşme");
                baslik.setStyle(ArayuzStilleri.baslik());

                Label aciklama = new Label(
                                "Sunucu kontrol ve bağlantı yönetim paneli");
                aciklama.setStyle(ArayuzStilleri.aciklama());

                VBox baslikAlani = new VBox(5, baslik, aciklama);

                cikisButonu = new Button("Çıkış Yap");
                cikisButonu.setStyle(ArayuzStilleri.ikincilButon());
                cikisButonu.setOnAction(event -> uygulamadanCik());

                HBox ustBolum = new HBox(
                                15,
                                baslikAlani,
                                cikisButonu);

                ustBolum.setAlignment(Pos.CENTER_LEFT);
                ustBolum.setPadding(new Insets(22, 28, 18, 28));
                ustBolum.setStyle(ArayuzStilleri.ustBolum());

                HBox.setHgrow(baslikAlani, Priority.ALWAYS);

                return ustBolum;
        }

        private VBox anaIcerikOlustur() {

                Label baslik = new Label("Sunucu Yönetimi");
                baslik.setStyle(ArayuzStilleri.altBaslik());

                Label durumBasligi = new Label("Sunucu Durumu");
                durumBasligi.setStyle(ArayuzStilleri.aciklama());

                durum = new Label("● Durduruldu");
                durum.setStyle(ArayuzStilleri.hataliDurum());

                VBox durumAlani = new VBox(8, durumBasligi, durum);

                Label portBasligi = new Label("Port Numarası");
                portBasligi.setStyle(ArayuzStilleri.aciklama());

                portAlani = new TextField("5000");
                portAlani.setPromptText("Port numarası");
                portAlani.setMaxWidth(220);
                portAlani.setStyle(ArayuzStilleri.metinGirisi());
                portAlani.setOnAction(event -> sunucuyuBaslat());

                baslatButonu = new Button("Sunucuyu Başlat");
                baslatButonu.setPrefSize(180, 42);
                baslatButonu.setStyle(ArayuzStilleri.birincilButon());

                durdurButonu = new Button("Sunucuyu Durdur");
                durdurButonu.setPrefSize(180, 42);
                durdurButonu.setDisable(true);
                durdurButonu.setStyle(ArayuzStilleri.ikincilButon());

                baslatButonu.setOnAction(event -> sunucuyuBaslat());
                durdurButonu.setOnAction(event -> sunucuyuDurdur());

                HBox butonlar = new HBox(12, baslatButonu, durdurButonu);
                butonlar.setAlignment(Pos.CENTER_LEFT);

                baglantiSayisi = new Label("Bağlı istemci: 0 / 2");
                baglantiSayisi.setStyle(
                                "-fx-font-size: 14px;"
                                                + "-fx-font-weight: bold;"
                                                + "-fx-text-fill: " + ArayuzStilleri.KOYU_METIN + ";");

                mesaj = new Label("Sunucu henüz başlatılmadı.");
                mesaj.setWrapText(true);
                mesaj.setStyle(ArayuzStilleri.aciklama());

                VBox kontrolKarti = new VBox(
                                15,
                                baslik,
                                durumAlani,
                                portBasligi,
                                portAlani,
                                butonlar,
                                baglantiSayisi,
                                mesaj);

                kontrolKarti.setPadding(new Insets(22));
                kontrolKarti.setStyle(ArayuzStilleri.kart());

                Label gunlukBasligi = new Label("Sunucu İşlem Günlüğü");
                gunlukBasligi.setStyle(ArayuzStilleri.altBaslik());

                islemGunlugu = new TextArea();
                islemGunlugu.setEditable(false);
                islemGunlugu.setWrapText(true);
                islemGunlugu.setPrefRowCount(20);
                islemGunlugu.setPrefHeight(420);
                islemGunlugu.setMinHeight(280);
                islemGunlugu.setMaxHeight(420);
                islemGunlugu.setStyle(
                                ArayuzStilleri.metinAlani()
                                                + "-fx-font-family: 'Consolas';"
                                                + "-fx-font-size: 12px;");

                VBox gunlukKarti = new VBox(12, gunlukBasligi, islemGunlugu);
                gunlukKarti.setPadding(new Insets(22));
                gunlukKarti.setStyle(ArayuzStilleri.kart());

                VBox icerik = new VBox(14, kontrolKarti, gunlukKarti);
                icerik.setPadding(new Insets(28));

                sunucuServisi.olayDinleyicisiAta(log -> Platform.runLater(() -> {
                        islemGunlugu.appendText(log + "\n");
                        islemGunlugu.positionCaret(islemGunlugu.getLength());
                }));

                return icerik;
        }

        private void sunucuyuBaslat() {

                int port;

                try {
                        port = Integer.parseInt(portAlani.getText().trim());

                        if (port < 1 || port > 65535) {
                                mesaj.setText("Port numarası 1-65535 arasında olmalıdır.");
                                return;
                        }

                } catch (NumberFormatException e) {
                        mesaj.setText("Lütfen geçerli bir port numarası girin.");
                        return;
                }

                butonlariKilitle();
                mesaj.setText("Sunucu başlatılıyor...");

                Task<Void> gorev = new Task<>() {
                        @Override
                        protected Void call() throws Exception {
                                sunucuServisi.baslat(port);
                                return null;
                        }
                };

                gorev.setOnSucceeded(event -> {
                        durum.setText("● Çalışıyor");
                        durum.setStyle(ArayuzStilleri.basariliDurum());
                        mesaj.setText(port + " portunda sunucu başlatıldı.");

                        portAlani.setDisable(true);
                        baslatButonu.setDisable(true);
                        durdurButonu.setDisable(false);

                        durumGuncellemesiniBaslat();
                });

                gorev.setOnFailed(event -> {
                        mesaj.setText(
                                        "Sunucu başlatılamadı: "
                                                        + gorev.getException().getMessage());
                        butonlariSerbestBirak();
                });

                Thread thread = new Thread(gorev, "gui-sunucu-baslat");
                thread.setDaemon(true);
                thread.start();
        }

        private void sunucuyuDurdur() {

                butonlariKilitle();
                mesaj.setText("Sunucu durduruluyor...");

                if (durumGuncelleme != null) {
                        durumGuncelleme.stop();
                }

                Task<Void> gorev = new Task<>() {
                        @Override
                        protected Void call() {
                                sunucuServisi.durdur();
                                return null;
                        }
                };

                gorev.setOnSucceeded(event -> {
                        durum.setText("● Durduruldu");
                        durum.setStyle(ArayuzStilleri.hataliDurum());
                        baglantiSayisi.setText("Bağlı istemci: 0 / 2");
                        mesaj.setText("Sunucu durduruldu.");

                        portAlani.setDisable(false);
                        baslatButonu.setDisable(false);
                        durdurButonu.setDisable(true);
                });

                gorev.setOnFailed(event -> {
                        mesaj.setText("Sunucu durdurulurken hata oluştu.");
                        butonlariSerbestBirak();
                });

                Thread thread = new Thread(gorev, "gui-sunucu-durdur");
                thread.setDaemon(true);
                thread.start();
        }

        private void uygulamadanCik() {

                cikisButonu.setDisable(true);
                baslatButonu.setDisable(true);
                durdurButonu.setDisable(true);

                if (durumGuncelleme != null) {
                        durumGuncelleme.stop();
                }

                if (!sunucuServisi.calisiyorMu()) {
                        cikis.run();
                        return;
                }

                mesaj.setText("Sunucu kapatılıyor...");

                Task<Void> gorev = new Task<>() {
                        @Override
                        protected Void call() {
                                sunucuServisi.durdur();
                                return null;
                        }
                };

                gorev.setOnSucceeded(event -> cikis.run());

                gorev.setOnFailed(event -> {
                        mesaj.setText("Sunucu kapatılamadı. Çıkış işlemi iptal edildi.");
                        cikisButonu.setDisable(false);
                        butonlariSerbestBirak();
                });

                Thread thread = new Thread(gorev, "gui-sunucu-cikis");
                thread.setDaemon(true);
                thread.start();
        }

        private void butonlariKilitle() {
                baslatButonu.setDisable(true);
                durdurButonu.setDisable(true);
                portAlani.setDisable(true);
        }

        private void butonlariSerbestBirak() {
                boolean calisiyor = sunucuServisi.calisiyorMu();
                baslatButonu.setDisable(calisiyor);
                durdurButonu.setDisable(!calisiyor);
                portAlani.setDisable(calisiyor);
        }

        private void durumGuncellemesiniBaslat() {

                if (durumGuncelleme != null) {
                        durumGuncelleme.stop();
                }

                durumGuncelleme = new Timeline(
                                new KeyFrame(Duration.seconds(1), event -> {
                                        if (sunucuServisi.calisiyorMu()) {
                                                int sayi = sunucuServisi.bagliIstemciSayisi();
                                                baglantiSayisi.setText("Bağlı istemci: " + sayi + " / 2");
                                        }
                                }));

                durumGuncelleme.setCycleCount(Timeline.INDEFINITE);
                durumGuncelleme.play();
        }
}
