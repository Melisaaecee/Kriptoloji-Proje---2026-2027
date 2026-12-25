
package ktu.guvenlihaberlesme.server.session;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.util.UUID;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.function.Consumer;

import ktu.guvenlihaberlesme.crypto.sig.ServerIdentity;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import ktu.guvenlihaberlesme.server.file.DosyaAlici;
import ktu.guvenlihaberlesme.server.file.DosyaHatasi;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.server.routing.PeerDurumu;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;

/**
 * Tek istemcinin bağlantısı: mesajları okur ve tipine göre ilgili parçaya
 * dağıtır.
 * El sıkışma {@link ElSikisma}, dosya aktarımı {@link DosyaAktarimi} içindedir.
 *
 * <p>
 * Karşı istemci hazır değilken gelen TEXT_MSG ve FILE_META reddedilir (ERROR).
 * Hazır olma ve ayrılma durumları PEER_STATUS ile karşı tarafa bildirilir.
 */
public final class Oturum implements Runnable, Alici {

    private final int id;
    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final Yonlendirici yonlendirici;
    private final ElSikisma elSikisma;
    private final DosyaAktarimi dosyaAktarimi;
    private final Consumer<String> logDinleyicisi;

    private String kimlik;
    private String karsiKimlik;

    private volatile boolean bitti;
    private boolean zamanAsimiAcik = true;

    public Oturum(
            int id,
            Socket socket,
            Yonlendirici yonlendirici,
            OturumAyarlari ayarlar,
            ServerIdentity sunucuKimligi,
            Consumer<String> logDinleyicisi) throws IOException {

        this.id = id;
        this.socket = socket;

        this.in = new DataInputStream(
                new BufferedInputStream(socket.getInputStream()));

        this.out = new DataOutputStream(
                new BufferedOutputStream(socket.getOutputStream()));

        this.yonlendirici = yonlendirici;
        this.logDinleyicisi = logDinleyicisi != null
                ? logDinleyicisi
                : mesaj -> {
                };

        this.elSikisma = new ElSikisma(this::gonder, sunucuKimligi);

        this.dosyaAktarimi = new DosyaAktarimi(
                new DosyaAlici(
                        ayarlar.kayitKlasoru(),
                        id,
                        ayarlar.azamiDosyaBoyutu()),
                yonlendirici,
                this,
                this::etiket);

        socket.setSoTimeout(ayarlar.elSikismaZamanAsimiMs());
    }

    private void logYaz(String mesaj) {
        System.out.println(mesaj);
        logDinleyicisi.accept(mesaj);
    }

    public int id() {
        return id;
    }

    /**
     * Sunucu yönetimi tarafından çağrıldığında oturum bağlantısını kapatır.
     */
    public void durdur() {
        bitti = true;
        kapat();
    }

    /** Yönlendirici kimlikleri atadıktan sonra, thread başlamadan önce çağrılır. */
    public void kimlikAta(String kimlik, String karsiKimlik) {
        this.kimlik = kimlik;
        this.karsiKimlik = karsiKimlik;
    }

    public void reddet(String sebep) {
        logYaz("[BAĞLANTI] #" + id + " reddedildi: " + sebep);

        hataGonder(sebep);

        try {
            socket.shutdownOutput();
            socket.setSoTimeout(2000);

            while (in.read() != -1) {
                // İstemcinin kapanmasını bekle.
            }

        } catch (IOException ignored) {
        } finally {
            kapat();
            logYaz("[BAĞLANTI] #" + id + " reddedilen bağlantı kapatıldı.");
        }
    }

    // ---------------------------------------------------------------------
    // Alici: yönlendiricinin bu istemciye eriştiği yer
    // ---------------------------------------------------------------------

    @Override
    public boolean hazirMi() {
        return elSikisma.tamam();
    }

    /**
     * Karşı istemciye gönderilecek veri bu oturumun anahtarıyla şifrelenir.
     *
     * Şifreleme ve çerçeve yazımı aynı kilit altında yapılır.
     * Böylece sıra numarası ile TCP gönderim sırası birbirinden kopmaz.
     */
    @Override
    public synchronized void gonderDuz(MessageType tip, byte[] duzVeri)
            throws GeneralSecurityException, IOException {

        try {
            Kanal kanal = elSikisma.kanal();

            if (kanal == null) {
                throw new GeneralSecurityException(
                        "Güvenli kanal henüz kurulmadı");
            }

            byte[] sifreliVeri = kanal.sifrele(tip, duzVeri);

            gonder(tip, sifreliVeri);

        } catch (IOException e) {
            kapat();
            throw e;
        }
    }

    /**
     * Karşı istemcinin durumunu PEER_STATUS ile bildirir.
     * Mevcut protokol tasarımında düz gönderilir.
     */
    @Override
    public void karsiDurumuBildir(PeerDurumu durum) {
        String veri = "STATUS=" + durum + ";PEER=" + karsiKimlik;

        try {
            gonder(
                    MessageType.PEER_STATUS,
                    veri.getBytes(StandardCharsets.UTF_8));

            logYaz(
                    "[DURUM] " + etiket()
                            + ": Karşı istemci durumu bildirildi (" + durum + ").");

        } catch (IOException e) {
            logYaz(
                    "[HATA] " + etiket()
                            + ": Durum bildirilemedi: " + e.getMessage());
            kapat();
        }
    }

    // ---------------------------------------------------------------------
    // Okuma döngüsü ve mesaj dağıtımı
    // ---------------------------------------------------------------------

    @Override
    public void run() {

        logYaz("");

        logYaz(
                "[BAĞLANTI] " + etiket()
                        + " bağlandı: " + socket.getRemoteSocketAddress());

        try {
            while (!bitti) {
                isle(Cerceve.oku(in));
                zamanAsiminiKaldir();
            }

        } catch (EOFException e) {
            // İstemci bağlantıyı kapattı.

        } catch (SocketTimeoutException e) {
            logYaz(
                    "[ZAMAN AŞIMI] " + etiket()
                            + ": El sıkışma zaman aşımına uğradı.");
            hataGonder("El sıkışma zaman aşımı");

        } catch (IOException e) {
            logYaz(
                    "[AĞ HATASI] " + etiket()
                            + ": " + e.getMessage());

        } catch (ProtokolHatasi | DosyaHatasi e) {
            logYaz(
                    "[PROTOKOL HATASI] " + etiket()
                            + ": " + e.getMessage());
            hataGonder(e.getMessage());

        } catch (GeneralSecurityException e) {
            logYaz(
                    "[GÜVENLİK HATASI] " + etiket()
                            + ": " + e);
            hataGonder("Güvenlik hatası");

        } catch (RuntimeException e) {
            logYaz(
                    "[BEKLENMEYEN HATA] " + etiket()
                            + ": " + e);

        } finally {
            yonlendirici.cikar(this);
            dosyaAktarimi.kapat();
            kapat();

            logYaz("[BAĞLANTI] " + etiket() + " bağlantısı kapandı.");
            logYaz("[SUNUCU] Bağlı istemci sayısı: "
                    + yonlendirici.kayitliAlicilariGetir().length
                    + " / " + Yonlendirici.KAPASITE);
        }
    }

    /** El sıkışma bitince boşta bekleme normal olduğundan zaman aşımı kalkar. */
    private void zamanAsiminiKaldir() throws IOException {

        if (zamanAsimiAcik && elSikisma.tamam()) {
            socket.setSoTimeout(0);
            zamanAsimiAcik = false;
        }
    }

    private void isle(Cerceve.Mesaj m)
            throws IOException,
            GeneralSecurityException,
            ProtokolHatasi,
            DosyaHatasi {

        switch (m.tip()) {

            case HELLO -> {
                elSikisma.hello(m.veri(), kimlik, karsiKimlik);
                hazirsaBildir();
            }

            case KEX_PAYLOAD -> {
                elSikisma.anahtarTamamla(m.veri());
                hazirsaBildir();
            }

            case TEXT_MSG -> metin(m.veri());

            case FILE_META -> {
                if (!dosyaAktarimi.basla(kanalGerekli(), m.veri())) {
                    karsiYokBildir("dosya");
                }
            }

            case FILE_CHUNK ->
                aktarimSonucu(
                        dosyaAktarimi.parca(kanalGerekli(), m.veri()));

            case FILE_END ->
                aktarimSonucu(
                        dosyaAktarimi.bitir(kanalGerekli(), m.veri()));

            case ACK -> ack(m.veri());

            case DISCONNECT -> bitti = true;

            default -> throw new ProtokolHatasi(
                    "Beklenmeyen mesaj tipi: " + m.tip());
        }
    }

    // ---------------------------------------------------------------------
    // Metin ve durum
    // ---------------------------------------------------------------------

    /** Kanal kurulduysa karşı istemciye ve kendisine durumu bildirir. */
    private void hazirsaBildir() {
        if (elSikisma.tamam()) {
            yonlendirici.hazirOldu(this);
        }
    }

    private void metin(byte[] sifreliVeri)
            throws ProtokolHatasi, GeneralSecurityException {

        Kanal kanal = kanalGerekli();

        // Önce mesajı çöz ve sıra numarasını doğrula.
        byte[] duz = kanal.coz(MessageType.TEXT_MSG, sifreliVeri);

        // Karşı istemci hazır değilse doğrulanmış mesajı kullanmadan reddet.
        if (!karsiHazirMi()) {
            karsiYokBildir("metin");
            return;
        }

        logYaz(
                "[MESAJ] " + etiket()
                        + ": Alınan metin: "
                        + new String(duz, StandardCharsets.UTF_8));

        if (!yonlendirici.digerineIlet(
                this,
                MessageType.TEXT_MSG,
                duz)) {

            karsiYokBildir("metin");
        }
    }

    /**
     * Alıcı istemciden gelen dosya aktarım onayını işler.
     * ACK, gönderen istemciye kendi oturum anahtarıyla yeniden şifrelenerek
     * iletilir.
     */
    private void ack(byte[] sifreliVeri)
            throws IOException, GeneralSecurityException, ProtokolHatasi {

        byte[] duzVeri = kanalGerekli().coz(
                MessageType.ACK,
                sifreliVeri);

        UUID aktarimId;
        boolean basarili;
        String mesaj;

        try (DataInputStream dis = new DataInputStream(
                new ByteArrayInputStream(duzVeri))) {

            try {
                aktarimId = UUID.fromString(dis.readUTF());
            } catch (IllegalArgumentException e) {
                throw new ProtokolHatasi(
                        "ACK aktarım UUID değeri geçersiz");
            }

            basarili = dis.readBoolean();
            mesaj = dis.readUTF();

            if (dis.available() != 0) {
                throw new ProtokolHatasi(
                        "ACK mesajında fazladan veri var");
            }
        }

        boolean iletildi = yonlendirici.aktarimOnayla(
                aktarimId,
                this,
                duzVeri);

        if (iletildi) {
            logYaz(
                    "[DOSYA ACK] " + etiket()
                            + ": ACK alındı. Aktarım: " + aktarimId
                            + ", Başarılı: " + basarili
                            + ", Mesaj: " + mesaj);
        } else {
            logYaz(
                    "[DOSYA ACK] " + etiket()
                            + ": Geçersiz veya yönlendirilemeyen ACK. Aktarım: "
                            + aktarimId);
        }
    }

    private void aktarimSonucu(boolean sorunsuz) {
        if (!sorunsuz) {
            logYaz(
                    "[DOSYA] " + etiket()
                            + ": Karşı istemci aktarım sırasında ayrıldı.");

            hataGonder(
                    "Karşı istemci aktarım sırasında ayrıldı; "
                            + "dosya sadece sunucuya kaydedildi");
        }
    }

    private boolean karsiHazirMi() {
        Alici karsi = yonlendirici.karsisi(this);
        return karsi != null && karsi.hazirMi();
    }

    private void karsiYokBildir(String ne) {

        logYaz(
                "[UYARI] " + etiket()
                        + ": " + ne
                        + " gönderilemedi; karşı istemci hazır değil.");

        hataGonder(
                "Karşı istemci hazır değil; " + ne + " gönderilemez");
    }

    // ---------------------------------------------------------------------
    // Yardımcılar
    // ---------------------------------------------------------------------

    private Kanal kanalGerekli() throws ProtokolHatasi {
        Kanal kanal = elSikisma.kanal();

        if (kanal == null) {
            throw new ProtokolHatasi(
                    "Önce HELLO ve anahtar kurulumu tamamlanmalı");
        }

        return kanal;
    }

    /**
     * TCP çerçevesini yazar.
     * synchronized olması, şifreleme ve yazma işlemlerinin aynı kilitle
     * korunmasını sağlar.
     */
    private synchronized void gonder(
            MessageType tip,
            byte[] veri) throws IOException {

        Cerceve.yaz(out, tip, veri);
    }

    private void hataGonder(String mesaj) {
        try {
            gonder(
                    MessageType.ERROR,
                    mesaj.getBytes(StandardCharsets.UTF_8));

        } catch (IOException e) {
            logYaz(
                    "[HATA] " + etiket()
                            + ": Hata mesajı gönderilemedi: " + e.getMessage());
        }
    }

    private void kapat() {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private String etiket() {
        return kimlik != null ? kimlik : String.valueOf(id);
    }
}
