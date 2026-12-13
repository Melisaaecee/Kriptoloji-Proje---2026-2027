package ktu.guvenlihaberlesme.server.session;

/** İstemcinin protokole aykırı davranışı (yanlış sıra, geçersiz HELLO...). */
final class ProtokolHatasi extends Exception {

    ProtokolHatasi(String mesaj) {
        super(mesaj);
    }
}
