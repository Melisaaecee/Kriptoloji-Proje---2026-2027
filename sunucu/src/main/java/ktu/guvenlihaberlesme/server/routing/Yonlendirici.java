package ktu.guvenlihaberlesme.server.routing;

import java.io.IOException;
import java.security.GeneralSecurityException;
import ktu.guvenlihaberlesme.protocol.MessageType;

/**
 * İki yuvalı yönlendirici: en fazla iki istemci kabul eder ve ikisini birbirine eşler.
 * Bir mesaj her zaman göndericinin karşısındaki istemciye gider. İstemcilerin hazır olma
 * ve ayrılma durumlarını karşı tarafa bildirir.
 *
 * <p>Kilit sırası: yönlendirici kilidi, sonra oturumun kendi yazma kilidi. Oturumlar yazma
 * kilidini tutarken yönlendiriciyi çağırmaz, bu yüzden kilitlenme olmaz.
 */
public final class Yonlendirici {

    public static final int KAPASITE = 2;

    /** Bir yuvaya yerleşen istemcinin kimliği ve karşı yuvanın kimliği (karşıda kimse olmasa da belli). */
    public record Atama(String kimlik, String karsiKimlik) {
    }

    private final Alici[] yuvalar = new Alici[KAPASITE];

    /** İlk boş yuvaya yerleştirir. Dolu ise null. */
    public synchronized Atama kaydet(Alici alici) {
        for (int i = 0; i < KAPASITE; i++) {
            if (yuvalar[i] == null) {
                yuvalar[i] = alici;
                // Karşı yuva: iki yuvalı düzende diğeri (0 <-> 1).
                return new Atama(kimlik(i), kimlik(KAPASITE - 1 - i));
            }
        }
        return null;
    }

    /**
     * Alıcının kanalı kuruldu (güvensizde HELLO, güvenlide anahtar değişimi bitti).
     * Kendisine karşının durumunu, karşı da hazırsa karşıya READY bildirir.
     * Durum hesabı ve gönderimi tek kilit altında yapılır; iki istemci aynı anda
     * hazır olsa bile eski bir durum yeni durumun üstüne yazılmaz.
     */
    public synchronized void hazirOldu(Alici alici) {
        if (!kayitliMi(alici)) {
            return;
        }
        Alici karsi = karsisi(alici);
        boolean karsiHazir = karsi != null && karsi.hazirMi();
        alici.karsiDurumuBildir(karsiHazir ? PeerDurumu.READY : PeerDurumu.WAITING);
        if (karsiHazir) {
            karsi.karsiDurumuBildir(PeerDurumu.READY);
        }
    }

    /** Alıcının yuvasını boşaltır. Hazır olan bir istemci ayrılırsa hazır karşıya DISCONNECTED bildirilir. */
    public synchronized void cikar(Alici alici) {
        Alici karsi = karsisi(alici); // kayıtlı değilse null
        boolean hazirdi = alici.hazirMi();
        for (int i = 0; i < KAPASITE; i++) {
            if (yuvalar[i] == alici) {
                yuvalar[i] = null;
            }
        }
        if (hazirdi && karsi != null && karsi.hazirMi()) {
            karsi.karsiDurumuBildir(PeerDurumu.DISCONNECTED);
        }
    }

    /** Göndericinin karşısındaki istemci. Gönderici kayıtlı değilse ya da karşıda kimse yoksa null. */
    public synchronized Alici karsisi(Alici gonderen) {
        if (!kayitliMi(gonderen)) {
            return null;
        }
        for (Alici alici : yuvalar) {
            if (alici != null && alici != gonderen) {
                return alici;
            }
        }
        return null;
    }

    /** Düz veriyi hedef alıcıya iletir. Hedef yok, hazır değil ya da yazma başarısızsa false. */
    public boolean ilet(Alici hedef, MessageType tip, byte[] duzVeri) {
        if (hedef == null || !hedef.hazirMi()) {
            return false;
        }
        try {
            hedef.gonderDuz(tip, duzVeri);
            return true;
        } catch (GeneralSecurityException | IOException e) {
            // Alıcıdaki hata göndericiyi etkilemez; gönderen false ile haberdar olur.
            System.out.println("[AĞ HATASI] Alıcıya veri iletilemedi: " + e.getMessage());
            return false;
        }
    }

    /** Düz veriyi göndericinin karşısındaki istemciye iletir. */
    public boolean digerineIlet(Alici gonderen, MessageType tip, byte[] duzVeri) {
        return ilet(karsisi(gonderen), tip, duzVeri);
    }

    private static String kimlik(int yuva) {
        return "istemci-" + (yuva + 1);
    }

    /** Sadece synchronized metotlardan çağrılır. */
    private boolean kayitliMi(Alici alici) {
        for (Alici kayitli : yuvalar) {
            if (kayitli == alici) {
                return true;
            }
        }
        return false;
    }
}