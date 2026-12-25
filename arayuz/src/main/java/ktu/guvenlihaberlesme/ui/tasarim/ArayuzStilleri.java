
package ktu.guvenlihaberlesme.ui.tasarim;

import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

public final class ArayuzStilleri {

    private ArayuzStilleri() {
    }

    // COLORS

    public static final String ARKA_PLAN = "#F3F5F8";
    public static final String BEYAZ = "#FFFFFF";

    public static final String KOYU_METIN = "#263449";
    public static final String IKINCIL_METIN = "#718096";

    public static final String MAVI = "#3978D4";
    public static final String KOYU_MAVI = "#245BA8";
    public static final String ACIK_MAVI = "#EAF2FC";

    public static final String BASARI = "#43836A";
    public static final String HATA = "#C0392B";

    public static final String SINIR = "#E3E8EF";

    // WINDOW SIZES

    public static final double VARSAYILAN_GENISLIK = 1180;
    public static final double VARSAYILAN_YUKSEKLIK = 760;

    public static final double MIN_GENISLIK = 920;
    public static final double MIN_YUKSEKLIK = 600;

    public static final double SUNUCU_GENISLIK = 1260;
    public static final double SUNUCU_YUKSEKLIK = 820;

    public static final double SUNUCU_LOG_MIN_YUKSEKLIK = 340;

    private static final double EKRAN_KULLANIM_ORANI = 0.92;
    private static final double MIN_BOYUT_ORANI = 0.80;

    // GENERAL STYLES

    public static String anaPanel() {
        return "-fx-background-color: " + ARKA_PLAN + ";";
    }

    public static String ustBolum() {
        return "-fx-background-color: " + BEYAZ + ";"
                + "-fx-border-color: " + SINIR + ";"
                + "-fx-border-width: 0 0 1 0;";
    }

    public static String baslik() {
        return "-fx-font-size: 22px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + KOYU_METIN + ";";
    }

    public static String altBaslik() {
        return "-fx-font-size: 19px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + KOYU_METIN + ";";
    }

    public static String aciklama() {
        return "-fx-font-size: 12px;"
                + "-fx-text-fill: " + IKINCIL_METIN + ";";
    }

    // BUTTON STYLES

    public static String birincilButon() {
        return "-fx-background-color: linear-gradient(to right, #438BE5, #2868BD);"
                + "-fx-text-fill: white;"
                + "-fx-font-weight: bold;"
                + "-fx-font-size: 12px;"
                + "-fx-background-radius: 9px;"
                + "-fx-padding: 12 18 12 18;"
                + "-fx-cursor: hand;"
                + "-fx-effect: dropshadow(gaussian, rgba(43, 100, 175, 0.20), 10, 0.15, 0, 3);";
    }

    public static String ikincilButon() {
        return "-fx-background-color: #E9EDF3;"
                + "-fx-text-fill: #526176;"
                + "-fx-font-weight: bold;"
                + "-fx-font-size: 12px;"
                + "-fx-background-radius: 9px;"
                + "-fx-padding: 12 18 12 18;"
                + "-fx-cursor: hand;";
    }

    // INPUT STYLES

    public static String metinAlani() {
        return "-fx-control-inner-background: white;"
                + "-fx-background-color: white;"
                + "-fx-border-color: #E0E6EE;"
                + "-fx-border-radius: 9px;"
                + "-fx-background-radius: 9px;"
                + "-fx-font-size: 13px;";
    }

    public static String metinGirisi() {
        return "-fx-background-color: white;"
                + "-fx-border-color: #DCE3EC;"
                + "-fx-border-radius: 8px;"
                + "-fx-background-radius: 8px;"
                + "-fx-padding: 11px;"
                + "-fx-font-size: 13px;";
    }

    // SERVER LOG

    public static String sunucuLogAlani() {
        return "-fx-control-inner-background: #0F172A;"
                + "-fx-background-color: #0F172A;"
                + "-fx-text-fill: #E2E8F0;"
                + "-fx-border-color: #CBD5E1;"
                + "-fx-border-radius: 10px;"
                + "-fx-background-radius: 10px;"
                + "-fx-font-family: 'Consolas', 'JetBrains Mono', monospace;"
                + "-fx-font-size: 13px;";
    }

    // LISTS AND CARDS

    public static String liste() {
        return "-fx-background-color: white;"
                + "-fx-border-color: #E0E6EE;"
                + "-fx-border-radius: 9px;"
                + "-fx-background-radius: 9px;";
    }

    public static String kart() {
        return "-fx-background-color: white;"
                + "-fx-background-radius: 12px;"
                + "-fx-border-color: " + SINIR + ";"
                + "-fx-border-radius: 12px;"
                + "-fx-effect: dropshadow(gaussian, rgba(38, 52, 73, 0.06), 12, 0.1, 0, 3);";
    }

    // SCROLL PANE

    public static String kaydirmaPaneli() {
        return "-fx-background-color: " + ARKA_PLAN + ";"
                + "-fx-background: " + ARKA_PLAN + ";"
                + "-fx-border-color: transparent;";
    }

    public static ScrollPane ekraniKaydirilabilirYap(Node icerik) {

        if (icerik instanceof ScrollPane scrollPane) {
            return scrollPane;
        }

        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setContent(icerik);

        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(true);
        scrollPane.setPannable(true);

        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        scrollPane.setStyle(kaydirmaPaneli());
        scrollPane.setFocusTraversable(false);

        return scrollPane;
    }

    // STATUS STYLES

    public static String basariliDurum() {
        return "-fx-text-fill: " + BASARI + ";"
                + "-fx-font-size: 12px;"
                + "-fx-font-weight: bold;";
    }

    public static String hataliDurum() {
        return "-fx-text-fill: " + HATA + ";"
                + "-fx-font-size: 12px;"
                + "-fx-font-weight: bold;";
    }

    // WINDOW MANAGEMENT

    public static void pencereyiHazirla(
            Stage stage,
            Parent kok,
            boolean sunucuEkraniMi) {

        Screen screen = ekraniBul(stage);
        Rectangle2D gorselAlan = screen.getVisualBounds();

        double hedefGenislik = sunucuEkraniMi
                ? SUNUCU_GENISLIK
                : VARSAYILAN_GENISLIK;

        double hedefYukseklik = sunucuEkraniMi
                ? SUNUCU_YUKSEKLIK
                : VARSAYILAN_YUKSEKLIK;

        double genislik = Math.min(
                hedefGenislik,
                gorselAlan.getWidth() * EKRAN_KULLANIM_ORANI);

        double yukseklik = Math.min(
                hedefYukseklik,
                gorselAlan.getHeight() * EKRAN_KULLANIM_ORANI);

        double minGenislik = Math.min(
                MIN_GENISLIK,
                gorselAlan.getWidth() * MIN_BOYUT_ORANI);

        double minYukseklik = Math.min(
                MIN_YUKSEKLIK,
                gorselAlan.getHeight() * MIN_BOYUT_ORANI);

        Parent yeniKok = kok instanceof ScrollPane
                ? kok
                : ekraniKaydirilabilirYap(kok);

        Scene scene = stage.getScene();

        if (scene == null) {
            scene = new Scene(yeniKok, genislik, yukseklik);
            stage.setScene(scene);
        } else {
            scene.setRoot(yeniKok);
        }

        stage.setMinWidth(Math.min(minGenislik, genislik));
        stage.setMinHeight(Math.min(minYukseklik, yukseklik));

        stage.setWidth(genislik);
        stage.setHeight(yukseklik);

        ortala(stage, gorselAlan);
    }

    private static Screen ekraniBul(Stage stage) {

        if (stage.getWidth() > 0 && stage.getHeight() > 0) {

            return Screen.getScreensForRectangle(
                    stage.getX(),
                    stage.getY(),
                    stage.getWidth(),
                    stage.getHeight())
                    .stream()
                    .findFirst()
                    .orElse(Screen.getPrimary());
        }

        return Screen.getPrimary();
    }

    public static void ortala(Stage stage) {
        Screen screen = ekraniBul(stage);
        ortala(stage, screen.getVisualBounds());
    }

    private static void ortala(
            Stage stage,
            Rectangle2D gorselAlan) {

        double genislik = stage.getWidth();
        double yukseklik = stage.getHeight();

        double x = gorselAlan.getMinX()
                + (gorselAlan.getWidth() - genislik) / 2.0;

        double y = gorselAlan.getMinY()
                + (gorselAlan.getHeight() - yukseklik) / 2.0;

        stage.setX(Math.max(
                gorselAlan.getMinX(),
                Math.min(x, gorselAlan.getMaxX() - genislik)));

        stage.setY(Math.max(
                gorselAlan.getMinY(),
                Math.min(y, gorselAlan.getMaxY() - yukseklik)));
    }
}
