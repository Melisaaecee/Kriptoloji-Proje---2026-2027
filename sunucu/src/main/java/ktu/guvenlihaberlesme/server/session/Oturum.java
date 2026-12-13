package ktu.guvenlihaberlesme.server.session;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import ktu.guvenlihaberlesme.crypto.aes.MesajSifreleyici;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.protocol.MessageType;
import ktu.guvenlihaberlesme.server.file.DosyaAlici;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;

/**
 * Tek istemcinin bağlantısı: mesajları okur, tipine göre ilgili parçaya dağıtır.
 *
 * <p>Akış: HELLO, SERVER_HELLO ve sadece güvenli modda KEX_INIT, KEX_PAYLOAD, ACK.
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

    private volatile Kanal kanal;     // güvensizde HELLO ile, güvenlide anahtar kurulunca dolar
    private AnahtarKurulumu kurulum;  // sadece güvenli modda, anahtar değişimi sürerken
    private String kimlik;            // sunucunun atadığı "istemci-1" / "istemci-2"
    private boolean bitti;            // istemci DISCONNECT gönderdi

    public Oturum(int id, Socket socket, Yonlendirici yonlendirici,
                  MesajSifreleyici sifreleyici, Path kayitKlasoru) throws IOException {
        this.id = id;
        this.socket = socket;
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        this.yonlendirici = yonlendirici;
        this.sifreleyici = sifreleyici;
        this.dosyaAlici = new DosyaAlici(kayitKlasoru, id);
    }

    public int id() {
        return id;
    }

    /** Yönlendirici kimliği atadıktan sonra, thread başlamadan önce çağrılır. */
    public void kimlikAta(String kimlik) {
        this.kimlik = kimlik;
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
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    @Override
    public boolean hazirMi() {
        return kanal != null;
    }

    @Override
    public void gonderDuz(MessageType tip, byte[] duzVeri) throws GeneralSecurityException {
        gonder(tip, kanal.sifrele(duzVeri));
    }

    private synchronized void gonder(MessageType tip, byte[] veri) {
        try {
            Cerceve.yaz(out, tip, veri);
        } catch (IOException e) {
            System.out.println("[" + etiket() + "] gönderilemedi: " + e.getMessage());
        }
    }

    private void hataGonder(String mesaj) {
        gonder(MessageType.ERROR, mesaj.getBytes(StandardCharsets.UTF_8));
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
            }
        } catch (IOException e) {
            // bağlantı koptu
        } catch (ProtokolHatasi e) {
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
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            System.out.println("[-] " + etiket() + " ayrıldı");
        }
    }

    private void isle(Cerceve.Mesaj m) throws IOException, GeneralSecurityException, ProtokolHatasi {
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

    private void hello(byte[] veri) throws ProtokolHatasi, GeneralSecurityException {
        if (kanal != null || kurulum != null) {
            throw new ProtokolHatasi("HELLO tekrar gönderilemez");
        }
        HelloMesaji hello = HelloMesaji.coz(veri);
        System.out.println("[" + etiket() + "] HELLO: mod="
                + (hello.guvenli() ? "güvenli (" + hello.yontem() + ")" : "güvensiz"));

        // İstemci önce SERVER_HELLO bekliyor, KEX_INIT'ten önce gönderilmeli.
        gonder(MessageType.SERVER_HELLO, ("SERVER=OK;ID=" + kimlik).getBytes(StandardCharsets.UTF_8));
        if (!hello.guvenli()) {
            kanal = Kanal.duz();
            return;
        }
        kurulum = new AnahtarKurulumu(hello.yontem());
        gonder(MessageType.KEX_INIT, kurulum.baslat());
    }

    private void anahtarTamamla(byte[] istemciMesaji) throws ProtokolHatasi, GeneralSecurityException {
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

    private void dosyaBasla(byte[] adBaytlari) throws IOException {
        String ad = dosyaAlici.basla(adBaytlari);
        System.out.println("[" + etiket() + "] dosya geliyor: " + ad);
        if (!yonlendirici.digerineIlet(this, MessageType.FILE_META, ad.getBytes(StandardCharsets.UTF_8))) {
            karsiYokBildir();
            System.out.println("[" + etiket() + "] dosya sadece sunucuya kaydedilecek.");
        }
    }

    private void dosyaParca(byte[] parca) throws IOException {
        dosyaAlici.yaz(parca);
        yonlendirici.digerineIlet(this, MessageType.FILE_CHUNK, parca);
    }

    private void dosyaBitir() throws IOException {
        DosyaAlici.Kayit kayit = dosyaAlici.bitir();
        System.out.println("[" + etiket() + "] dosya kaydedildi: " + kayit.yol() + " (" + kayit.boyut() + " bayt)");
        yonlendirici.digerineIlet(this, MessageType.FILE_END, new byte[0]);
    }

    private void karsiYokBildir() {
        System.out.println("[!] Karsi istemci bağli değil ya da hazir değil.");
        hataGonder("Karşi istemci bağli değil ya da hazir değil");
    }
}