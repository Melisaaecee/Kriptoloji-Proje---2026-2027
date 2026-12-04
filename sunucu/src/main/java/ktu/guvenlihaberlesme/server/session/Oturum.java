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
import ktu.guvenlihaberlesme.crypto.kex.KexMethod;
import ktu.guvenlihaberlesme.protocol.Cerceve;
import ktu.guvenlihaberlesme.server.file.DosyaAlici;
import ktu.guvenlihaberlesme.server.routing.Alici;
import ktu.guvenlihaberlesme.server.routing.Yonlendirici;

/** Tek istemcinin bağlantısı: mesajları okur, tipine göre ilgili parçaya dağıtır. */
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

    @Override
    public boolean hazirMi() {
        return kanal != null;
    }

    @Override
    public void gonderDuz(byte tip, byte[] duzVeri) throws GeneralSecurityException {
        gonder(tip, kanal.sifrele(duzVeri));
    }

    private synchronized void gonder(byte tip, byte[] veri) {
        try {
            Cerceve.yaz(out, tip, veri);
        } catch (IOException e) {
            System.out.println("[" + id + "] gönderilemedi: " + e.getMessage());
        }
    }

    @Override
    public void run() {
        System.out.println("[+] İstemci " + id + " bağlandı: " + socket.getRemoteSocketAddress());
        try {
            while (true) {
                isle(Cerceve.oku(in));
            }
        } catch (IOException e) {
            // bağlantı koptu
        } catch (GeneralSecurityException | RuntimeException e) {
            System.out.println("[" + id + "] hata: " + e);
        } finally {
            yonlendirici.cikar(this);
            dosyaAlici.close();
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            System.out.println("[-] İstemci " + id + " ayrıldı");
        }
    }

    private void isle(Cerceve.Mesaj m) throws IOException, GeneralSecurityException {
        switch (m.tip()) {
            case Cerceve.HELLO -> hello(m.veri());
            case Cerceve.KEY_EXCHANGE -> anahtarTamamla(m.veri());
            case Cerceve.TEXT -> metin(coz(m.veri()));
            case Cerceve.FILE_START -> dosyaBasla(coz(m.veri()));
            case Cerceve.FILE_CHUNK -> dosyaParca(coz(m.veri()));
            case Cerceve.FILE_END -> {
                coz(m.veri());
                dosyaBitir();
            }
            default -> System.out.println("[" + id + "] bilinmeyen tip: " + m.tip());
        }
    }

    private byte[] coz(byte[] veri) throws IOException, GeneralSecurityException {
        if (kanal == null) {
            throw new IOException("Önce HELLO ve anahtar kurulumu gerekli");
        }
        return kanal.coz(veri);
    }

    private void hello(byte[] veri) throws IOException, GeneralSecurityException {
        if (kanal != null || kurulum != null) {
            throw new IOException("HELLO tekrar gönderilemez");
        }
        if (veri.length < 2 || veri[1] < 0 || veri[1] >= KexMethod.values().length) {
            throw new IOException("Geçersiz HELLO");
        }
        boolean guvenli = veri[0] == 1;
        System.out.println("[" + id + "] HELLO: mod=" + (guvenli ? "güvenli" : "güvensiz"));
        if (!guvenli) {
            kanal = Kanal.duz();
            return;
        }
        kurulum = new AnahtarKurulumu(KexMethod.values()[veri[1]]);
        gonder(Cerceve.KEY_EXCHANGE, kurulum.baslat());
    }

    private void anahtarTamamla(byte[] istemciMesaji) throws IOException, GeneralSecurityException {
        if (kurulum == null || kanal != null) {
            throw new IOException("Beklenmeyen KEY_EXCHANGE");
        }
        AnahtarKurulumu.Sonuc sonuc = kurulum.tamamla(istemciMesaji);
        AnahtarKurulumu.Olcum o = sonuc.olcum();
        System.out.printf("[%d] %s: üretim %.2f ms (%d bayt), tamamlama %.2f ms (%d bayt)%n",
                id, o.yontem(), o.uretimMs(), o.sunucuMesajiBayt(),
                o.tamamlamaMs(), o.istemciMesajiBayt());
        kurulum = null;
        gonder(Cerceve.ACK, new byte[0]);                 // önce ACK...
        kanal = Kanal.aes(sifreleyici, sonuc.anahtar());  // ...sonra kanal açılır
    }

    private void metin(byte[] duz) {
        System.out.println("[" + id + "] metin: " + new String(duz, StandardCharsets.UTF_8));
        if (!yonlendirici.digerlerineIlet(this, Cerceve.TEXT, duz)) {
            System.out.println("[!] Hazır başka istemci yok, mesaj iletilemedi.");
        }
    }

    private void dosyaBasla(byte[] adBaytlari) throws IOException {
        String ad = dosyaAlici.basla(adBaytlari);
        System.out.println("[" + id + "] dosya geliyor: " + ad);
        if (!yonlendirici.digerlerineIlet(this, Cerceve.FILE_START, ad.getBytes(StandardCharsets.UTF_8))) {
            System.out.println("[!] Hazır başka istemci yok, dosya sadece sunucuya kaydedilecek.");
        }
    }

    private void dosyaParca(byte[] parca) throws IOException {
        dosyaAlici.yaz(parca);
        yonlendirici.digerlerineIlet(this, Cerceve.FILE_CHUNK, parca);
    }

    private void dosyaBitir() throws IOException {
        DosyaAlici.Kayit kayit = dosyaAlici.bitir();
        System.out.println("[" + id + "] dosya kaydedildi: " + kayit.yol() + " (" + kayit.boyut() + " bayt)");
        yonlendirici.digerlerineIlet(this, Cerceve.FILE_END, new byte[0]);
    }
}
