
package ktu.guvenlihaberlesme.ui.navigation;

import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

public class EkranYoneticisi {

    private final Stage anaPencere;
    private final Scene anaSahne;

    public EkranYoneticisi(Stage anaPencere) {
        this.anaPencere = anaPencere;

        Rectangle2D ekran = Screen.getPrimary().getVisualBounds();

        double genislik = Math.min(800, ekran.getWidth() * 0.92);
        double yukseklik = Math.min(600, ekran.getHeight() * 0.90);

        this.anaSahne = new Scene(
                new StackPane(),
                genislik,
                yukseklik);

        this.anaPencere.setTitle("Güvenli Haberleşme");
        this.anaPencere.setScene(anaSahne);
        this.anaPencere.setResizable(true);

        this.anaPencere.setMinWidth(Math.min(600, genislik));
        this.anaPencere.setMinHeight(Math.min(350, yukseklik));

        this.anaPencere.setWidth(genislik);
        this.anaPencere.setHeight(yukseklik);

        this.anaPencere.centerOnScreen();
    }

    public void ekranGoster(Parent ekran) {
        anaSahne.setRoot(ekran);
        anaPencere.show();
    }
}
