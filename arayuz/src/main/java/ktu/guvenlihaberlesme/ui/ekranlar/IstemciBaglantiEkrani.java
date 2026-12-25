
package ktu.guvenlihaberlesme.ui.ekranlar;

import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import ktu.guvenlihaberlesme.client.ClientConfig;
import ktu.guvenlihaberlesme.ui.tasarim.ArayuzStilleri;

public class IstemciBaglantiEkrani {

    private final Consumer<ClientConfig> baglantiBaslat;
    private final Runnable geriDon;

    private TextField sunucuAdresi;
    private TextField portAlani;
    private ComboBox<String> modSecimi;
    private ComboBox<String> kexSecimi;
    private Label mesaj;

    public IstemciBaglantiEkrani(
            Consumer<ClientConfig> baglantiBaslat,
            Runnable geriDon) {

        this.baglantiBaslat = baglantiBaslat;
        this.geriDon = geriDon;
    }

    public Parent olustur() {

        Label ustBilgi = new Label("İSTEMCİ BAĞLANTISI");
        ustBilgi.setStyle(
                "-fx-font-size: 11px;"
                        + "-fx-font-weight: bold;"
                        + "-fx-text-fill: " + ArayuzStilleri.MAVI + ";");

        Label baslik = new Label("Sunucuya Bağlan");
        baslik.setStyle(ArayuzStilleri.baslik());

        Label aciklama = new Label(
                "Bağlanmak istediğiniz sunucunun bilgilerini girin.");
        aciklama.setStyle(ArayuzStilleri.aciklama());

        Label adresBasligi = alanBasligi("Sunucu IP Adresi");

        sunucuAdresi = new TextField("127.0.0.1");
        sunucuAdresi.setPromptText("Örn. 192.168.1.10");
        sunucuAdresi.setMaxWidth(Double.MAX_VALUE);
        sunucuAdresi.setStyle(ArayuzStilleri.metinGirisi());

        Label portBasligi = alanBasligi("Port");

        portAlani = new TextField("5000");
        portAlani.setPromptText("Sunucu portu");
        portAlani.setMaxWidth(Double.MAX_VALUE);
        portAlani.setStyle(ArayuzStilleri.metinGirisi());

        Label modBasligi = alanBasligi("Bağlantı Modu");

        modSecimi = new ComboBox<>();
        modSecimi.getItems().addAll("GUVENSIZ", "GUVENLI");
        modSecimi.setValue("GUVENLI");
        modSecimi.setMaxWidth(Double.MAX_VALUE);
        modSecimi.setPrefHeight(40);

        Label kexBasligi = alanBasligi("Anahtar Değişim Yöntemi");

        kexSecimi = new ComboBox<>();
        kexSecimi.getItems().addAll(
                "RSA_2048",
                "DH_2048",
                "ECDH_P256",
                "ML_KEM_768");
        kexSecimi.setValue("RSA_2048");
        kexSecimi.setMaxWidth(Double.MAX_VALUE);
        kexSecimi.setPrefHeight(40);

        stilComboBox(modSecimi);
        stilComboBox(kexSecimi);

        mesaj = new Label("Bağlantı için bilgiler hazır.");
        mesaj.setWrapText(true);
        mesaj.setMaxWidth(Double.MAX_VALUE);
        mesaj.setStyle(ArayuzStilleri.aciklama());

        Button geriButonu = new Button("Geri");
        geriButonu.setPrefWidth(115);
        geriButonu.setPrefHeight(44);
        geriButonu.setStyle(ArayuzStilleri.ikincilButon());

        Button baglanButonu = new Button("Sunucuya Bağlan");
        baglanButonu.setPrefWidth(190);
        baglanButonu.setPrefHeight(44);
        baglanButonu.setStyle(
                ArayuzStilleri.birincilButon()
                        + "-fx-font-size: 13px;");

        HBox butonlar = new HBox(
                12,
                geriButonu,
                baglanButonu);
        butonlar.setAlignment(Pos.CENTER_RIGHT);

        modSecimi.setOnAction(
                event -> kexAlaniniGuncelle(kexBasligi));

        baglanButonu.setOnAction(
                event -> baglantiBilgileriniGonder());

        geriButonu.setOnAction(
                event -> geriDon.run());

        // Enter tusuyla baglanti baslat.
        portAlani.setOnAction(
                event -> baglantiBilgileriniGonder());

        kexAlaniniGuncelle(kexBasligi);

        VBox kart = new VBox(
                10,
                ustBilgi,
                baslik,
                aciklama,
                adresBasligi,
                sunucuAdresi,
                portBasligi,
                portAlani,
                modBasligi,
                modSecimi,
                kexBasligi,
                kexSecimi,
                mesaj,
                butonlar);

        kart.setAlignment(Pos.CENTER_LEFT);
        kart.setPadding(new Insets(30));
        kart.setMaxWidth(460);
        kart.setStyle(ArayuzStilleri.kart());

        VBox ekran = new VBox(kart);
        ekran.setAlignment(Pos.CENTER);
        ekran.setPadding(new Insets(30));
        ekran.setStyle(ArayuzStilleri.anaPanel());

        return ArayuzStilleri.ekraniKaydirilabilirYap(ekran);
    }

    private Label alanBasligi(String metin) {

        Label baslik = new Label(metin);
        baslik.setStyle(
                "-fx-font-size: 12px;"
                        + "-fx-font-weight: bold;"
                        + "-fx-text-fill: " + ArayuzStilleri.KOYU_METIN + ";");

        return baslik;
    }

    private void stilComboBox(ComboBox<String> comboBox) {

        comboBox.setStyle(
                "-fx-background-color: white;"
                        + "-fx-border-color: #DCE3EC;"
                        + "-fx-border-radius: 8px;"
                        + "-fx-background-radius: 8px;"
                        + "-fx-font-size: 13px;");
    }

    private void kexAlaniniGuncelle(Label kexBasligi) {

        boolean guvenliMi = "GUVENLI".equals(modSecimi.getValue());

        kexBasligi.setVisible(guvenliMi);
        kexBasligi.setManaged(guvenliMi);

        kexSecimi.setVisible(guvenliMi);
        kexSecimi.setManaged(guvenliMi);
    }

    private void baglantiBilgileriniGonder() {

        String host = sunucuAdresi.getText().trim();
        String portMetni = portAlani.getText().trim();

        if (host.isBlank()) {
            mesaj.setText("Sunucu IP adresini girin.");
            mesaj.setStyle(ArayuzStilleri.hataliDurum());
            return;
        }

        int port;

        try {

            port = Integer.parseInt(portMetni);

            if (port < 1 || port > 65535) {
                mesaj.setText(
                        "Port numarası 1-65535 arasında olmalıdır.");
                mesaj.setStyle(ArayuzStilleri.hataliDurum());
                return;
            }

        } catch (NumberFormatException e) {

            mesaj.setText("Geçerli bir port numarası girin.");
            mesaj.setStyle(ArayuzStilleri.hataliDurum());
            return;
        }

        try {

            ClientConfig.Mod mod = ClientConfig.Mod.valueOf(
                    modSecimi.getValue());

            ClientConfig config;

            if (mod == ClientConfig.Mod.GUVENLI) {

                config = new ClientConfig(
                        host,
                        port,
                        mod,
                        ClientConfig.kexParse(kexSecimi.getValue()));

            } else {

                config = new ClientConfig(
                        host,
                        port,
                        mod,
                        null);
            }

            mesaj.setText("Bağlantı başlatılıyor...");
            mesaj.setStyle(ArayuzStilleri.basariliDurum());

            baglantiBaslat.accept(config);

        } catch (IllegalArgumentException e) {

            mesaj.setText(
                    "Bağlantı ayarları geçersiz: " + e.getMessage());
            mesaj.setStyle(ArayuzStilleri.hataliDurum());
        }
    }
}
