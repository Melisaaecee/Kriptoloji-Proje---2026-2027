package ktu.guvenlihaberlesme.ui.navigation;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class EkranYoneticisi {

    private final Stage anaPencere;
    private final Scene anaSahne;

    public EkranYoneticisi(Stage anaPencere) {
        this.anaPencere = anaPencere;
        this.anaSahne = new Scene(new StackPane(), 650, 430);

        this.anaPencere.setTitle("Güvenli Haberleşme");
        this.anaPencere.setMinWidth(550);
        this.anaPencere.setMinHeight(380);
        this.anaPencere.setScene(anaSahne);
    }

    public void ekranGoster(Parent ekran) {
        anaSahne.setRoot(ekran);
        anaPencere.show();
    }
}
