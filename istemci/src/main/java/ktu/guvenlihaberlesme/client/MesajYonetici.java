
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.kanal.GuvenliKanal;
import ktu.guvenlihaberlesme.protocol.MessageType;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

public final class MesajYonetici {

    private final ClientConnection baglanti;
    private final GuvenliKanal guvenliKanal;

    private final String kimlik;
    private final String hedefKimlik;

    /*
     * Şifreleme ve sokete yazma aynı kilit altında tutulur.
     * Böylece kanalın sıra numarası ile TCP gönderim sırası eşleşir.
     */
    private final Object gondermeKilidi = new Object();

    /*
     * Gelen mesajların çözülme sırasını korur.
     */
    private final Object almaKilidi = new Object();

    public MesajYonetici(
            ClientConnection baglanti,
            SecretKey aesAnahtari,
            String kimlik,
            String hedefKimlik) throws GeneralSecurityException {

        this.baglanti = baglanti;
        this.kimlik = kimlik;
        this.hedefKimlik = hedefKimlik;

        this.guvenliKanal = aesAnahtari == null
                ? null
                : GuvenliKanal.istemci(aesAnahtari);
    }

    /**
     * Mesajı moduna göre şifreleyerek sunucuya gönderir.
     * Güvenli modda şifreleme ve gönderim tek kilit altında yapılır.
     */
    public void mesajGonder(MessageType tip, byte[] duzVeri)
            throws IOException, GeneralSecurityException {

        if (tip == null || duzVeri == null) {
            throw new IllegalArgumentException(
                    "Mesaj tipi ve veri boş olamaz.");
        }

        synchronized (gondermeKilidi) {

            byte[] gonderilecekVeri;

            if (guvenliKanal == null) {
                gonderilecekVeri = duzVeri.clone();
            } else {
                gonderilecekVeri = guvenliKanal.sifrele(tip, duzVeri);
            }

            baglanti.mesajGonder(tip, gonderilecekVeri);
        }
    }

    /**
     * Sunucudan gelen mesajı kendi mesaj tipiyle çözer.
     */
    public byte[] coz(MessageType tip, byte[] sifreliVeri)
            throws GeneralSecurityException {

        if (tip == null || sifreliVeri == null) {
            throw new IllegalArgumentException(
                    "Mesaj tipi ve veri boş olamaz.");
        }

        synchronized (almaKilidi) {

            if (guvenliKanal == null) {
                return sifreliVeri.clone();
            }

            return guvenliKanal.coz(tip, sifreliVeri);
        }
    }

    public String gelenMesajiCoz(
            MessageType tip,
            byte[] sifreliVeri) throws GeneralSecurityException {

        return new String(
                coz(tip, sifreliVeri),
                StandardCharsets.UTF_8);
    }

    public void metinGonder(String metin)
            throws IOException, GeneralSecurityException {

        if (metin == null || metin.isBlank()) {
            throw new IllegalArgumentException(
                    "Mesaj boş olamaz.");
        }

        mesajGonder(
                MessageType.TEXT_MSG,
                metin.getBytes(StandardCharsets.UTF_8));

        System.out.println();
        System.out.println("[" + kimlik + "] " + metin);
        System.out.println(">>> Gönderildi");
    }

    public String getKimlik() {
        return kimlik;
    }

    public String getHedefKimlik() {
        return hedefKimlik;
    }

    public boolean guvenliMi() {
        return guvenliKanal != null;
    }
}
