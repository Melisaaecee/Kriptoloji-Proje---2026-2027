
package ktu.guvenlihaberlesme.ui.ekranlar;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;
import javafx.application.Platform;
import javafx.scene.control.TextArea;

import ktu.guvenlihaberlesme.ui.servis.SunucuYonetimServisi;

public class SunucuYonetimEkrani {

    private static final String MOR = "#8B72C8";
    private static final String ACIK_MOR = "#F1EDFA";

    private final SunucuYonetimServisi sunucuServisi;

    private Label durum;
    private Label baglantiSayisi;
    private Label mesaj;
    private TextField portAlani;
    private Button baslatButonu;
    private Button durdurButonu;
    private Timeline durumGuncelleme;
    private TextArea islemGunlugu;

    public SunucuYonetimEkrani(SunucuYonetimServisi sunucuServisi) {
        this.sunucuServisi = sunucuServisi;
    }

    public Parent olustur() {

        Label baslik = new Label("Sunucu Yönetimi");
        baslik.setFont(Font.font("Arial", 27));
        baslik.setTextFill(Color.web("#302A3D"));

        Label durumBasligi = new Label("Sunucu Durumu");
        durumBasligi.setFont(Font.font("Arial", 14));
        durumBasligi.setTextFill(Color.web("#77717F"));

        durum = new Label("● Durduruldu");
        durum.setFont(Font.font("Arial", 18));
        durum.setTextFill(Color.web("#B64C64"));

        Label portBasligi = new Label("Port");
        portBasligi.setFont(Font.font("Arial", 14));
        portBasligi.setTextFill(Color.web("#77717F"));
        Label gunlukBasligi = new Label("Sunucu İşlem Günlüğü");
gunlukBasligi.setFont(Font.font("Arial", 16));
gunlukBasligi.setTextFill(Color.web("#554B63"));

islemGunlugu = new TextArea();
islemGunlugu.setEditable(false);
islemGunlugu.setWrapText(true);
islemGunlugu.setPrefRowCount(14);
islemGunlugu.setMaxWidth(900);
islemGunlugu.setPrefHeight(300);
islemGunlugu.setStyle(
        "-fx-control-inner-background: #FFFFFF;" +
        "-fx-font-family: 'Consolas';" +
        "-fx-font-size: 12px;"
);

sunucuServisi.olayDinleyicisiAta(log -> {
    Platform.runLater(() -> {
        islemGunlugu.appendText(log + "\n");
    });
});

        portAlani = new TextField("5000");
        portAlani.setMaxWidth(180);
        portAlani.setPromptText("Port numarası");

        baslatButonu = new Button("Sunucuyu Başlat");
        baslatButonu.setPrefSize(180, 42);
        baslatButonu.setStyle(
                "-fx-background-color: " + MOR + ";" +
                "-fx-text-fill: white;" +
                "-fx-font-weight: bold;" +
                "-fx-background-radius: 9px;" +
                "-fx-cursor: hand;"
        );

        durdurButonu = new Button("Sunucuyu Durdur");
        durdurButonu.setPrefSize(180, 42);
        durdurButonu.setDisable(true);
        durdurButonu.setStyle(
                "-fx-background-color: #D8D1E5;" +
                "-fx-text-fill: #554B63;" +
                "-fx-background-radius: 9px;" +
                "-fx-cursor: hand;"
        );

        baglantiSayisi = new Label("Bağlı istemci: 0 / 2");
        baglantiSayisi.setFont(Font.font("Arial", 14));
        baglantiSayisi.setTextFill(Color.web("#554B63"));

        mesaj = new Label("Sunucu henüz başlatılmadı.");
        mesaj.setFont(Font.font("Arial", 13));
        mesaj.setTextFill(Color.web("#77717F"));
        mesaj.setWrapText(true);

        baslatButonu.setOnAction(event -> sunucuyuBaslat());
        durdurButonu.setOnAction(event -> sunucuyuDurdur());

        HBox butonlar = new HBox(12, baslatButonu, durdurButonu);
        butonlar.setAlignment(Pos.CENTER);

      VBox ekran = new VBox(
        18,
        baslik,
        durumBasligi,
        durum,
        portBasligi,
        portAlani,
        butonlar,
        baglantiSayisi,
        mesaj,
        gunlukBasligi,
        islemGunlugu
);

        ekran.setAlignment(Pos.CENTER);
        ekran.setPadding(new Insets(40));
        ekran.setStyle("-fx-background-color: " + ACIK_MOR + ";");

        return ekran;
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
            durum.setTextFill(Color.web("#39845A"));

            mesaj.setText(port + " portunda sunucu baslatildi.");

            portAlani.setDisable(true);
            baslatButonu.setDisable(true);
            durdurButonu.setDisable(false);
            durumGuncellemesiniBaslat();
        });

        gorev.setOnFailed(event -> {
            mesaj.setText(
                    "Sunucu baslatilamadi: "
                            + gorev.getException().getMessage()
            );

            butonlariSerbestBirak();
        });

        new Thread(gorev, "gui-sunucu-baslat").start();
    }

    private void sunucuyuDurdur() {

        butonlariKilitle();
        mesaj.setText("Sunucu durduruluyor...");

        Task<Void> gorev = new Task<>() {
            @Override
            protected Void call() {
                sunucuServisi.durdur();
                return null;
            }
        };

        if (durumGuncelleme != null) {
            durumGuncelleme.stop();
        }

        gorev.setOnSucceeded(event -> {
            durum.setText("● Durduruldu");
            durum.setTextFill(Color.web("#B64C64"));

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

        new Thread(gorev, "gui-sunucu-durdur").start();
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

                boolean calisiyor = sunucuServisi.calisiyorMu();

                if (calisiyor) {
                    int sayi = sunucuServisi.bagliIstemciSayisi();

                    baglantiSayisi.setText(
                            "Bağlı istemci: " + sayi + " / 2"
                    );
                }
            })
    );

    durumGuncelleme.setCycleCount(Timeline.INDEFINITE);
    durumGuncelleme.play();
}
}
