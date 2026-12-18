package ktu.guvenlihaberlesme.server.session;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.crypto.sig.ServerIdentity;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import ktu.guvenlihaberlesme.server.file.DosyaAlici;
import ktu.guvenlihaberlesme.server.file.DosyaHatasi;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.server.routing.PeerDurumu;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;

/**
 * Tek istemcinin bağlantısı: mesajları okur, tipine göre ilgili parçaya dağıtır.
 *
 * <p>Karşı istemci hazır değilken gelen TEXT_MSG ve FILE_META reddedilir (ERROR);
 * reddedilen dosya aktarımının parçaları sessizce atılır. Hazır olma ve ayrılma
 * durumları PEER_STATUS ile bildirilir.
 */
public final class Oturum implements Runnable, Alici {

    private static final String IMZA_BAGLAMI =
            "KTU-GUVENLI-HABERLESME-KEX-V1";

    private final int id;
    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final Yonlendirici yonlendirici;
    private final MesajSifreleyici sifreleyici;
    private final DosyaAlici dosyaAlici;

    // Sunucunun kalıcı ML-DSA-65 kimliği.
    private final ServerIdentity sunucuKimligi;

    private volatile Kanal kanal;
    private AnahtarKurulumu kurulum;

    private String kimlik;
    private String karsiKimlik;

    private boolean bitti;
    private boolean elSikismaSuruyor = true;

    private Alici dosyaHedefi;
    private boolean dosyaReddedildi;

    public Oturum(
            int id,
            Socket socket,
            Yonlendirici yonlendirici,
            MesajSifreleyici sifreleyici,
            OturumAyarlari ayarlar,
            ServerIdentity sunucuKimligi) throws IOException {

        this.id = id;
        this.socket = socket;

        this.in = new DataInputStream(
                new BufferedInputStream(socket.getInputStream()));

        this.out = new DataOutputStream(
                new BufferedOutputStream(socket.getOutputStream()));

        this.yonlendirici = yonlendirici;
        this.sifreleyici = sifreleyici;
        this.sunucuKimligi = sunucuKimligi;

        this.dosyaAlici = new DosyaAlici(
                ayarlar.kayitKlasoru(),
                id,
                ayarlar.azamiDosyaBoyutu());

        socket.setSoTimeout(ayarlar.elSikismaZamanAsimiMs());
    }

    public int id() {
        return id;
    }

    /** Yönlendirici kimlikleri atadıktan sonra, thread başlamadan önce çağrılır. */
    public void kimlikAta(String kimlik, String karsiKimlik) {
        this.kimlik = kimlik;
        this.karsiKimlik = karsiKimlik;
    }

    public void reddet(String sebep) {
        System.out.println("[!] Bağlantı " + id + " reddedildi: " + sebep);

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
        }
    }

    @Override
    public boolean hazirMi() {
        return kanal != null;
    }

    @Override
    public void gonderDuz(MessageType tip, byte[] duzVeri)
            throws GeneralSecurityException, IOException {

        try {
            gonder(tip, kanal.sifrele(duzVeri));
        } catch (IOException e) {
            kapat();
            throw e;
        }
    }

    /** Karşı istemcinin durumunu PEER_STATUS ile bildirir. Düz gider (ERROR ve ACK gibi). */
    @Override
    public void karsiDurumuBildir(PeerDurumu durum) {
        String veri = "STATUS=" + durum + ";PEER=" + karsiKimlik;

        try {
            gonder(MessageType.PEER_STATUS, veri.getBytes(StandardCharsets.UTF_8));
            System.out.println("[" + etiket() + "] karşı istemci durumu bildirildi: " + durum);

        } catch (IOException e) {
            System.out.println("[" + etiket() + "] durum bildirilemedi: " + e.getMessage());
            kapat(); // bozuk bağlantı: okuma thread'i temizliği yapar
        }
    }

    private synchronized void gonder(MessageType tip, byte[] veri) throws IOException {
        Cerceve.yaz(out, tip, veri);
    }

    private void hataGonder(String mesaj) {
        try {
            gonder(MessageType.ERROR, mesaj.getBytes(StandardCharsets.UTF_8));

        } catch (IOException e) {
            System.out.println("[" + etiket() + "] hata mesajı gönderilemedi: " + e.getMessage());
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

    @Override
    public void run() {

        System.out.println("[+] " + etiket() + " bağlandı: " + socket.getRemoteSocketAddress());

        try {
            while (!bitti) {
                isle(Cerceve.oku(in));
                elSikismaZamanAsiminiKapat();
            }

        } catch (EOFException e) {
            // İstemci bağlantıyı kapattı.

        } catch (SocketTimeoutException e) {
            System.out.println("[" + etiket() + "] el sıkışma zaman aşımına uğradı");
            hataGonder("El sıkışma zaman aşımı");

        } catch (IOException e) {
            System.out.println("[" + etiket() + "] G/Ç hatası: " + e.getMessage());

        } catch (ProtokolHatasi | DosyaHatasi e) {
            System.out.println("[" + etiket() + "] protokol hatası: " + e.getMessage());
            hataGonder(e.getMessage());

        } catch (GeneralSecurityException e) {
            System.out.println("[" + etiket() + "] güvenlik hatası: " + e);
            hataGonder("Güvenlik hatası");

        } catch (RuntimeException e) {
            System.out.println("[" + etiket() + "] hata: " + e);

        } finally {
            yonlendirici.cikar(this); // hazırdıysa karşıya DISCONNECTED bildirir
            dosyaAlici.close();
            kapat();

            System.out.println("[-] " + etiket() + " ayrıldı");
        }
    }

    private void elSikismaZamanAsiminiKapat() throws IOException {

        if (elSikismaSuruyor && kanal != null) {
            socket.setSoTimeout(0);
            elSikismaSuruyor = false;
        }
    }

    private void isle(Cerceve.Mesaj m)
            throws IOException,
            GeneralSecurityException,
            ProtokolHatasi,
            DosyaHatasi {

        switch (m.tip()) {

            case HELLO -> hello(m.veri());

            case KEX_PAYLOAD -> anahtarTamamla(m.veri());

            // Veri, karşı hazır mı kontrolünden sonra çözülür (reddedilen istek çözülmez).
            case TEXT_MSG -> metin(m.veri());

            case FILE_META -> dosyaBasla(m.veri());

            case FILE_CHUNK -> dosyaParca(m.veri());

            case FILE_END -> dosyaBitir(m.veri());

            case DISCONNECT -> bitti = true;

            default -> throw new ProtokolHatasi(
                    "Beklenmeyen mesaj tipi: " + m.tip());
        }
    }

    private void kanalKontrol() throws ProtokolHatasi {
        if (kanal == null) {
            throw new ProtokolHatasi(
                    "Önce HELLO ve anahtar kurulumu tamamlanmalı");
        }
    }

    private byte[] coz(byte[] veri)
            throws ProtokolHatasi, GeneralSecurityException {

        kanalKontrol();
        return kanal.coz(veri);
    }

    private boolean karsiHazirMi() {
        Alici karsi = yonlendirici.karsisi(this);
        return karsi != null && karsi.hazirMi();
    }

    private void hello(byte[] veri)
            throws IOException,
            ProtokolHatasi,
            GeneralSecurityException {

        if (kanal != null || kurulum != null) {
            throw new ProtokolHatasi("HELLO tekrar gönderilemez");
        }

        HelloMesaji hello = HelloMesaji.coz(veri);

        System.out.println(
                "[" + etiket() + "] HELLO: mod="
                + (hello.guvenli()
                ? "güvenli (" + hello.yontem() + ")"
                : "güvensiz"));

        // Önce istemciye kendi kimliğini ve karşı istemciyi bildir.
        gonder(
                MessageType.SERVER_HELLO,
                ("SERVER=OK;ID=" + kimlik + ";TARGET=" + karsiKimlik)
                        .getBytes(StandardCharsets.UTF_8));

        if (!hello.guvenli()) {
            kanal = Kanal.duz();
            yonlendirici.hazirOldu(this);
            return;
        }

        kurulum = new AnahtarKurulumu(hello.yontem());

        // Sunucunun geçici anahtar değişimi verisi.
        byte[] kexVerisi = kurulum.baslat();

        // KEX verisini ve oturum bilgilerini ML-DSA-65 ile imzala.
        byte[] imzaliMesaj = imzaliKexMesaji(veri, hello, kexVerisi);

        // İstemciye imzalı KEX_INIT gönder.
        gonder(MessageType.KEX_INIT, imzaliMesaj);
    }

    /**
     * İmzalanan veri: protokol bağlamı, yöntem, iki kimlik, istemcinin ham HELLO verisi ve KEX verisi.
     * Dönüş biçimi: [4 bayt KEX uzunluğu][KEX verisi][4 bayt imza uzunluğu][ML-DSA-65 imzası].
     */
    private byte[] imzaliKexMesaji(
            byte[] helloVerisi,
            HelloMesaji hello,
            byte[] kexVerisi)
            throws IOException, GeneralSecurityException {

        ByteArrayOutputStream transcriptBuffer = new ByteArrayOutputStream();

        try (DataOutputStream transcript = new DataOutputStream(transcriptBuffer)) {

            transcript.writeUTF(IMZA_BAGLAMI);
            transcript.writeUTF(hello.yontem().name());
            transcript.writeUTF(kimlik);
            transcript.writeUTF(karsiKimlik);

            transcript.writeInt(helloVerisi.length);
            transcript.write(helloVerisi);

            transcript.writeInt(kexVerisi.length);
            transcript.write(kexVerisi);
        }

        byte[] imzalanacakVeri = transcriptBuffer.toByteArray();

        // Aynı ServerIdentity nesnesi birden fazla oturumda kullanılıyor.
        byte[] imza;

        synchronized (sunucuKimligi) {
            imza = sunucuKimligi.sign(imzalanacakVeri);
        }

        ByteArrayOutputStream sonucBuffer = new ByteArrayOutputStream();

        try (DataOutputStream sonuc = new DataOutputStream(sonucBuffer)) {

            sonuc.writeInt(kexVerisi.length);
            sonuc.write(kexVerisi);

            sonuc.writeInt(imza.length);
            sonuc.write(imza);
        }

        return sonucBuffer.toByteArray();
    }

    private void anahtarTamamla(byte[] istemciMesaji)
            throws IOException,
            ProtokolHatasi,
            GeneralSecurityException {

        if (kurulum == null || kanal != null) {
            throw new ProtokolHatasi("Beklenmeyen KEX_PAYLOAD");
        }

        AnahtarKurulumu.Sonuc sonuc = kurulum.tamamla(istemciMesaji);

        AnahtarKurulumu.Olcum o = sonuc.olcum();

        System.out.printf(
                "[%s] %s: üretim %.2f ms (%d bayt), "
                + "tamamlama %.2f ms (%d bayt)%n",
                etiket(),
                o.yontem(),
                o.uretimMs(),
                o.sunucuMesajiBayt(),
                o.tamamlamaMs(),
                o.istemciMesajiBayt());

        kurulum = null;

        gonder(MessageType.ACK, new byte[0]);

        kanal = Kanal.aes(sifreleyici, sonuc.anahtar());

        // ACK'den sonra: istemci anahtar kurulumunu bitirmeden durum mesajı almaz.
        yonlendirici.hazirOldu(this);
    }

    private void metin(byte[] sifreliVeri)
            throws ProtokolHatasi, GeneralSecurityException {

        kanalKontrol();

        if (!karsiHazirMi()) {
            karsiYokBildir("metin");
            return;
        }

        byte[] duz = coz(sifreliVeri);

        System.out.println(
                "[" + etiket() + "] metin: "
                + new String(duz, StandardCharsets.UTF_8));

        if (!yonlendirici.digerineIlet(this, MessageType.TEXT_MSG, duz)) {
            // Karşı istemci tam bu sırada ayrılmış olabilir.
            karsiYokBildir("metin");
        }
    }

    private void dosyaBasla(byte[] sifreliAd)
            throws IOException,
            ProtokolHatasi,
            GeneralSecurityException,
            DosyaHatasi {

        kanalKontrol();
        dosyaHedefi = null;

        if (!karsiHazirMi()) {
            dosyaReddedildi = true;
            karsiYokBildir("dosya");
            return;
        }

        dosyaReddedildi = false;

        String ad = dosyaAlici.basla(coz(sifreliAd));

        System.out.println("[" + etiket() + "] dosya geliyor: " + ad);

        // Alıcı burada sabitlenir: aktarım sırasında karşıya başka biri bağlansa bile parçalar ona gitmez.
        Alici karsi = yonlendirici.karsisi(this);

        if (yonlendirici.ilet(
                karsi,
                MessageType.FILE_META,
                ad.getBytes(StandardCharsets.UTF_8))) {

            dosyaHedefi = karsi;

        } else {
            // Karşı istemci tam bu sırada ayrıldı: aktarımı baştan iptal et, yarım dosyayı sil.
            dosyaAlici.close();
            dosyaReddedildi = true;
            karsiYokBildir("dosya");
        }
    }

    private void dosyaParca(byte[] sifreliVeri)
            throws IOException,
            ProtokolHatasi,
            GeneralSecurityException,
            DosyaHatasi {

        if (dosyaReddedildi) {
            return; // Reddedilen aktarımın parçaları sessizce atılır.
        }

        byte[] parca = coz(sifreliVeri);

        dosyaAlici.yaz(parca);
        dosyayiIlet(MessageType.FILE_CHUNK, parca);
    }

    private void dosyaBitir(byte[] sifreliVeri)
            throws IOException,
            ProtokolHatasi,
            GeneralSecurityException,
            DosyaHatasi {

        if (dosyaReddedildi) {
            dosyaReddedildi = false;
            return;
        }

        coz(sifreliVeri);

        DosyaAlici.Kayit kayit = dosyaAlici.bitir();

        System.out.println(
                "[" + etiket() + "] dosya kaydedildi: "
                + kayit.yol() + " (" + kayit.boyut() + " bayt)");

        dosyayiIlet(MessageType.FILE_END, new byte[0]);

        dosyaHedefi = null;
    }

    private void dosyayiIlet(MessageType tip, byte[] veri) {

        Alici hedef = dosyaHedefi;

        if (hedef == null) {
            return;
        }

        if (!yonlendirici.ilet(hedef, tip, veri)) {

            dosyaHedefi = null;

            System.out.println(
                    "[" + etiket() + "] karşı istemci aktarım sırasında ayrıldı.");

            hataGonder(
                    "Karşı istemci aktarım sırasında ayrıldı; "
                    + "dosya sadece sunucuya kaydedildi");
        }
    }

    private void karsiYokBildir(String ne) {

        System.out.println(
                "[" + etiket() + "] " + ne
                + " reddedildi: karşı istemci hazır değil.");

        hataGonder("Karşı istemci hazır değil; " + ne + " gönderilemez");
    }
}
