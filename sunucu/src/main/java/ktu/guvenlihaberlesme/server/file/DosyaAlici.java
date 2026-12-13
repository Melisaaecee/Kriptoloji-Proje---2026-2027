package ktu.guvenlihaberlesme.server.file;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Bir istemciden gelen dosyayı parça parça diske yazar.
 * Mevcut dosyanın üstüne yazmaz; bitir() çağrılmadan kapanırsa yarım dosya silinir.
 */
public final class DosyaAlici implements AutoCloseable {

    public record Kayit(Path yol, long boyut) {
    }

    private final Path klasor;
    private final int sahipId;
    private OutputStream cikis;
    private Path yol;
    private long boyut;

    public DosyaAlici(Path klasor, int sahipId) {
        this.klasor = klasor;
        this.sahipId = sahipId;
    }

    /** Yeni dosya açar (yarım kalan öncekini siler). Yol bilgisi atılmış temiz dosya adını döndürür. */
    public String basla(byte[] adBaytlari) throws IOException {
        close();
        Path ad = Path.of(new String(adBaytlari, StandardCharsets.UTF_8)).getFileName();
        if (ad == null) {
            throw new IOException("Geçersiz dosya adı");
        }
        Files.createDirectories(klasor);

        Path aday = klasor.resolve(sahipId + "_" + ad);
        for (int n = 1; cikis == null; n++) {
            try {
                cikis = Files.newOutputStream(aday, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException e) {
                aday = klasor.resolve(sahipId + "_" + n + "_" + ad);
            }
        }
        yol = aday;
        boyut = 0;
        return ad.toString();
    }

    public void yaz(byte[] parca) throws IOException {
        acikOlmali();
        cikis.write(parca);
        boyut += parca.length;
    }

    public Kayit bitir() throws IOException {
        acikOlmali();
        OutputStream o = cikis;
        cikis = null;
        o.close();
        return new Kayit(yol, boyut);
    }

    /** bitir() çağrılmamış yarım dosya varsa kapatır ve siler. */
    @Override
    public void close() {
        if (cikis == null) {
            return;
        }
        try {
            cikis.close();
        } catch (IOException ignored) {
        }
        cikis = null;
        try {
            Files.deleteIfExists(yol);
        } catch (IOException ignored) {
        }
    }

    private void acikOlmali() throws IOException {
        if (cikis == null) {
            throw new IOException("Açık dosya yok (FILE_START gelmedi)");
        }
    }
}