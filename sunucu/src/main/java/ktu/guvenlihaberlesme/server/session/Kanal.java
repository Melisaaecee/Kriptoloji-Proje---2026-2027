
package ktu.guvenlihaberlesme.server.session;

import java.security.GeneralSecurityException;
import java.util.Objects;

import ktu.guvenlihaberlesme.crypto.kanal.GuvenliKanal;
import ktu.guvenlihaberlesme.protocol.MessageType;

/**
 * Bir istemciyle konuşurken verinin nasıl şifrelenip çözüleceğini tanımlar.
 */
interface Kanal {

    byte[] sifrele(MessageType tip, byte[] duz)
            throws GeneralSecurityException;

    byte[] coz(MessageType tip, byte[] veri)
            throws GeneralSecurityException;

    /**
     * Güvensiz mod: veri olduğu gibi gider.
     */
    static Kanal duz() {
        return new Kanal() {

            @Override
            public byte[] sifrele(MessageType tip, byte[] duz) {
                return duz;
            }

            @Override
            public byte[] coz(MessageType tip, byte[] veri) {
                return veri;
            }
        };
    }

    /**
     * Güvenli mod: GuvenliKanal üzerinden şifreleme ve doğrulama yapar.
     */
    static Kanal guvenli(GuvenliKanal guvenliKanal) {

        Objects.requireNonNull(guvenliKanal, "guvenliKanal");

        return new Kanal() {

            @Override
            public byte[] sifrele(MessageType tip, byte[] duz)
                    throws GeneralSecurityException {

                return guvenliKanal.sifrele(tip, duz);
            }

            @Override
            public byte[] coz(MessageType tip, byte[] veri)
                    throws GeneralSecurityException {

                return guvenliKanal.coz(tip, veri);
            }
        };
    }
}
