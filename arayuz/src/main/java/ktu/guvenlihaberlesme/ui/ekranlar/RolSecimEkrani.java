package ktu.guvenlihaberlesme.ui.ekranlar;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

public class RolSecimEkrani {

    private static final String MOR = "#8B72C8";
    private static final String ACIK_MOR = "#F1EDFA";

    private final Runnable sunucuSecildi;
    private final Runnable istemciSecildi;

    public RolSecimEkrani(
            Runnable sunucuSecildi,
            Runnable istemciSecildi
    ) {
        this.sunucuSecildi = sunucuSecildi;
        this.istemciSecildi = istemciSecildi;
    }

    public Parent olustur() {

        Label baslik = new Label("Güvenli Haberleşme");
        baslik.setFont(Font.font("Arial", 28));
        baslik.setTextFill(Color.web("#302A3D"));

        Label aciklama = new Label(
                "Devam etmek için kullanım türünü seçin."
        );
        aciklama.setFont(Font.font("Arial", 14));
        aciklama.setTextFill(Color.web("#77717F"));

        Button sunucuButonu = butonOlustur("Sunucu");
        Button istemciButonu = butonOlustur("İstemci");

        sunucuButonu.setOnAction(event -> sunucuSecildi.run());
        istemciButonu.setOnAction(event -> istemciSecildi.run());

        VBox kok = new VBox(18);
        kok.setAlignment(Pos.CENTER);
        kok.setPadding(new Insets(40));
        kok.setStyle("-fx-background-color: " + ACIK_MOR + ";");

        kok.getChildren().addAll(
                baslik,
                aciklama,
                sunucuButonu,
                istemciButonu
        );

        return kok;
    }

    private Button butonOlustur(String metin) {

        Button buton = new Button(metin);

        buton.setPrefWidth(220);
        buton.setPrefHeight(45);

        buton.setStyle(
                "-fx-background-color: " + MOR + ";" +
                "-fx-text-fill: white;" +
                "-fx-font-size: 15px;" +
                "-fx-font-weight: bold;" +
                "-fx-background-radius: 10px;" +
                "-fx-cursor: hand;"
        );

        return buton;
    }
}
