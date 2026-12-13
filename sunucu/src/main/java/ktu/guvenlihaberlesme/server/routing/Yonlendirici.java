package ktu.guvenlihaberlesme.server.routing;

import java.security.GeneralSecurityException;
import ktu.guvenlihaberlesme.protocol.MessageType;

/**
 * İki yuvalı yönlendirici: en fazla iki istemci kabul eder ve ikisini birbirine eşler.
 * Bir mesaj her zaman göndericinin karşısındaki istemciye gider.
 */
public final class Yonlendirici {

    public static final int KAPASITE = 2;

    private final Alici[] yuvalar = new Alici[KAPASITE];

    /** İlk boş yuvaya yerleştirir ve "istemci-1" / "istemci-2" kimliğini döndürür. Dolu ise null. */
    public synchronized String kaydet(Alici alici) {
        for (int i = 0; i < KAPASITE; i++) {
            if (yuvalar[i] == null) {
                yuvalar[i] = alici;
                return "istemci-" + (i + 1);
            }
        }
        return null;
    }

    /** Alıcının yuvasını boşaltır. Kayıtlı değilse bir şey yapmaz. */
    public synchronized void cikar(Alici alici) {
        for (int i = 0; i < KAPASITE; i++) {
            if (yuvalar[i] == alici) {
                yuvalar[i] = null;
            }
        }
    }

    /** Düz veriyi karşıdaki istemciye iletir. İletildiyse true. */
    public boolean digerineIlet(Alici gonderen, MessageType tip, byte[] duzVeri) {
        Alici diger = digeri(gonderen);
        if (diger == null || !diger.hazirMi()) {
            return false;
        }
        try {
            diger.gonderDuz(tip, duzVeri);
            return true;
        } catch (GeneralSecurityException e) {
            // Alıcıdaki şifreleme hatası göndericiyi etkilemez.
            System.out.println("[!] Alıcıya şifrelenemedi: " + e.getMessage());
            return false;
        }
    }

    private synchronized Alici digeri(Alici gonderen) {
        for (Alici alici : yuvalar) {
            if (alici != null && alici != gonderen) {
                return alici;
            }
        }
        return null;
    }
}