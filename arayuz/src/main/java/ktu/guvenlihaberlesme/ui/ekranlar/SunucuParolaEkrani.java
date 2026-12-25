
package ktu.guvenlihaberlesme.ui.ekranlar;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import ktu.guvenlihaberlesme.ui.servis.ParolaServisi;
import ktu.guvenlihaberlesme.ui.tasarim.ArayuzStilleri;

import java.security.GeneralSecurityException;
import java.util.Arrays;

public class SunucuParolaEkrani {

    private final ParolaServisi parolaServisi;
    private final Runnable basariliGiris;
    private final Runnable geriDon;

    private PasswordField parolaAlani;
    private PasswordField parolaTekrarAlani;
    private Label mesajAlani;

    private boolean ilkKurulum;

    public SunucuParolaEkrani(
            ParolaServisi parolaServisi,
            Runnable basariliGiris,
            Runnable geriDon) {
        this.parolaServisi = parolaServisi;
        this.basariliGiris = basariliGiris;
        this.geriDon = geriDon;
    }

    public Parent olustur() {

        ilkKurulum = !parolaServisi.parolaDahaOnceBelirlenmisMi();

        Label ustBilgi = new Label("SUNUCU GÜVENLİĞİ");
        ustBilgi.setStyle(
                "-fx-font-size: 11px;"
                        + "-fx-font-weight: bold;"
                        + "-fx-text-fill: " + ArayuzStilleri.MAVI + ";");

        Label baslik = new Label(
                ilkKurulum
                        ? "Sunucu Parolası Oluştur"
                        : "Sunucu Yönetici Girişi");
        baslik.setStyle(ArayuzStilleri.altBaslik());

        Label aciklama = new Label(
                ilkKurulum
                        ? "Sunucu yönetimini korumak için yeni bir parola belirleyin."
                        : "Sunucu yönetim paneline devam etmek için parolanızı girin.");
        aciklama.setWrapText(true);
        aciklama.setStyle(ArayuzStilleri.aciklama());

        parolaAlani = new PasswordField();
        parolaAlani.setPromptText("Parola");
        parolaAlani.setMaxWidth(300);
        parolaAlani.setStyle(ArayuzStilleri.metinGirisi());

        parolaTekrarAlani = new PasswordField();
        parolaTekrarAlani.setPromptText("Parolayı tekrar girin");
        parolaTekrarAlani.setMaxWidth(300);
        parolaTekrarAlani.setStyle(ArayuzStilleri.metinGirisi());
        parolaTekrarAlani.setVisible(ilkKurulum);
        parolaTekrarAlani.setManaged(ilkKurulum);

        mesajAlani = new Label();
        mesajAlani.setWrapText(true);
        mesajAlani.setStyle(ArayuzStilleri.hataliDurum());

        Button geriButonu = new Button("Geri");
        geriButonu.setPrefWidth(140);
        geriButonu.setPrefHeight(44);
        geriButonu.setStyle(ArayuzStilleri.ikincilButon());
        geriButonu.setOnAction(event -> geriDon.run());

        Button devamButonu = new Button(
                ilkKurulum ? "Parolayı Oluştur" : "Giriş Yap");
        devamButonu.setPrefWidth(160);
        devamButonu.setPrefHeight(44);
        devamButonu.setStyle(
                ArayuzStilleri.birincilButon()
                        + "-fx-font-size: 14px;");
        devamButonu.setOnAction(event -> devamEt());

        HBox butonlar = new HBox(12, geriButonu, devamButonu);
        butonlar.setAlignment(Pos.CENTER);

        parolaAlani.setOnAction(event -> {
            if (ilkKurulum) {
                parolaTekrarAlani.requestFocus();
            } else {
                devamEt();
            }
        });

        parolaTekrarAlani.setOnAction(event -> devamEt());

        VBox kart = new VBox(
                16,
                ustBilgi,
                baslik,
                aciklama,
                parolaAlani,
                parolaTekrarAlani,
                mesajAlani,
                butonlar);

        kart.setAlignment(Pos.CENTER);
        kart.setPadding(new Insets(38));
        kart.setMaxWidth(420);
        kart.setStyle(ArayuzStilleri.kart());

        VBox kok = new VBox(kart);
        kok.setAlignment(Pos.CENTER);
        kok.setPadding(new Insets(30));
        kok.setStyle(ArayuzStilleri.anaPanel());

        return ArayuzStilleri.ekraniKaydirilabilirYap(kok);
    }

    private void devamEt() {
        if (ilkKurulum) {
            parolaOlustur();
        } else {
            girisYap();
        }
    }

    private void parolaOlustur() {

        char[] parola = parolaAlani.getText().toCharArray();
        char[] tekrar = parolaTekrarAlani.getText().toCharArray();

        try {
            if (parola.length < 8) {
                mesajAlani.setText("Parola en az 8 karakter olmalıdır.");
                parolaAlani.requestFocus();
                return;
            }

            if (!Arrays.equals(parola, tekrar)) {
                mesajAlani.setText("Girilen parolalar eşleşmiyor.");
                parolaTekrarAlani.requestFocus();
                return;
            }

            parolaServisi.parolaBelirle(parola);
            basariliGiris.run();

        } catch (GeneralSecurityException | java.io.IOException e) {
            mesajAlani.setText("Parola oluşturulurken bir hata oluştu.");
            e.printStackTrace();

        } finally {
            Arrays.fill(parola, '\0');
            Arrays.fill(tekrar, '\0');
            parolaAlani.clear();
            parolaTekrarAlani.clear();
        }
    }

    private void girisYap() {

        char[] parola = parolaAlani.getText().toCharArray();

        try {
            if (parolaServisi.parolaDogruMu(parola)) {
                basariliGiris.run();
            } else {
                mesajAlani.setText("Parola hatalı.");
                parolaAlani.requestFocus();
            }

        } catch (GeneralSecurityException e) {
            mesajAlani.setText("Parola doğrulanırken bir hata oluştu.");
            e.printStackTrace();

        } finally {
            Arrays.fill(parola, '\0');
            parolaAlani.clear();
        }
    }
}
