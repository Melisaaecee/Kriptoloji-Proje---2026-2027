package ktu.guvenlihaberlesme.server.session;

import java.security.GeneralSecurityException;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;

/** Bir istemciyle konuşurken verinin nasıl şifrelenip çözüleceği. */
interface Kanal {

    byte[] sifrele(byte[] duz) throws GeneralSecurityException;

    byte[] coz(byte[] veri) throws GeneralSecurityException;

    /** Güvensiz mod: veri olduğu gibi gider. */
    static Kanal duz() {
        return new Kanal() {
            @Override
            public byte[] sifrele(byte[] duz) {
                return duz;
            }

            @Override
            public byte[] coz(byte[] veri) {
                return veri;
            }
        };
    }

    /** Güvenli mod: bu istemciye özel anahtarla şifrelenir. */
    static Kanal aes(MesajSifreleyici sifreleyici, byte[] anahtar) {
        return new Kanal() {
            @Override
            public byte[] sifrele(byte[] duz) throws GeneralSecurityException {
                return sifreleyici.encrypt(anahtar, duz);
            }

            @Override
            public byte[] coz(byte[] veri) throws GeneralSecurityException {
                return sifreleyici.decrypt(anahtar, veri);
            }
        };
    }
}
