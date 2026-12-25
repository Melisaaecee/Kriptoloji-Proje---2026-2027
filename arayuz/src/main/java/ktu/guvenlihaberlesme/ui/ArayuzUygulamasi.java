
package ktu.guvenlihaberlesme.ui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import ktu.guvenlihaberlesme.client.AktarimProtokolu;
import ktu.guvenlihaberlesme.client.ClientConfig;
import ktu.guvenlihaberlesme.ui.ekranlar.IstemciAnaEkrani;
import ktu.guvenlihaberlesme.ui.ekranlar.IstemciBaglantiEkrani;
import ktu.guvenlihaberlesme.ui.ekranlar.RolSecimEkrani;
import ktu.guvenlihaberlesme.ui.ekranlar.SunucuParolaEkrani;
import ktu.guvenlihaberlesme.ui.ekranlar.SunucuYonetimEkrani;
import ktu.guvenlihaberlesme.ui.navigation.EkranYoneticisi;
import ktu.guvenlihaberlesme.ui.servis.ArayuzIstemciServisi;
import ktu.guvenlihaberlesme.ui.servis.ParolaServisi;
import ktu.guvenlihaberlesme.ui.servis.SunucuYonetimServisi;

import java.nio.file.Path;

public class ArayuzUygulamasi extends Application {

    private EkranYoneticisi ekranYoneticisi;
    private ParolaServisi parolaServisi;
    private SunucuYonetimServisi sunucuYonetimServisi;
    private ArayuzIstemciServisi istemciServisi;
    private IstemciAnaEkrani istemciAnaEkrani;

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
                this::istemciRolunuSec);
        ekranYoneticisi.ekranGoster(rolSecimEkrani.olustur());
    }

    private void sunucuRolunuSec() {
        SunucuParolaEkrani parolaEkrani = new SunucuParolaEkrani(
                parolaServisi,
                this::sunucuYonetimEkraninaGec,
                this::rolSecimEkraniniGoster);
        ekranYoneticisi.ekranGoster(parolaEkrani.olustur());
    }

    private void sunucuYonetimEkraninaGec() {
        sunucuYonetimEkraniniGoster();
    }

    private void sunucuYonetimEkraniniGoster() {
        SunucuYonetimEkrani yonetimEkrani = new SunucuYonetimEkrani(
                sunucuYonetimServisi,
                this::uygulamadanCik);
        ekranYoneticisi.ekranGoster(yonetimEkrani.olustur());
    }

    private void istemciRolunuSec() {
        IstemciBaglantiEkrani baglantiEkrani = new IstemciBaglantiEkrani(
                this::istemciBaglantisiniBaslat,
                this::rolSecimEkraniniGoster);
        ekranYoneticisi.ekranGoster(baglantiEkrani.olustur());
    }

    private void istemciBaglantisiniBaslat(ClientConfig config) {
        if (istemciServisi != null) {
            istemciServisi.close();
        }

        istemciAnaEkrani = null;

        istemciServisi = new ArayuzIstemciServisi(
                new ArayuzIstemciServisi.Dinleyici() {

                    @Override
                    public void baglantiKuruldu(
                            String kimlik,
                            String hedefKimlik,
                            ClientConfig.Mod mod) {
                        Platform.runLater(() -> {
                            istemciAnaEkrani = new IstemciAnaEkrani(
                                    istemciServisi,
                                    kimlik,
                                    hedefKimlik,
                                    mod,
                                    ArayuzUygulamasi.this::uygulamadanCik);

                            ekranYoneticisi.ekranGoster(
                                    istemciAnaEkrani.olustur());

                            istemciAnaEkrani.karsiTarafDurumuDegisti(
                                    istemciServisi.getKarsiTarafDurumu());
                        });
                    }

                    @Override
                    public void mesajGeldi(String metin) {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.mesajGeldi(metin);
                        }
                    }

                    @Override
                    public void mesajGonderildi(String metin) {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.mesajGonderildi(metin);
                        }
                    }

                    @Override
                    public void dosyaGeldi(Path dosyaYolu) {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.dosyaGeldi(dosyaYolu);
                        }
                    }

                    @Override
                    public void pdfAktarimSonucu(AktarimProtokolu.Ack ack) {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.pdfAktarimSonucu(ack);
                        }
                    }

                    @Override
                    public void karsiTarafDurumuDegisti(String durum) {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.karsiTarafDurumuDegisti(durum);
                        }
                    }

                    @Override
                    public void bildirim(String metin) {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.bildirim(metin);
                        }
                    }

                    @Override
                    public void hata(String metin) {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.hata(metin);
                        } else {
                            Platform.runLater(() -> bilgiGoster(metin));
                        }
                    }

                    @Override
                    public void baglantiKesildi() {
                        IstemciAnaEkrani ekran = istemciAnaEkrani;
                        if (ekran != null) {
                            ekran.baglantiKesildi();
                        }
                    }
                });

        istemciServisi.baglan(config);
    }

    private void uygulamadanCik() {
        Platform.exit();
    }

    private void bilgiGoster(String metin) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Baglanti Hatasi");
        alert.setHeaderText(null);
        alert.setContentText(metin);
        alert.show();
    }

    @Override
    public void stop() {
        if (istemciServisi != null) {
            istemciServisi.close();
            istemciServisi = null;
        }

        if (sunucuYonetimServisi != null) {
            sunucuYonetimServisi.durdur();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
