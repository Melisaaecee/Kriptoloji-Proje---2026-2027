package ktu.guvenlihaberlesme.server.session;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import ktu.guvenlihaberlesme.server.file.DosyaAlici;
import ktu.guvenlihaberlesme.server.file.DosyaHatasi;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;

/**
 * Tek istemcinin bağlantısı: mesajları okur, tipine göre ilgili parçaya dağıtır.
 *
 * <p>Akış: HELLO, SERVER_HELLO ve sadece güvenli modda KEX_INIT, KEX_PAYLOAD, ACK.
 * SERVER_HELLO istemciye kendi kimliğini ve karşı istemcinin kimliğini bildirir.
 * Güvenli modda TEXT_MSG, FILE_META, FILE_CHUNK ve FILE_END verisi AES ile şifreli gelir;
 * diğer mesaj tiplerinin verisi her zaman düzdür.
 */
public final class Oturum implements Runnable, Alici {

    private final int id;
    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final Yonlendirici yonlendirici;
    private final MesajSifreleyici sifreleyici;
    private final DosyaAlici dosyaAlici;

    private volatile Kanal kanal;               // güvensizde HELLO ile, güvenlide anahtar kurulunca dolar
    private AnahtarKurulumu kurulum;            // sadece güvenli modda, anahtar değişimi sürerken
    private String kimlik;                      // sunucunun atadığı "istemci-1" / "istemci-2"
    private String karsiKimlik;                 // karşı yuvanın kimliği (karşıdaki bağlı olmasa da belli)
    private boolean bitti;                      // istemci DISCONNECT gönderdi
    private boolean elSikismaSuruyor = true;    // bitene kadar okuma zaman aşımı açık
    private Alici dosyaHedefi;                  // FILE_META'nın gittiği alıcı, aktarım boyunca sabit

    public Oturum(int id, Socket socket, Yonlendirici yonlendirici,
                  MesajSifreleyici sifreleyici, OturumAyarlari ayarlar) throws IOException {
        this.id = id;
        this.socket = socket;
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        this.yonlendirici = yonlendirici;
        this.sifreleyici = sifreleyici;
        this.dosyaAlici = new DosyaAlici(ayarlar.kayitKlasoru(), id, ayarlar.azamiDosyaBoyutu());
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

    /**
     * Sunucu doluysa: istemciye ERROR gönderir, istemcinin kapanmasını kısa süre bekleyip
     * bağlantıyı kapatır. Bekleme sunucu döngüsünü tutmasın diye ayrı thread'de çağrılmalı.
     * (Hemen kapatsaydık, okunmamış HELLO yüzünden bağlantı sıfırlanıp ERROR kaybolabilirdi.)
     */
    public void reddet(String sebep) {
        System.out.println("[!] Bağlantı " + id + " reddedildi: " + sebep);
        hataGonder(sebep);
        try {
            socket.shutdownOutput();
            socket.setSoTimeout(2000);
            while (in.read() != -1) {
                // istemcinin kapanmasını (ya da gönderdiklerini) boşalt
            }
        } catch (IOException ignored) {
            // zaman aşımı ya da istemci zaten kapattı
        } finally {
            kapat();
        }
    }

    @Override
    public boolean hazirMi() {
        return kanal != null;
    }

    @Override
    public void gonderDuz(MessageType tip, byte[] duzVeri) throws GeneralSecurityException, IOException {
        try {
            gonder(tip, kanal.sifrele(duzVeri));
        } catch (IOException e) {
            kapat(); // bozuk bağlantıyı kapat; okuma thread'i temizliği yapar
            throw e;
        }
    }

    private synchronized void gonder(MessageType tip, byte[] veri) throws IOException {
        Cerceve.yaz(out, tip, veri);
    }

    /** En iyi çaba: hata bildirimi gönderilemezse bağlantı zaten kopuktur. */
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

    /** Log satırlarında kullanılan ad. */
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
            // istemci bağlantıyı kapattı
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
            yonlendirici.cikar(this);
            dosyaAlici.close();
            kapat();
            System.out.println("[-] " + etiket() + " ayrıldı");
        }
    }

    /** HELLO ve (güvenliyse) anahtar kurulumu bitince boşta bekleme normal olduğundan zaman aşımı kalkar. */
    private void elSikismaZamanAsiminiKapat() throws IOException {
        if (elSikismaSuruyor && kanal != null) {
            socket.setSoTimeout(0);
            elSikismaSuruyor = false;
        }
    }

    private void isle(Cerceve.Mesaj m)
            throws IOException, GeneralSecurityException, ProtokolHatasi, DosyaHatasi {
        switch (m.tip()) {
            case HELLO -> hello(m.veri());
            case KEX_PAYLOAD -> anahtarTamamla(m.veri());
            case TEXT_MSG -> metin(coz(m.veri()));
            case FILE_META -> dosyaBasla(coz(m.veri()));
            case FILE_CHUNK -> dosyaParca(coz(m.veri()));
            case FILE_END -> {
                coz(m.veri());
                dosyaBitir();
            }
            case DISCONNECT -> bitti = true;
            default -> throw new ProtokolHatasi("Beklenmeyen mesaj tipi: " + m.tip());
        }
    }

    private byte[] coz(byte[] veri) throws ProtokolHatasi, GeneralSecurityException {
        Kanal k = kanal;
        if (k == null) {
            throw new ProtokolHatasi("Önce HELLO ve anahtar kurulumu tamamlanmalı");
        }
        return k.coz(veri);
    }

    private void hello(byte[] veri) throws IOException, ProtokolHatasi, GeneralSecurityException {
        if (kanal != null || kurulum != null) {
            throw new ProtokolHatasi("HELLO tekrar gönderilemez");
        }
        HelloMesaji hello = HelloMesaji.coz(veri);
        System.out.println("[" + etiket() + "] HELLO: mod="
                + (hello.guvenli() ? "güvenli (" + hello.yontem() + ")" : "güvensiz"));

        // İstemci önce SERVER_HELLO bekliyor, KEX_INIT'ten önce gönderilmeli.
        // İstemciye kendi kimliği ve karşı istemcinin kimliği bildirilir.
        gonder(MessageType.SERVER_HELLO,
                ("SERVER=OK;ID=" + kimlik + ";TARGET=" + karsiKimlik).getBytes(StandardCharsets.UTF_8));
        if (!hello.guvenli()) {
            kanal = Kanal.duz();
            return;
        }
        kurulum = new AnahtarKurulumu(hello.yontem());
        gonder(MessageType.KEX_INIT, kurulum.baslat());
    }

    private void anahtarTamamla(byte[] istemciMesaji)
            throws IOException, ProtokolHatasi, GeneralSecurityException {
        if (kurulum == null || kanal != null) {
            throw new ProtokolHatasi("Beklenmeyen KEX_PAYLOAD");
        }
        AnahtarKurulumu.Sonuc sonuc = kurulum.tamamla(istemciMesaji);
        AnahtarKurulumu.Olcum o = sonuc.olcum();
        System.out.printf("[%s] %s: üretim %.2f ms (%d bayt), tamamlama %.2f ms (%d bayt)%n",
                etiket(), o.yontem(), o.uretimMs(), o.sunucuMesajiBayt(),
                o.tamamlamaMs(), o.istemciMesajiBayt());
        kurulum = null;
        gonder(MessageType.ACK, new byte[0]);             // önce ACK...
        kanal = Kanal.aes(sifreleyici, sonuc.anahtar());  // ...sonra kanal açılır
    }

    private void metin(byte[] duz) {
        System.out.println("[" + etiket() + "] metin: " + new String(duz, StandardCharsets.UTF_8));
        if (!yonlendirici.digerineIlet(this, MessageType.TEXT_MSG, duz)) {
            karsiYokBildir();
        }
    }

    private void dosyaBasla(byte[] adBaytlari) throws IOException, DosyaHatasi {
        String ad = dosyaAlici.basla(adBaytlari);
        System.out.println("[" + etiket() + "] dosya geliyor: " + ad);

        // Alıcı burada sabitlenir: aktarım sırasında karşıya başka biri bağlansa bile parçalar ona gitmez.
        Alici karsi = yonlendirici.karsisi(this);
        if (yonlendirici.ilet(karsi, MessageType.FILE_META, ad.getBytes(StandardCharsets.UTF_8))) {
            dosyaHedefi = karsi;
        } else {
            dosyaHedefi = null;
            karsiYokBildir();
            System.out.println("[" + etiket() + "] dosya sadece sunucuya kaydedilecek.");
        }
    }

    private void dosyaParca(byte[] parca) throws IOException, DosyaHatasi {
        dosyaAlici.yaz(parca);
        dosyayiIlet(MessageType.FILE_CHUNK, parca);
    }

    private void dosyaBitir() throws IOException, DosyaHatasi {
        DosyaAlici.Kayit kayit = dosyaAlici.bitir();
        System.out.println("[" + etiket() + "] dosya kaydedildi: " + kayit.yol() + " (" + kayit.boyut() + " bayt)");
        dosyayiIlet(MessageType.FILE_END, new byte[0]);
        dosyaHedefi = null;
    }

    /** Dosya mesajlarını sadece FILE_META'nın gittiği alıcıya iletir; alıcı ayrıldıysa bir kez bildirir. */
    private void dosyayiIlet(MessageType tip, byte[] veri) {
        Alici hedef = dosyaHedefi;
        if (hedef == null) {
            return;
        }
        if (!yonlendirici.ilet(hedef, tip, veri)) {
            dosyaHedefi = null;
            System.out.println("[" + etiket() + "] karşı istemci aktarım sırasında ayrıldı.");
            hataGonder("Karşı istemci aktarım sırasında ayrıldı; dosya sadece sunucuya kaydedildi");
        }
    }

    private void karsiYokBildir() {
        System.out.println("[!] Karşı istemci bağlı değil ya da hazır değil.");
        hataGonder("Karşı istemci bağlı değil ya da hazır değil");
    }
}