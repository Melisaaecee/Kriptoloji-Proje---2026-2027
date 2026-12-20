
package ktu.guvenlihaberlesme.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public final class KonsolGirdiYonetici {

    public enum OlayTuru {
        KULLANICI_GIRDISI,
        GELEN_MESAJ,
        GELEN_DOSYA,
        PDF_ACK,
        HATA,
        BAGLANTI_KAPANDI,
        PEER_STATUS,
        GIRDI_SONU
    }

    public record Olay(OlayTuru tur, Object veri) {
    }

    private final BlockingQueue<Olay> olayKuyrugu =
            new LinkedBlockingQueue<>();

    private final Deque<Olay> bekleyenOlaylar =
            new ArrayDeque<>();

    private final Object kuyrukKilidi = new Object();

    private volatile boolean calisiyor = true;
    private volatile boolean girdiBekleniyor;

    private Thread girdiThread;

    public void baslat(Scanner scanner) {

        girdiThread = new Thread(() -> {

            try {
                while (calisiyor && scanner.hasNextLine()) {

                    String giris = scanner.nextLine();

                    synchronized (kuyrukKilidi) {
                        if (!calisiyor) {
                            break;
                        }

                        olayKuyrugu.offer(
                                new Olay(
                                        OlayTuru.KULLANICI_GIRDISI,
                                        giris));
                    }
                }

            } finally {

                if (calisiyor) {
                    olayKuyrugu.offer(
                            new Olay(OlayTuru.GIRDI_SONU, null));
                }
            }

        }, "istemci-konsol-girdi");

        girdiThread.setDaemon(true);
        girdiThread.start();
    }

    public void olayEkle(OlayTuru tur, Object veri) {

        synchronized (kuyrukKilidi) {
            if (calisiyor) {
                olayKuyrugu.offer(new Olay(tur, veri));
            }
        }
    }

    public Olay sonrakiOlayiAl() throws InterruptedException {
        return olayKuyrugu.take();
    }

    public void girdiBekleniyor(boolean bekleniyor) {
        this.girdiBekleniyor = bekleniyor;
    }

    public boolean girdiBekleniyor() {
        return girdiBekleniyor;
    }

    public void bekleyenOlaylariEkle(Olay olay) {

        synchronized (kuyrukKilidi) {
            bekleyenOlaylar.addLast(olay);
        }
    }

    public Olay bekleyenOlayiAl() {

        synchronized (kuyrukKilidi) {
            return bekleyenOlaylar.pollFirst();
        }
    }

    public void temizle() {

        synchronized (kuyrukKilidi) {

            bekleyenOlaylar.clear();

            olayKuyrugu.removeIf(
                    olay -> olay.tur()
                            == OlayTuru.KULLANICI_GIRDISI);
        }
    }

    public void kapat() {

        synchronized (kuyrukKilidi) {

            if (!calisiyor) {
                return;
            }

            calisiyor = false;
            girdiBekleniyor = false;

            bekleyenOlaylar.clear();
            olayKuyrugu.clear();

            olayKuyrugu.offer(
                    new Olay(OlayTuru.GIRDI_SONU, null));
        }

        if (girdiThread != null) {
            girdiThread.interrupt();
        }
    }
}
