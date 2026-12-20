
package ktu.guvenlihaberlesme.client;

import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.protocol.MessageType;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

public final class MesajYonetici {

    private final ClientConnection baglanti;
    private final AesCbc sifreleyici;
    private final byte[] aesAnahtari;
    private final String kimlik;
    private final String hedefKimlik;

    public MesajYonetici(
            ClientConnection baglanti,
            AesCbc sifreleyici,
            SecretKey aesAnahtari,
            String kimlik,
            String hedefKimlik) {

        this.baglanti = baglanti;
        this.sifreleyici = sifreleyici;
        this.aesAnahtari = aesAnahtari == null
                ? null
                : aesAnahtari.getEncoded().clone();

        this.kimlik = kimlik;
        this.hedefKimlik = hedefKimlik;
    }

    public void metinGonder(String metin)
            throws IOException, GeneralSecurityException {

        if (metin == null || metin.isBlank()) {
            throw new IllegalArgumentException("Mesaj boş olamaz.");
        }

        byte[] veri = metin.getBytes(StandardCharsets.UTF_8);

        baglanti.mesajGonder(
                MessageType.TEXT_MSG,
                sifrele(veri));

        System.out.println();
        System.out.println("[" + kimlik + "] " + metin);
        System.out.println(">>> Gönderildi");
    }

    public String gelenMesajiCoz(byte[] veri)
            throws GeneralSecurityException {

        return new String(coz(veri), StandardCharsets.UTF_8);
    }

    byte[] sifrele(byte[] veri)
            throws GeneralSecurityException {

        if (aesAnahtari == null) {
            return veri.clone();
        }

        return sifreleyici.encrypt(aesAnahtari, veri);
    }

    byte[] coz(byte[] veri)
            throws GeneralSecurityException {

        if (aesAnahtari == null) {
            return veri.clone();
        }

        return sifreleyici.decrypt(aesAnahtari, veri);
    }

    public String getKimlik() {
        return kimlik;
    }

    public String getHedefKimlik() {
        return hedefKimlik;
    }

    public boolean guvenliMi() {
        return aesAnahtari != null;
    }
}
