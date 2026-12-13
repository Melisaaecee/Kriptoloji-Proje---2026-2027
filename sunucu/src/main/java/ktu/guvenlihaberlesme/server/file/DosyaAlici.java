package ktu.guvenlihaberlesme.server.file;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Bir istemciden gelen dosyayı parça parça diske yazar.
 * Mevcut dosyanın üstüne yazmaz, boyut sınırı uygular; bitir() çağrılmadan
 * kapanırsa ya da bir hata olursa yarım dosya silinir.
 */
public final class DosyaAlici implements AutoCloseable {

    public record Kayit(Path yol, long boyut) {
    }

    private final Path klasor;
    private final int sahipId;
    private final long azamiBoyut;
    private OutputStream cikis;
    private Path yol;
    private long boyut;

    public DosyaAlici(Path klasor, int sahipId, long azamiBoyut) {
        this.klasor = klasor;
        this.sahipId = sahipId;
        this.azamiBoyut = azamiBoyut;
    }

    /** Yeni dosya açar (yarım kalan öncekini siler). Yol bilgisi atılmış temiz dosya adını döndürür. */
    public String basla(byte[] adBaytlari) throws IOException, DosyaHatasi {
        close();
        Path ad = temizAd(adBaytlari);
        Files.createDirectories(klasor);

        Path aday = klasor.resolve(sahipId + "_" + ad);
        OutputStream o = null;
        for (int n = 1; o == null; n++) {
            try {
                o = Files.newOutputStream(aday, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException e) {
                aday = klasor.resolve(sahipId + "_" + n + "_" + ad);
            }
        }
        cikis = o;
        yol = aday;
        boyut = 0;
        return ad.toString();
    }

    public void yaz(byte[] parca) throws IOException, DosyaHatasi {
        acikOlmali();
        if (boyut + parca.length > azamiBoyut) {
            throw new DosyaHatasi("Dosya boyut sınırını aşıyor (en fazla " + azamiBoyut + " bayt)");
        }
        cikis.write(parca);
        boyut += parca.length;
    }

    public Kayit bitir() throws IOException, DosyaHatasi {
        acikOlmali();
        OutputStream o = cikis;
        cikis = null;
        try {
            o.close();
        } catch (IOException e) {
            sessizSil(yol);
            throw e;
        }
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
        sessizSil(yol);
    }

    private void acikOlmali() throws DosyaHatasi {
        if (cikis == null) {
            throw new DosyaHatasi("Açık dosya yok (FILE_META gelmedi)");
        }
    }

    /** İstemciden gelen ad dışarıdan gelir: yol bilgisi atılır, işletim sisteminin kabul etmediği adlar reddedilir. */
    private static Path temizAd(byte[] adBaytlari) throws DosyaHatasi {
        try {
            Path ad = Path.of(new String(adBaytlari, StandardCharsets.UTF_8)).getFileName();
            if (ad == null || ad.toString().isBlank()) {
                throw new DosyaHatasi("Geçersiz dosya adı");
            }
            return ad;
        } catch (InvalidPathException e) {
            throw new DosyaHatasi("Geçersiz dosya adı");
        }
    }

    private static void sessizSil(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
        }
    }
}