package ktu.guvenlihaberlesme.server.session;

import java.nio.file.Path;

/**
 * Oturumların ortak ayarları.
 *
 * @param kayitKlasoru          alınan dosyaların yazılacağı klasör
 * @param azamiDosyaBoyutu      tek dosya için bayt sınırı
 * @param elSikismaZamanAsimiMs HELLO ve anahtar kurulumu bitene kadar okuma zaman aşımı
 */
public record OturumAyarlari(Path kayitKlasoru, long azamiDosyaBoyutu, int elSikismaZamanAsimiMs) {
}