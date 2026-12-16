package ktu.guvenlihaberlesme.server.routing;

import java.io.IOException;
import java.security.GeneralSecurityException;
import ktu.guvenlihaberlesme.protocol.MessageType;

/** Yönlendiricinin mesaj iletebildiği uç (bir istemci oturumu). */
public interface Alici {

    /** Mod ve (güvenliyse) anahtar hazır mı? Hazır değilse mesaj iletilmez. */
    boolean hazirMi();

    /** Düz veriyi bu alıcının kendi kanalıyla şifreleyip gönderir. Yazma başarısız olursa IOException fırlatır. */
    void gonderDuz(MessageType tip, byte[] duzVeri) throws GeneralSecurityException, IOException;

    /** Karşı istemcinin durumunu bu alıcıya PEER_STATUS ile bildirir (en iyi çaba, hata fırlatmaz). */
    void karsiDurumuBildir(PeerDurumu durum);
}