package ktu.guvenlihaberlesme.protocol;

/**
 * Istemci ve sunucu arasindaki mesaj turlerini tanimlar.
 * Her mesaj turu TCP uzerinden tek byte ile tasinir.
 */
public enum MessageType {
    HELLO(1),           // İstemcinin kendisini tanıtması
    KEX_INIT(2),        // Anahtar değişimi sürecini başlatma
    KEX_PAYLOAD(3),     // Anahtar değişimi verisi taşıma
    TEXT_MSG(4),        // Metin mesajı taşıma
    FILE_META(5),       // Dosya bilgilerini taşıma
    FILE_CHUNK(6),      // Dosya parçası taşıma
    FILE_END(7),        // Dosya aktarımının tamamlandığını bildirme
    ACK(8),             // İşlemin alındığını/onaylandığını bildirme
    SERVER_HELLO(9),    // Sunucunun kendisini tanıtması
    KEX_CONFIRM(10),    // Anahtar değişiminin doğrulanması
    ERROR(11),          // Hata bildirimi
    DISCONNECT(12),   // Bağlantıyı sonlandırma
    PEER_STATUS(13);

    private final byte kod;

    MessageType(int kod) {
        this.kod = (byte) kod;
    }

    public byte getKod() {
        return kod;
    }

    /**
     * Sayisal mesaj kodunu MessageType degerine donusturur.
     */
    public static MessageType koddanCevir(int kod) {

        for (MessageType tur : values()) {
            if (Byte.toUnsignedInt(tur.kod) == kod) {
                return tur;
            }
        }

        throw new IllegalArgumentException(
                "Bilinmeyen mesaj tipi kodu: " + kod);
    }
}
