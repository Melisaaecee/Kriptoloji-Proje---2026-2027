package ktu.guvenlihaberlesme.protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.Objects;

/**
 * İstemci ve sunucu arasındaki TCP bağlantı akışı üzerinden
 * çerçevelenmiş mesajların yazılmasını ve okunmasını sağlar.
 *
 * Ağdaki çerçeve düzeni:
 * [4 byte: toplam gövde uzunluğu]
 * [1 byte: mesaj tipi kodu]
 * [N byte: ham mesaj verisi]
 *
 * Burada toplam gövde uzunluğu, 1 byte'lık mesaj tipi ile
 * N byte'lık mesaj verisinin toplamına eşittir.
 */
public final class Cerceve {

    // Tek bir çerçevede taşınabilecek azami gövde boyutu (16 MB).
    private static final int MAKSIMUM_BOYUT = 16 * 1024 * 1024;

    // Mesaj tipi alanının sabit byte uzunluğu.
    private static final int MESAJ_TIPI_BOYUTU = 1;

    // Tüm metotlar statik yardımcı olarak sunulduğundan örneklenemez.
    private Cerceve() {
    }

    /**
     * İletilecek veya akıştan okunan tek bir protokol mesajını taşır.
     *
     * Çağrı yapan tarafın dizi içeriğini sonradan değiştirmesini önlemek
     * amacıyla hem yapıcıda hem erişim metodunda savunmacı kopya alınır.
     */
    public record Mesaj(MessageType tip, byte[] veri) {

        public Mesaj {
            Objects.requireNonNull(tip, "Mesaj tipi null olamaz.");
            Objects.requireNonNull(veri, "Mesaj verisi null olamaz.");

            // Gövde uzunluğu 1 byte tip ve N byte veriden oluştuğu için veri sınırı
            // düşülür.
            if (veri.length > MAKSIMUM_BOYUT - MESAJ_TIPI_BOYUTU) {
                throw new IllegalArgumentException(
                        "Mesaj verisi maksimum boyutu aşamaz.");
            }

            veri = veri.clone();
        }

        /**
         * İç byte dizisinin dışarıdan doğrudan değiştirilmemesi için kopyasını
         * döndürür.
         */
        @Override
        public byte[] veri() {
            return veri.clone();
        }
    }

    /**
     * Hazır {@link Mesaj} nesnesini TCP çıkış akışına yazar.
     *
     * @param cikis mesajın gönderileceği çıkış akışı
     * @param mesaj gönderilecek mesaj nesnesi
     */
    public static void yaz(
            DataOutputStream cikis,
            Mesaj mesaj) throws IOException {

        Objects.requireNonNull(mesaj, "Mesaj null olamaz.");

        yaz(cikis, mesaj.tip(), mesaj.veri());
    }

    /**
     * Mesaj tipini ve veri dizisini çerçeveleyerek TCP çıkış akışına yazar.
     *
     * Önce toplam gövde boyutu, ardından mesaj tipi ve son olarak
     * ham veri dizisi sırayla yazılır.
     *
     * @param cikis     mesajın gönderileceği çıkış akışı
     * @param mesajTipi gönderilecek mesajın türü
     * @param veri      gönderilecek ham byte verisi
     */
    public static void yaz(
            DataOutputStream cikis,
            MessageType mesajTipi,
            byte[] veri) throws IOException {

        Objects.requireNonNull(cikis, "Çıkış akışı null olamaz.");
        Objects.requireNonNull(mesajTipi, "Mesaj tipi null olamaz.");
        Objects.requireNonNull(veri, "Mesaj verisi null olamaz.");

        int govdeBoyutu = MESAJ_TIPI_BOYUTU + veri.length;

        if (govdeBoyutu > MAKSIMUM_BOYUT) {
            throw new IOException(
                    "Mesaj boyutu maksimum sınırı aşıyor: "
                            + govdeBoyutu);
        }

        // Çerçeve başlığı: toplam gövde uzunluğu (4 byte).
        cikis.writeInt(govdeBoyutu);

        // Mesaj tipi kodu (1 byte).
        cikis.writeByte(mesajTipi.getKod());

        // Mesaj yükü (N byte).
        cikis.write(veri);

        // Tamponlanan byte'ları gecikmeden ağa aktarır.
        cikis.flush();
    }

    /**
     * TCP giriş akışından tek bir mesaj çerçevesini eksiksiz okur.
     *
     * Önce 4 byte gövde uzunluğu okunur, boyut doğrulanır, ardından mesaj tipi
     * çözümlenir ve kalan byte'lar tamamı gelene kadar okunur.
     *
     * @param giris çerçevenin okunacağı giriş akışı
     * @return okunan mesajı temsil eden {@link Mesaj} kaydı
     */
    public static Mesaj oku(
            DataInputStream giris) throws IOException {

        Objects.requireNonNull(giris, "Giriş akışı null olamaz.");

        // Toplam gövde uzunluğunu (tip + veri) oku.
        int govdeBoyutu = giris.readInt();

        // En az mesaj tipi kadar (1 byte) ve tanımlı üst sınır içinde olmalı.
        if (govdeBoyutu < MESAJ_TIPI_BOYUTU
                || govdeBoyutu > MAKSIMUM_BOYUT) {

            throw new IOException(
                    "Geçersiz çerçeve boyutu: " + govdeBoyutu);
        }

        // İşaretsiz byte okuyarak mesaj tipi kodunu elde et.
        int mesajKodu = giris.readUnsignedByte();

        MessageType mesajTipi;

        try {
            mesajTipi = MessageType.koddanCevir(mesajKodu);

        } catch (IllegalArgumentException e) {

            throw new IOException(
                    "Bilinmeyen mesaj tipi kodu: " + mesajKodu,
                    e);
        }

        // Mesaj tipinin 1 byte'ı düşüldükten sonra kalan veri uzunluğu.
        int veriUzunlugu = govdeBoyutu - MESAJ_TIPI_BOYUTU;

        // Akışta veri beklenen uzunluktan erken biterse EOFException oluşur.
        byte[] veri = new byte[veriUzunlugu];

        try {
            giris.readFully(veri);

        } catch (EOFException e) {

            throw new EOFException(
                    "Mesaj verisi eksik okundu. Beklenen uzunluk: "
                            + veriUzunlugu + " byte.");
        }

        return new Mesaj(mesajTipi, veri);
    }
}