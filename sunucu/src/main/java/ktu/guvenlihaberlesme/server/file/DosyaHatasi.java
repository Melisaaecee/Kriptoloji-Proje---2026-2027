package ktu.guvenlihaberlesme.server.file;

/** Dosya aktarımında istemciden kaynaklanan kural ihlali (geçersiz ad, boyut sınırı, sırasız mesaj). */
public final class DosyaHatasi extends Exception {

    public DosyaHatasi(String mesaj) {
        super(mesaj);
    }
}