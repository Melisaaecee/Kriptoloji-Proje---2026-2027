
package ktu.guvenlihaberlesme.ui;

import javafx.application.Application;
import javafx.stage.Stage;

import ktu.guvenlihaberlesme.ui.ekranlar.RolSecimEkrani;
import ktu.guvenlihaberlesme.ui.ekranlar.SunucuParolaEkrani;
import ktu.guvenlihaberlesme.ui.ekranlar.SunucuYonetimEkrani;
import ktu.guvenlihaberlesme.ui.navigation.EkranYoneticisi;
import ktu.guvenlihaberlesme.ui.servis.ParolaServisi;
import ktu.guvenlihaberlesme.ui.servis.SunucuYonetimServisi;

public class ArayuzUygulamasi extends Application {

    private EkranYoneticisi ekranYoneticisi;
    private ParolaServisi parolaServisi;
    private SunucuYonetimServisi sunucuYonetimServisi;

    @Override
    public void start(Stage stage) {
        ekranYoneticisi = new EkranYoneticisi(stage);
        parolaServisi = new ParolaServisi();
        sunucuYonetimServisi = new SunucuYonetimServisi();

        rolSecimEkraniniGoster();
    }

    private void rolSecimEkraniniGoster() {
        RolSecimEkrani rolSecimEkrani = new RolSecimEkrani(
                this::sunucuRolunuSec,
                this::istemciRolunuSec
        );

        ekranYoneticisi.ekranGoster(rolSecimEkrani.olustur());
    }

    private void sunucuRolunuSec() {
        SunucuParolaEkrani parolaEkrani =
                new SunucuParolaEkrani(
                        parolaServisi,
                        this::sunucuYonetimEkraninaGec
                );

        ekranYoneticisi.ekranGoster(parolaEkrani.olustur());
    }

    private void sunucuYonetimEkraninaGec() {
        sunucuYonetimEkraniniGoster();
    }

    private void sunucuYonetimEkraniniGoster() {
        SunucuYonetimEkrani yonetimEkrani =
                new SunucuYonetimEkrani(sunucuYonetimServisi);

        ekranYoneticisi.ekranGoster(yonetimEkrani.olustur());
    }

    private void istemciRolunuSec() {
        System.out.println("İstemci rolü seçildi.");
    }

    @Override
    public void stop() {
        if (sunucuYonetimServisi != null) {
            sunucuYonetimServisi.durdur();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
