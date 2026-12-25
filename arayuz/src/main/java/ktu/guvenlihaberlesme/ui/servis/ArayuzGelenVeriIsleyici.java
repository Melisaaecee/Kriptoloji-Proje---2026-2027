package ktu.guvenlihaberlesme.ui.servis;

import ktu.guvenlihaberlesme.client.AktarimProtokolu;
import ktu.guvenlihaberlesme.client.DosyaYonetici;
import ktu.guvenlihaberlesme.client.MesajYonetici;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;

/**
 * JavaFX istemcisine gelen mesajları işler.
 */
public final class ArayuzGelenVeriIsleyici {

    private final MesajYonetici mesajYonetici;
    private final DosyaYonetici dosyaYonetici;
    private final ArayuzIstemciDinleyicisi dinleyici;

    public ArayuzGelenVeriIsleyici(
            MesajYonetici mesajYonetici,
            DosyaYonetici dosyaYonetici,
            ArayuzIstemciDinleyicisi dinleyici) {

        this.mesajYonetici = mesajYonetici;
        this.dosyaYonetici = dosyaYonetici;
        this.dinleyici = dinleyici;
    }

    public void isle(Cerceve.Mesaj mesaj)
            throws IOException, GeneralSecurityException {

        if (mesaj == null || mesaj.tip() == null) {
            throw new IOException("Gelen mesaj geçersiz.");
        }

        MessageType tip = mesaj.tip();
        byte[] veri = mesaj.veri();

        switch (tip) {

            case TEXT_MSG -> {
                byte[] cozulmusVeri = mesajYonetici.coz(tip, veri);

                dinleyici.mesajGeldi(
                        new String(
                                cozulmusVeri,
                                StandardCharsets.UTF_8));
            }

            case FILE_META ->
                dosyaYonetici.dosyaAlmayaBasla(
                        mesajYonetici.coz(tip, veri));

            case FILE_CHUNK ->
                dosyaYonetici.dosyaParcasiAl(
                        mesajYonetici.coz(tip, veri));

            case FILE_END ->
                dosyaAliminiBitir(veri);

            case ACK -> {
                byte[] cozulmusVeri = mesajYonetici.coz(tip, veri);

                dinleyici.ackGeldi(
                        AktarimProtokolu.ackCoz(cozulmusVeri));
            }

            // PEER_STATUS tasarım gereği şifresiz kalıyor.
            case PEER_STATUS -> {
                String durum = new String(
                        veri,
                        StandardCharsets.UTF_8).trim();

                dinleyici.karsiTarafDurumuDegisti(durum);
            }

            case ERROR ->
                dinleyici.hata(
                        new String(
                                veri,
                                StandardCharsets.UTF_8));

            case DISCONNECT ->
                dinleyici.baglantiKesildi();

            default ->
                throw new IOException(
                        "Beklenmeyen mesaj türü: " + tip);
        }
    }

    private void dosyaAliminiBitir(byte[] veri)
            throws IOException, GeneralSecurityException {

        String aktarimId = dosyaYonetici.aktifAktarimId();

        if (aktarimId == null) {
            throw new IOException(
                    "Dosya aktarımı tamamlanırken aktarım kimliği bulunamadı.");
        }

        try {
            byte[] cozulmusVeri = mesajYonetici.coz(
                    MessageType.FILE_END,
                    veri);

            Path dosyaYolu = dosyaYonetici.dosyaAlmayiBitir(
                    cozulmusVeri);

            ackGonder(
                    aktarimId,
                    true,
                    "Dosya başarıyla alındı.");

            dinleyici.dosyaGeldi(dosyaYolu);

        } catch (IOException | GeneralSecurityException e) {

            try {
                ackGonder(
                        aktarimId,
                        false,
                        hataMesaji(e));

            } catch (Exception ackHatasi) {
                e.addSuppressed(ackHatasi);
            }

            dinleyici.hata(
                    "Dosya alınamadı: " + hataMesaji(e));
        }
    }

    private void ackGonder(
            String aktarimId,
            boolean basarili,
            String mesaj)
            throws IOException, GeneralSecurityException {

        byte[] ackVerisi = AktarimProtokolu.ackOlustur(
                aktarimId,
                basarili,
                mesaj);

        mesajYonetici.mesajGonder(
                MessageType.ACK,
                ackVerisi);
    }

    private String hataMesaji(Exception e) {
        return e.getMessage() == null
                ? e.getClass().getSimpleName()
                : e.getMessage();
    }
}