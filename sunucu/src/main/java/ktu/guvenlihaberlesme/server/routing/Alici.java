package ktu.guvenlihaberlesme.server.routing;

import java.security.GeneralSecurityException;

/** Yönlendiricinin mesaj iletebildiği uç (bir istemci oturumu). */
public interface Alici {

    /** Mod ve (güvenliyse) anahtar hazır mı? Hazır değilse mesaj iletilmez. */
    boolean hazirMi();

    /** Düz veriyi bu alıcının kendi kanalıyla şifreleyip gönderir. */
    void gonderDuz(byte tip, byte[] duzVeri) throws GeneralSecurityException;
}
