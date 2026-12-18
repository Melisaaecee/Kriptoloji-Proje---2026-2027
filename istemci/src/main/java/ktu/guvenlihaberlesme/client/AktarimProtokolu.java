
package ktu.guvenlihaberlesme.client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

public final class AktarimProtokolu {

    private AktarimProtokolu() {
    }

    public record Meta(String aktarimId, String dosyaAdi) {
    }

    public record Ack(String aktarimId, boolean basarili, String mesaj) {
    }

    public static String yeniAktarimId() {
        return UUID.randomUUID().toString();
    }

    public static byte[] metaOlustur(String aktarimId, String dosyaAdi)
            throws IOException {

        uuidDogrula(aktarimId);

        if (dosyaAdi == null || dosyaAdi.isBlank()) {
            throw new IOException("Dosya adı boş olamaz.");
        }

        ByteArrayOutputStream baytAkisi = new ByteArrayOutputStream();

        try (DataOutputStream cikti = new DataOutputStream(baytAkisi)) {
            cikti.writeUTF(aktarimId);
            cikti.writeUTF(dosyaAdi);
        }

        return baytAkisi.toByteArray();
    }

    public static Meta metaCoz(byte[] veri) throws IOException {

        try (DataInputStream girdi = new DataInputStream(
                new ByteArrayInputStream(veri))) {

            String aktarimId = girdi.readUTF();
            String dosyaAdi = girdi.readUTF();

            uuidDogrula(aktarimId);

            if (dosyaAdi.isBlank() || girdi.available() != 0) {
                throw new IOException("FILE_META verisi geçersiz.");
            }

            return new Meta(aktarimId, dosyaAdi);
        } catch (IllegalArgumentException e) {
            throw new IOException("Aktarım ID geçersiz.", e);
        }
    }

    public static byte[] ackOlustur(
            String aktarimId,
            boolean basarili,
            String mesaj) throws IOException {

        uuidDogrula(aktarimId);

        ByteArrayOutputStream baytAkisi = new ByteArrayOutputStream();

        try (DataOutputStream cikti = new DataOutputStream(baytAkisi)) {
            cikti.writeUTF(aktarimId);
            cikti.writeBoolean(basarili);
            cikti.writeUTF(mesaj == null ? "" : mesaj);
        }

        return baytAkisi.toByteArray();
    }

    public static Ack ackCoz(byte[] veri) throws IOException {

        try (DataInputStream girdi = new DataInputStream(
                new ByteArrayInputStream(veri))) {

            String aktarimId = girdi.readUTF();
            boolean basarili = girdi.readBoolean();
            String mesaj = girdi.readUTF();

            uuidDogrula(aktarimId);

            if (girdi.available() != 0) {
                throw new IOException("ACK verisi geçersiz.");
            }

            return new Ack(aktarimId, basarili, mesaj);
        } catch (IllegalArgumentException e) {
            throw new IOException("ACK aktarım ID geçersiz.", e);
        }
    }

    private static void uuidDogrula(String aktarimId) {

        if (aktarimId == null) {
            throw new IllegalArgumentException("Aktarım ID boş olamaz.");
        }

        UUID uuid = UUID.fromString(aktarimId);

        if (!uuid.toString().equals(aktarimId)) {
            throw new IllegalArgumentException("Aktarım ID biçimi geçersiz.");
        }
    }
}
