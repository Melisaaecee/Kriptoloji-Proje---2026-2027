package ktu.guvenlihaberlesme.ui.servis;

import ktu.guvenlihaberlesme.client.AktarimProtokolu;
import java.nio.file.Path;

/**
 * JavaFX istemcisinin gelen olaylardan haberdar edilmesini sağlar.
 */
public interface ArayuzIstemciDinleyicisi {

    void mesajGeldi(String metin);

    void dosyaGeldi(Path dosyaYolu);

    void ackGeldi(AktarimProtokolu.Ack ack);

    void karsiTarafDurumuDegisti(String durum);

    void hata(String mesaj);

    void baglantiKesildi();
}