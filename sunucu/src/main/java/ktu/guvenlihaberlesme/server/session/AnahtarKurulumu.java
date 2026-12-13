package ktu.guvenlihaberlesme.server.session;

import java.security.GeneralSecurityException;
import ktu.guvenlihaberlesme.crypto.kex.KexMethod;
import ktu.guvenlihaberlesme.crypto.kex.KeyExchange;

/**
 * Bir istemciyle anahtar değişiminin sunucu tarafı; süre ve bayt ölçümlerini de tutar.
 * AES anahtarının türetilmesi kütüphanede (SessionKeys) yapılır, burada sadece sonuç alınır.
 */
final class AnahtarKurulumu {

    record Olcum(KexMethod yontem, double uretimMs, int sunucuMesajiBayt,
                 double tamamlamaMs, int istemciMesajiBayt) {
    }

    record Sonuc(byte[] anahtar, Olcum olcum) {
    }

    private final KexMethod yontem;
    private KeyExchange.ServerSide sunucuTarafi;
    private double uretimMs;
    private int sunucuMesajiBayt;

    AnahtarKurulumu(KexMethod yontem) {
        this.yontem = yontem;
    }

    /** İstemciye gönderilecek açık mesajı üretir. */
    byte[] baslat() throws GeneralSecurityException {
        long t0 = System.nanoTime();
        sunucuTarafi = yontem.create().startServer();
        uretimMs = (System.nanoTime() - t0) / 1e6;
        byte[] acik = sunucuTarafi.publicMessage();
        sunucuMesajiBayt = acik.length;
        return acik;
    }

    /** İstemcinin yanıtından AES anahtarına ulaşır. */
    Sonuc tamamla(byte[] istemciMesaji) throws GeneralSecurityException {
        if (sunucuTarafi == null) {
            throw new IllegalStateException("Önce baslat() çağrılmalı");
        }
        long t0 = System.nanoTime();
        byte[] anahtar = sunucuTarafi.complete(istemciMesaji).getEncoded();
        double tamamlamaMs = (System.nanoTime() - t0) / 1e6;
        return new Sonuc(anahtar,
                new Olcum(yontem, uretimMs, sunucuMesajiBayt, tamamlamaMs, istemciMesaji.length));
    }
}