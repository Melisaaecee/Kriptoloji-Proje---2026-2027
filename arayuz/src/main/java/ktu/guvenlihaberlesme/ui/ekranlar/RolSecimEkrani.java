
package ktu.guvenlihaberlesme.ui.ekranlar;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import ktu.guvenlihaberlesme.ui.tasarim.ArayuzStilleri;

public class RolSecimEkrani {

    private final Runnable sunucuSecildi;
    private final Runnable istemciSecildi;

    public RolSecimEkrani(
            Runnable sunucuSecildi,
            Runnable istemciSecildi) {
        this.sunucuSecildi = sunucuSecildi;
        this.istemciSecildi = istemciSecildi;
    }

    public Parent olustur() {

        Label ustBilgi = new Label("KTÜ | GÜVENLİ HABERLEŞME");
        ustBilgi.setStyle(
                "-fx-font-size: 11px;"
                        + "-fx-font-weight: bold;"
                        + "-fx-text-fill: " + ArayuzStilleri.MAVI + ";"
                        + "-fx-letter-spacing: 1.5px;");

        Label baslik = new Label("Güvenli Haberleşme");
        baslik.setStyle(
                "-fx-font-size: 28px;"
                        + "-fx-font-weight: bold;"
                        + "-fx-text-fill: " + ArayuzStilleri.KOYU_METIN + ";");

        Label aciklama = new Label(
                "Devam etmek için kullanmak istediğiniz rolü seçin.");
        aciklama.setStyle(ArayuzStilleri.aciklama());

        Button sunucuButonu = butonOlustur("Sunucu Yönetimi");
        Button istemciButonu = butonOlustur("İstemci Olarak Bağlan");

        sunucuButonu.setOnAction(
                event -> sunucuSecildi.run());

        istemciButonu.setOnAction(
                event -> istemciSecildi.run());

        Label altBilgi = new Label(
                "AES-128  |  RSA / DH / ECDH / ML-KEM  |  ML-DSA-65");

        altBilgi.setStyle(
                "-fx-font-size: 10px;"
                        + "-fx-text-fill: " + ArayuzStilleri.IKINCIL_METIN + ";");

        VBox kart = new VBox(
                18,
                ustBilgi,
                baslik,
                aciklama,
                sunucuButonu,
                istemciButonu,
                altBilgi);

        kart.setAlignment(Pos.CENTER);
        kart.setPadding(new Insets(40));
        kart.setMaxWidth(460);
        kart.setStyle(ArayuzStilleri.kart());

        VBox kok = new VBox(kart);
        kok.setAlignment(Pos.CENTER);
        kok.setPadding(new Insets(35));
        kok.setStyle(ArayuzStilleri.anaPanel());

       return ArayuzStilleri.ekraniKaydirilabilirYap(kok);
    }

    private Button butonOlustur(String metin) {

        Button buton = new Button(metin);

        buton.setPrefWidth(280);
        buton.setPrefHeight(46);
        buton.setStyle(
                ArayuzStilleri.birincilButon()
                        + "-fx-font-size: 14px;");

        return buton;
    }
}
