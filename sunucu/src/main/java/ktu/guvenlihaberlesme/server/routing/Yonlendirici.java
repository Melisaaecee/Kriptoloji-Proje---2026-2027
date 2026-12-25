
package ktu.guvenlihaberlesme.server.routing;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import ktu.guvenlihaberlesme.protocol.MessageType;
import ktu.guvenlihaberlesme.server.SunucuLoglayici;

/**
 * İki yuvalı yönlendirici: en fazla iki istemci kabul eder ve ikisini birbirine
 * eşler.
 * Mesajları karşı istemciye iletir ve PDF aktarımlarının ACK süreçlerini
 * yönetir.
 *
 * <p>
 * Kilit sırası: yönlendirici kilidi, sonra oturumun kendi yazma kilidi.
 */
public final class Yonlendirici {

    public static final int KAPASITE = 2;

    /** Bir yuvaya yerleşen istemcinin kimliği ve karşı yuvanın kimliği. */
    public record Atama(String kimlik, String karsiKimlik) {
    }

    /** Bir PDF aktarımının gönderici ve alıcı bilgileri. */
    private record AktarimRotasi(
            UUID aktarimId,
            Alici gonderen,
            Alici alici) {
    }

    private final Alici[] yuvalar = new Alici[KAPASITE];

    /** ACK bekleyen PDF aktarımları. */
    private final Map<UUID, AktarimRotasi> aktarimlar = new HashMap<>();

    /** Sunucunun ortak loglayıcısı. */
    private final SunucuLoglayici loglayici;

    public Yonlendirici(SunucuLoglayici loglayici) {
        this.loglayici = loglayici;
    }

    /** İlk boş yuvaya yerleştirir. Dolu ise null. */
    public synchronized Atama kaydet(Alici alici) {
        for (int i = 0; i < KAPASITE; i++) {
            if (yuvalar[i] == null) {
                yuvalar[i] = alici;
                return new Atama(
                        kimlik(i),
                        kimlik(KAPASITE - 1 - i));
            }
        }
        return null;
    }

    /**
     * Alıcının kanalı kuruldu.
     * Karşı istemcinin durumunu bildirir.
     */
    public synchronized void hazirOldu(Alici alici) {
        if (!kayitliMi(alici)) {
            return;
        }

        Alici karsi = karsisi(alici);
        boolean karsiHazir = karsi != null && karsi.hazirMi();

        alici.karsiDurumuBildir(
                karsiHazir ? PeerDurumu.READY : PeerDurumu.WAITING);

        if (karsiHazir) {
            karsi.karsiDurumuBildir(PeerDurumu.READY);
        }
    }

    /**
     * İstemcinin bağlantısını kaldırır.
     * İstemcinin gönderici veya alıcı olduğu bütün aktarım kayıtları temizlenir.
     */
    public synchronized void cikar(Alici alici) {
        Alici karsi = karsisi(alici);
        boolean hazirdi = alici.hazirMi();

        for (int i = 0; i < KAPASITE; i++) {
            if (yuvalar[i] == alici) {
                yuvalar[i] = null;
            }
        }

        // Bağlantısı kapanan istemciye ait aktarım rotalarını temizle.
        int oncekiAktarimSayisi = aktarimlar.size();

        aktarimlar.values().removeIf(
                rota -> rota.gonderen() == alici
                        || rota.alici() == alici);

        int temizlenen = oncekiAktarimSayisi - aktarimlar.size();

        if (temizlenen > 0) {
            loglayici.yaz(
                    "[AKTARIM] " + temizlenen
                            + " aktarım kaydı bağlantı kapanışı nedeniyle temizlendi.");
        }

        if (hazirdi && karsi != null && karsi.hazirMi()) {
            karsi.karsiDurumuBildir(PeerDurumu.DISCONNECTED);
        }
    }

    /** Göndericinin karşısındaki istemci. */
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

    /**
     * Yeni bir PDF aktarımının gönderici ve alıcısını kaydeder.
     *
     * @return kayıt başarılıysa true
     */
    public synchronized boolean aktarimKaydet(
            UUID aktarimId,
            Alici gonderen,
            Alici alici) {

        if (aktarimId == null
                || gonderen == null
                || alici == null
                || gonderen == alici
                || !kayitliMi(gonderen)
                || !kayitliMi(alici)
                || !alici.hazirMi()
                || aktarimlar.containsKey(aktarimId)) {

            return false;
        }

        aktarimlar.put(
                aktarimId,
                new AktarimRotasi(aktarimId, gonderen, alici));

        loglayici.yaz(
                "[AKTARIM] " + aktarimId
                        + " kaydedildi. ACK bekleniyor.");

        return true;
    }

    /**
     * Alıcının ACK mesajını doğrular ve doğru göndericiye iletir.
     *
     * ACK verisi düz haldedir. gonderen.gonderDuz() çağrısı
     * veriyi göndericinin kendi oturum anahtarıyla şifreler.
     */
    public synchronized boolean aktarimOnayla(
            UUID aktarimId,
            Alici onaylayan,
            byte[] ackVerisi) {

        AktarimRotasi rota = aktarimlar.get(aktarimId);

        if (rota == null) {
            loglayici.yaz(
                    "[ACK] Bilinmeyen aktarım ID'si: " + aktarimId);
            return false;
        }

        // ACK yalnızca ilgili aktarımın kayıtlı alıcısından gelebilir.
        if (rota.alici() != onaylayan) {
            loglayici.yaz(
                    "[ACK] Yetkisiz onay girişimi: " + aktarimId);
            return false;
        }

        Alici gonderen = rota.gonderen();

        if (!kayitliMi(gonderen) || !gonderen.hazirMi()) {
            aktarimlar.remove(aktarimId);
            return false;
        }

        try {
            gonderen.gonderDuz(MessageType.ACK, ackVerisi);

            // ACK başarıyla gönderildiyse aktarım rotasını kaldır.
            aktarimlar.remove(aktarimId);

            loglayici.yaz("[ACK] " + aktarimId
                    + " göndericiye başarıyla iletildi.");

            return true;

        } catch (GeneralSecurityException | IOException e) {
            loglayici.yaz("[ACK HATASI] " + aktarimId
                    + ": " + e.getMessage());

            return false;
        }
    }

    /**
     * Tamamlanmadan iptal edilen aktarımın kaydını siler.
     * Yalnızca aktarımın göndericisi veya alıcısı iptal edebilir.
     */
    public synchronized void aktarimIptalEt(
            UUID aktarimId,
            Alici isteyen) {

        AktarimRotasi rota = aktarimlar.get(aktarimId);

        if (rota == null) {
            return;
        }

        if (rota.gonderen() == isteyen || rota.alici() == isteyen) {
            aktarimlar.remove(aktarimId);

            loglayici.yaz(
                    "[AKTARIM] " + aktarimId + " iptal edildi.");
        }
    }

    /** Düz veriyi hedef alıcıya iletir. */
    public boolean ilet(Alici hedef, MessageType tip, byte[] duzVeri) {
        if (hedef == null || !hedef.hazirMi()) {
            return false;
        }

        try {
            hedef.gonderDuz(tip, duzVeri);
            return true;

        } catch (GeneralSecurityException | IOException e) {
            loglayici.yaz(
                    "[AĞ HATASI] Alıcıya veri iletilemedi: "
                            + e.getMessage());

            return false;
        }
    }

    /** Düz veriyi göndericinin karşısındaki istemciye iletir. */
    public boolean digerineIlet(
            Alici gonderen,
            MessageType tip,
            byte[] duzVeri) {

        return ilet(karsisi(gonderen), tip, duzVeri);
    }

    private static String kimlik(int yuva) {
        return "istemci-" + (yuva + 1);
    }

    /**
     * Sunucu kapatılırken kayıtlı istemcilerin anlık listesini döndürür.
     */
    public synchronized Alici[] kayitliAlicilariGetir() {
        return java.util.Arrays.stream(yuvalar)
                .filter(java.util.Objects::nonNull)
                .toArray(Alici[]::new);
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

