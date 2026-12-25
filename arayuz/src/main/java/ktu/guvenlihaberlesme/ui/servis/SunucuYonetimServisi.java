
package ktu.guvenlihaberlesme.ui.servis;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.function.Consumer;

import ktu.guvenlihaberlesme.server.Sunucu;

public class SunucuYonetimServisi {

    private final Sunucu sunucu;

    public SunucuYonetimServisi() {
        this.sunucu = new Sunucu();
    }

    public void baslat(int port)
            throws IOException, GeneralSecurityException {
        sunucu.baslat(port);
    }

    public void durdur() {
        sunucu.durdur();
    }

    public boolean calisiyorMu() {
        return sunucu.calisiyorMu();
    }

    public int bagliIstemciSayisi() {
        return sunucu.bagliIstemciSayisi();
    }

    public void olayDinleyicisiAta(Consumer<String> dinleyici) {
        sunucu.olayDinleyicisiAta(dinleyici);
    }
}
