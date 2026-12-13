package ktu.guvenlihaberlesme.server.routing;

import java.security.GeneralSecurityException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import ktu.guvenlihaberlesme.protocol.MessageType;

/** Bağlı alıcıları tutar ve bir mesajı göndericiden başka hazır alıcılara iletir. */
public final class Yonlendirici {

    private final Set<Alici> aliciler = ConcurrentHashMap.newKeySet();

    public void ekle(Alici alici) {
        aliciler.add(alici);
    }

    public void cikar(Alici alici) {
        aliciler.remove(alici);
    }

    /** En az bir alıcıya iletildiyse true. Bir alıcıdaki hata diğerlerini ve göndericiyi etkilemez. */
    public boolean digerlerineIlet(Alici gonderen, MessageType tip, byte[] duzVeri) {
        boolean iletildi = false;
        for (Alici alici : aliciler) {
            if (alici == gonderen || !alici.hazirMi()) {
                continue;
            }
            try {
                alici.gonderDuz(tip, duzVeri);
                iletildi = true;
            } catch (GeneralSecurityException e) {
                System.out.println("[!] Alıcıya şifrelenemedi: " + e.getMessage());
            }
        }
        return iletildi;
    }
}