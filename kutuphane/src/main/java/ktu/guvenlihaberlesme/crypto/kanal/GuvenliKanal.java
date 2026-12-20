package ktu.guvenlihaberlesme.crypto.kanal;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.util.Arrays;
import java.util.Objects;
import javax.crypto.AEADBadTagException;
import javax.crypto.SecretKey;
import ktu.guvenlihaberlesme.crypto.aes.Aes128BlockCipher;
import ktu.guvenlihaberlesme.crypto.aes.AesCbc;
import ktu.guvenlihaberlesme.crypto.aes.ManualAes128;
import ktu.guvenlihaberlesme.crypto.mac.HmacSha256;
import ktu.guvenlihaberlesme.protocol.MessageType;

/**
 * Güvenli modda bir istemci–sunucu bağlantısının şifreleme katmanı: AES-128-CBC ile şifrele, sonra
 * HMAC-SHA256 ile etiketle (Encrypt-then-MAC).
 *
 * <p>Tek başına AES-CBC verinin değiştirilmediğini kanıtlamaz: IV'deki bir biti çeviren saldırgan ilk
 * düz metin bloğundaki aynı biti çevirir; eski mesajlar tekrar gönderilebilir, sıraları değiştirilebilir.
 * Bu sınıf her mesaj için şu veri üzerinden etiket hesaplar:
 * <pre>
 *   etiket = HMAC-SHA256(mac anahtarı, [yön: 1 bayt][sıra no: 8 bayt][mesaj tipi: 1 bayt][IV || şifreli])
 *   ağdaki veri = [16 bayt IV][şifreli bloklar][32 bayt etiket]
 * </pre>
 * <ul>
 *   <li><b>Değiştirme:</b> tek bit değişse etiket tutmaz.</li>
 *   <li><b>Tekrar / sıra değiştirme / mesaj düşürme:</b> sıra numarası ağda gönderilmez, iki taraf da
 *       sayar (TCP sırayı korur). Eski ya da atlanmış mesajın etiketi beklenen numarayla tutmaz.</li>
 *   <li><b>Tip değiştirme:</b> çerçevedeki tip baytı şifresizdir ama etikete girer; bir TEXT_MSG
 *       FILE_CHUNK olarak kabul ettirilemez.</li>
 *   <li><b>Geri yansıtma:</b> yön baytı sayesinde istemcinin mesajı istemciye geri yollanamaz.</li>
 *   <li><b>Padding oracle:</b> etiket doğrulanmadan şifre çözülmez; bozuk veri tek tip hata verir.</li>
 * </ul>
 *
 * <p>Sıra numarası nedeniyle bu nesne durumludur: her bağlantı için bir tane oluşturulur ve
 * {@link #sifrele} çıktıları ağa üretildikleri sırayla yazılmalıdır. Birden çok thread aynı bağlantıya
 * yazıyorsa {@code sifrele(..)} ve soket yazımı aynı kilit altında yapılmalıdır. {@link #coz} bir hata
 * fırlatırsa bağlantı kapatılmalıdır (sayaçlar artık eşleşmez).
 */
public final class GuvenliKanal {

    /** Kanalın hangi uçta çalıştığı; gönderme ve alma yönünü belirler. */
    public enum Taraf {
        ISTEMCI((byte) 1, (byte) 2),
        SUNUCU((byte) 2, (byte) 1);

        private final byte gidenYon;
        private final byte gelenYon;

        Taraf(byte gidenYon, byte gelenYon) {
            this.gidenYon = gidenYon;
            this.gelenYon = gelenYon;
        }
    }

    /** IV + en az bir şifreli blok + etiket. */
    static final int ASGARI_BOY = 2 * Aes128BlockCipher.BLOCK_BYTES + HmacSha256.ETIKET_BAYT;
    /** Şifrelemenin mesaj başına eklediği en büyük ek yük (IV + tam padding bloğu + etiket). */
    public static final int AZAMI_EK_YUK = ASGARI_BOY;

    private final Taraf taraf;
    private final AesCbc aes;
    private final byte[] sifrelemeAnahtari;
    private final byte[] macAnahtari;

    private long gidenSayac;
    private long gelenSayac;

    private GuvenliKanal(Taraf taraf, OturumAnahtarlari anahtarlar, Aes128BlockCipher blokSifre) {
        this.taraf = Objects.requireNonNull(taraf);
        this.aes = new AesCbc(Objects.requireNonNull(blokSifre));
        this.sifrelemeAnahtari = anahtarlar.sifrelemeAnahtari();
        this.macAnahtari = anahtarlar.macAnahtari();
    }

    /** İstemci tarafı, kütüphanesiz AES ile. */
    public static GuvenliKanal istemci(SecretKey oturumAnahtari) throws InvalidKeyException {
        return olustur(oturumAnahtari, Taraf.ISTEMCI, new ManualAes128());
    }

    /** Sunucu tarafı (her istemci bağlantısı için ayrı), kütüphanesiz AES ile. */
    public static GuvenliKanal sunucu(SecretKey oturumAnahtari) throws InvalidKeyException {
        return olustur(oturumAnahtari, Taraf.SUNUCU, new ManualAes128());
    }

    /** Blok şifre seçilebilen genel kurucu (ör. karşılaştırma için {@code JdkAes128}). */
    public static GuvenliKanal olustur(SecretKey oturumAnahtari, Taraf taraf, Aes128BlockCipher blokSifre)
            throws InvalidKeyException {
        return new GuvenliKanal(taraf, OturumAnahtarlari.turet(oturumAnahtari), blokSifre);
    }

    /** Düz veriyi şifreler ve etiketler. Çıktı: {@code [IV][şifreli][32 bayt etiket]}. */
    public synchronized byte[] sifrele(MessageType tip, byte[] duz) throws GeneralSecurityException {
        Objects.requireNonNull(tip, "Mesaj tipi null olamaz");
        Objects.requireNonNull(duz, "Veri null olamaz");
        long sira = gidenSayac;
        tukenmedi(sira);

        byte[] sifreli = aes.encrypt(sifrelemeAnahtari, duz);
        byte[] etiket = HmacSha256.hesapla(macAnahtari, baslik(taraf.gidenYon, sira, tip), sifreli);

        byte[] cikti = Arrays.copyOf(sifreli, sifreli.length + etiket.length);
        System.arraycopy(etiket, 0, cikti, sifreli.length, etiket.length);
        gidenSayac = sira + 1;
        return cikti;
    }

    /**
     * Önce etiketi doğrular, sonra çözer. Etiket tutmazsa (değiştirilmiş, tekrar gönderilmiş, sırası
     * bozulmuş ya da başka tipte gönderilmiş mesaj) {@link AEADBadTagException} fırlatır.
     */
    public synchronized byte[] coz(MessageType tip, byte[] veri) throws GeneralSecurityException {
        Objects.requireNonNull(tip, "Mesaj tipi null olamaz");
        Objects.requireNonNull(veri, "Veri null olamaz");
        int sifreliBoy = veri.length - HmacSha256.ETIKET_BAYT;
        if (veri.length < ASGARI_BOY || sifreliBoy % Aes128BlockCipher.BLOCK_BYTES != 0) {
            throw dogrulanamadi();
        }
        long sira = gelenSayac;
        tukenmedi(sira);

        byte[] sifreli = Arrays.copyOf(veri, sifreliBoy);
        byte[] etiket = Arrays.copyOfRange(veri, sifreliBoy, veri.length);
        if (!HmacSha256.dogrula(macAnahtari, etiket, baslik(taraf.gelenYon, sira, tip), sifreli)) {
            throw dogrulanamadi();
        }

        byte[] duz = aes.decrypt(sifrelemeAnahtari, sifreli);
        gelenSayac = sira + 1;
        return duz;
    }

    private static byte[] baslik(byte yon, long sira, MessageType tip) {
        return ByteBuffer.allocate(1 + Long.BYTES + 1)
                .put(yon)
                .putLong(sira)
                .put(tip.getKod())
                .array();
    }

    private static void tukenmedi(long sayac) {
        if (sayac == Long.MAX_VALUE) {
            throw new IllegalStateException("Sıra numarası tükendi; yeni oturum kurulmalı");
        }
    }

    private static AEADBadTagException dogrulanamadi() {
        return new AEADBadTagException("Mesaj doğrulanamadı (değiştirilmiş, tekrar edilmiş ya da sırası bozulmuş)");
    }
}
