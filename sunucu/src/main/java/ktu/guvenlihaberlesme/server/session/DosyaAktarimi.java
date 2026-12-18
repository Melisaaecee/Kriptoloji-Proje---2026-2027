package ktu.guvenlihaberlesme.server.session;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.function.Supplier;
import ktu.guvenlihaberlesme.protocol.MessageType;
import ktu.guvenlihaberlesme.server.file.DosyaAlici;
import ktu.guvenlihaberlesme.server.file.DosyaHatasi;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;

/**
 * Bir istemciden gelen dosya aktarımının kuralları:
 * karşı istemci hazır değilse aktarım hiç başlamaz (reddedilir), alıcı
 * FILE_META'da
 * sabitlenir, reddedilen aktarımın parçaları sessizce atılır.
 */
final class DosyaAktarimi {

    private final DosyaAlici dosyaAlici;
    private final Yonlendirici yonlendirici;
    private final Alici sahip;
    private final Supplier<String> etiket;

    private Alici hedef; // FILE_META'nın gittiği alıcı, aktarım boyunca sabit
    private boolean reddedildi; // aktarım reddedildi: parçalar ve bitiş sessizce atılır

    DosyaAktarimi(DosyaAlici dosyaAlici, Yonlendirici yonlendirici, Alici sahip, Supplier<String> etiket) {
        this.dosyaAlici = dosyaAlici;
        this.yonlendirici = yonlendirici;
        this.sahip = sahip;
        this.etiket = etiket;
    }

    /** Yeni aktarım. false: karşı istemci hazır değil, aktarım reddedildi. */
    boolean basla(Kanal kanal, byte[] sifreliAd)
            throws IOException, GeneralSecurityException, DosyaHatasi {

        hedef = null;

        if (!karsiHazirMi()) {
            reddedildi = true;
            return false;
        }

        reddedildi = false;

        String ad = dosyaAlici.basla(kanal.coz(sifreliAd));
        System.out.println("[DOSYA] " + etiket.get() + ": Dosya aktarımı başladı (" + ad + ").");

        // Alıcı burada sabitlenir: aktarım sırasında karşıya başka biri bağlansa bile
        // parçalar ona gitmez.
        Alici karsi = yonlendirici.karsisi(sahip);

        if (yonlendirici.ilet(karsi, MessageType.FILE_META, ad.getBytes(StandardCharsets.UTF_8))) {
            hedef = karsi;
            return true;
        }

        // Karşı istemci tam bu sırada ayrıldı: aktarımı baştan iptal et, yarım dosyayı
        // sil.
        dosyaAlici.close();
        reddedildi = true;
        return false;
    }

    /**
     * Bir parça. false: karşı istemci aktarım sırasında ayrıldı (bir kez
     * bildirilir).
     */
    boolean parca(Kanal kanal, byte[] sifreliVeri)
            throws IOException, GeneralSecurityException, DosyaHatasi {

        if (reddedildi) {
            return true; // Reddedilen aktarımın parçaları sessizce atılır.
        }

        byte[] parca = kanal.coz(sifreliVeri);

        dosyaAlici.yaz(parca);
        return ilet(MessageType.FILE_CHUNK, parca);
    }

    /**
     * Aktarımın sonu. false: karşı istemci aktarım sırasında ayrıldı (bir kez
     * bildirilir).
     */
    boolean bitir(Kanal kanal, byte[] sifreliVeri)
            throws IOException, GeneralSecurityException, DosyaHatasi {

        if (reddedildi) {
            reddedildi = false;
            return true;
        }

        // FILE_END mesajının çözülen içeriğini sakla.
        byte[] bitisVerisi = kanal.coz(sifreliVeri);

        DosyaAlici.Kayit kayit = dosyaAlici.bitir();

        System.out.println("[DOSYA] " + etiket.get() + ": Dosya sunucuya kaydedildi.");
        System.out.println("       Dosya yolu : " + kayit.yol());
        System.out.println("       Dosya boyutu: " + kayit.boyut() + " bayt");

        // FILE_END içeriğini boş veri yerine alıcıya ilet.
        boolean sorunsuz = ilet(MessageType.FILE_END, bitisVerisi);

        hedef = null;
        return sorunsuz;
    }

    /** Bağlantı kapanırken yarım kalan dosyayı kapatır ve siler. */
    void kapat() {
        dosyaAlici.close();
    }

    private boolean karsiHazirMi() {
        Alici karsi = yonlendirici.karsisi(sahip);
        return karsi != null && karsi.hazirMi();
    }

    /**
     * Sabitlenen alıcıya iletir. Alıcı gitmişse false döner ve alıcı bırakılır
     * (bildirim tek sefer olur).
     */
    private boolean ilet(MessageType tip, byte[] veri) {
        Alici alici = hedef;

        if (alici == null) {
            return true;
        }
        if (yonlendirici.ilet(alici, tip, veri)) {
            return true;
        }

        hedef = null;
        return false;
    }
}