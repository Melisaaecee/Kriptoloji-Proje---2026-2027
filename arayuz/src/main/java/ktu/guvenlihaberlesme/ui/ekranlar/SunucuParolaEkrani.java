
package ktu.guvenlihaberlesme.ui.ekranlar;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.text.Font;
import javafx.scene.paint.Color;
import javafx.scene.layout.VBox;

import ktu.guvenlihaberlesme.ui.servis.ParolaServisi;

import java.security.GeneralSecurityException;
import java.util.Arrays;

public class SunucuParolaEkrani {

    private static final String MOR = "#8B72C8";
    private static final String ACIK_MOR = "#F1EDFA";

    private final ParolaServisi parolaServisi;
    private final Runnable basariliGiris;

    private PasswordField parolaAlani;
    private PasswordField parolaTekrarAlani;
    private Label mesajAlani;

    public SunucuParolaEkrani(
            ParolaServisi parolaServisi,
            Runnable basariliGiris
    ) {
        this.parolaServisi = parolaServisi;
        this.basariliGiris = basariliGiris;
    }

    public Parent olustur() {

        boolean ilkKurulum =
                !parolaServisi.parolaDahaOnceBelirlenmisMi();

        Label baslik = new Label(
                ilkKurulum ? "Sunucu Parolası Oluştur"
                           : "Sunucu Yönetici Girişi"
        );

        baslik.setFont(Font.font("Arial", 25));
        baslik.setTextFill(Color.web("#302A3D"));

        Label aciklama = new Label(
                ilkKurulum
                        ? "Sunucu yönetimi için yeni bir parola belirleyin."
                        : "Devam etmek için sunucu parolanızı girin."
        );

        aciklama.setFont(Font.font("Arial", 13));
        aciklama.setTextFill(Color.web("#77717F"));

        parolaAlani = new PasswordField();
        parolaAlani.setPromptText("Parola");
        parolaAlani.setMaxWidth(260);

        parolaTekrarAlani = new PasswordField();
        parolaTekrarAlani.setPromptText("Parolayı tekrar girin");
        parolaTekrarAlani.setMaxWidth(260);

        parolaTekrarAlani.setVisible(ilkKurulum);
        parolaTekrarAlani.setManaged(ilkKurulum);

        mesajAlani = new Label();
        mesajAlani.setTextFill(Color.web("#C0392B"));
        mesajAlani.setWrapText(true);

        Button devamButonu = new Button(
                ilkKurulum ? "Parolayı Oluştur" : "Giriş Yap"
        );

        devamButonu.setPrefWidth(260);
        devamButonu.setPrefHeight(42);

        devamButonu.setStyle(
                "-fx-background-color: " + MOR + ";" +
                "-fx-text-fill: white;" +
                "-fx-font-size: 14px;" +
                "-fx-font-weight: bold;" +
                "-fx-background-radius: 10px;" +
                "-fx-cursor: hand;"
        );

        devamButonu.setOnAction(event -> {
            if (ilkKurulum) {
                parolaOlustur();
            } else {
                girisYap();
            }
        });

        VBox kok = new VBox(
                16,
                baslik,
                aciklama,
                parolaAlani,
                parolaTekrarAlani,
                mesajAlani,
                devamButonu
        );

        kok.setAlignment(Pos.CENTER);
        kok.setPadding(new Insets(40));
        kok.setStyle("-fx-background-color: " + ACIK_MOR + ";");

        return kok;
    }

    private void parolaOlustur() {

        char[] parola = parolaAlani.getText().toCharArray();
        char[] tekrar = parolaTekrarAlani.getText().toCharArray();

        try {
            if (parola.length < 8) {
                mesajAlani.setText(
                        "Parola en az 8 karakter olmalıdır."
                );
                return;
            }

            if (!Arrays.equals(parola, tekrar)) {
                mesajAlani.setText("Girilen parolalar eşleşmiyor.");
                return;
            }

            parolaServisi.parolaBelirle(parola);

            basariliGiris.run();

        } catch (GeneralSecurityException | java.io.IOException e) {
            mesajAlani.setText(
                    "Parola oluşturulurken bir hata oluştu."
            );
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
            }

        } catch (GeneralSecurityException e) {
            mesajAlani.setText(
                    "Parola doğrulanırken bir hata oluştu."
            );
            e.printStackTrace();

        } finally {
            Arrays.fill(parola, '\0');
            parolaAlani.clear();
        }
    }
}
