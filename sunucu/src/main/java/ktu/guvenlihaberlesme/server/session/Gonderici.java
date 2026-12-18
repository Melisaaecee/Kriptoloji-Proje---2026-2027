package ktu.guvenlihaberlesme.server.session;

import java.io.IOException;
import ktu.guvenlihaberlesme.protocol.MessageType;

/** Bir bağlantıya ham mesaj (şifreleme katmanından geçmeden) yazan işlev; Oturum sağlar. */
@FunctionalInterface
interface Gonderici {

    void gonder(MessageType tip, byte[] veri) throws IOException;
}