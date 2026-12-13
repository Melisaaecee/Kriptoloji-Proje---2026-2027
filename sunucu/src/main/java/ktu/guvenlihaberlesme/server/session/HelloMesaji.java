package ktu.guvenlihaberlesme.server.session;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import ktu.guvenlihaberlesme.crypto.kex.KexMethod;

/**
 * HELLO verisi: "MODE=GUVENLI;KEX=RSA_2048" ya da "MODE=GUVENSIZ;KEX=YOK".
 * Başka alanlar (örneğin ID, TARGET) gelirse yok sayılır.
 */
record HelloMesaji(boolean guvenli, KexMethod yontem) {

    static HelloMesaji coz(byte[] veri) throws ProtokolHatasi {
        Map<String, String> alanlar = new HashMap<>();
        for (String parca : new String(veri, StandardCharsets.UTF_8).split(";")) {
            String[] kv = parca.split("=", 2);
            if (kv.length != 2) {
                throw new ProtokolHatasi("Geçersiz HELLO alanı: " + parca);
            }
            alanlar.put(kv[0].trim().toUpperCase(Locale.ROOT), kv[1].trim());
        }
        String mod = alanlar.get("MODE");
        String kex = alanlar.get("KEX");
        if (mod == null || kex == null) {
            throw new ProtokolHatasi("HELLO içinde MODE ve KEX alanları olmalı");
        }
        return switch (mod.toUpperCase(Locale.ROOT)) {
            case "GUVENSIZ" -> {
                if (!kex.equalsIgnoreCase("YOK")) {
                    throw new ProtokolHatasi("GUVENSIZ modda KEX=YOK olmalı");
                }
                yield new HelloMesaji(false, null);
            }
            case "GUVENLI" -> new HelloMesaji(true, yontem(kex));
            default -> throw new ProtokolHatasi("Geçersiz MODE: " + mod);
        };
    }

    private static KexMethod yontem(String ad) throws ProtokolHatasi {
        try {
            return KexMethod.valueOf(ad.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ProtokolHatasi("Geçersiz KEX yöntemi: " + ad);
        }
    }
}