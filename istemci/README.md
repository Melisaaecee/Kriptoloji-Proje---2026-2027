# G├╝venli Haberle┼şme Sistemi ÔÇô ─░stemci Mod├╝l├╝

## 1. Genel Bak─▒┼ş

Bu mod├╝l, G├╝venli Haberle┼şme Sistemi'nin kullan─▒c─▒yla etkile┼şim kuran istemci taraf─▒n─▒ i├ğerir.

─░stemci uygulamas─▒, sunucuya TCP ba─şlant─▒s─▒ kurarak ba┼şka bir istemciyle metin mesaj─▒ ve PDF dosyas─▒ al─▒┼şveri┼şi yap─▒lmas─▒n─▒ sa─şlar. ─░stemciler do─şrudan birbirleriyle haberle┼şmez; t├╝m ileti┼şim sunucu ├╝zerinden ger├ğekle┼ştirilir.

Uygulama iki haberle┼şme modunu destekler:

- **G├£VENL─░:** Veriler AES-128 ile ┼şifrelenerek iletilir.
- **G├£VENS─░Z:** Veriler ┼şifrelenmeden iletilir.

## 2. Kullan─▒lan Teknolojiler

- Java 17
- Apache Maven
- TCP Socket
- AES-128
- RSA-2048
- DH-2048
- ECDH-P256
- ML-KEM-768
- ML-DSA-65
- SHA-256

## 3. Dosya ve Paket Yap─▒s─▒

```text
istemci/
Ôö£ÔöÇÔöÇ src/
Ôöé   Ôö£ÔöÇÔöÇ main/
Ôöé   Ôöé   ÔööÔöÇÔöÇ java/
Ôöé   Ôöé       ÔööÔöÇÔöÇ ktu/
Ôöé   Ôöé           ÔööÔöÇÔöÇ guvenlihaberlesme/
Ôöé   Ôöé               ÔööÔöÇÔöÇ client/
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ Istemci.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ ClientConfig.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ ClientConnection.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ MesajYonetici.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ DosyaYonetici.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ AktarimProtokolu.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ GuvenliOturumKurucu.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ KonsolYonetici.java
Ôöé   Ôöé                   Ôö£ÔöÇÔöÇ KonsolGirdiYonetici.java
Ôöé   Ôöé                   ÔööÔöÇÔöÇ KonsolCiktiYonetici.java
Ôöé   ÔööÔöÇÔöÇ test/
Ôöé       ÔööÔöÇÔöÇ java/
Ôö£ÔöÇÔöÇ pom.xml
ÔööÔöÇÔöÇ README.md
```

### S─▒n─▒flar─▒n G├Ârevleri

| S─▒n─▒f | G├Ârevi |
|---|---|
| `Istemci` | ─░stemci uygulamas─▒n─▒n ba┼şlang─▒├ğ noktas─▒d─▒r. Ba─şlant─▒, mesaj ve dosya i┼şlemlerini koordine eder. |
| `ClientConfig` | ─░stemci ba─şlant─▒ ve ├ğal─▒┼şma ayarlar─▒n─▒ y├Ânetir. |
| `ClientConnection` | Sunucu ile TCP ba─şlant─▒s─▒n─▒ ve mesaj al─▒┼şveri┼şini y├Ânetir. |
| `MesajYonetici` | Mesajlar─▒n AES ile ┼şifrelenmesi ve ├ğ├Âz├╝lmesi i┼şlemlerini ger├ğekle┼ştirir. |
| `DosyaYonetici` | PDF g├Ânderme, alma, dosya par├ğalar─▒n─▒ i┼şleme ve b├╝t├╝nl├╝k kontrol├╝n├╝ y├Ânetir. |
| `AktarimProtokolu` | PDF aktar─▒m─▒na ait metadata ve onay mesajlar─▒n─▒n serile┼ştirilmesini ve ayr─▒┼şt─▒r─▒lmas─▒n─▒ sa─şlar. |
| `GuvenliOturumKurucu` | G├╝venli oturumun anahtar de─şi┼şimi ve sunucu kimlik do─şrulama a┼şamalar─▒n─▒ y├╝r├╝t├╝r. |
| `KonsolYonetici` | Kullan─▒c─▒ men├╝s├╝n├╝ ve uygulama ak─▒┼ş─▒n─▒ y├Ânetir. |
| `KonsolGirdiYonetici` | Kullan─▒c─▒ girdilerini ve bekleyen konsol olaylar─▒n─▒ y├Ânetir. |
| `KonsolCiktiYonetici` | Kullan─▒c─▒ya g├Âsterilecek mesajlar─▒ ve i┼şlem sonu├ğlar─▒n─▒ d├╝zenler. |

## 4. Haberle┼şme Modlar─▒

### G├£VENL─░ Mod

G├╝venli haberle┼şme se├ğildi─şinde:

1. Sunucu ile g├╝venli oturum kurulumu ba┼şlat─▒l─▒r.
2. ─░stemci sunucunun ML-DSA-65 kimli─şini do─şrular.
3. AES-128 anahtar─▒ se├ğilen anahtar de─şi┼şim y├Ântemiyle olu┼şturulur.
4. Mesaj ve dosya verileri AES-128 kullan─▒larak ┼şifrelenir.
5. ┼Şifreli veriler sunucuya g├Ânderilir.

Desteklenen anahtar de─şi┼şim y├Ântemleri:

| Y├Ântem | A├ğ─▒klama |
|---|---|
| RSA-2048 | RSA tabanl─▒ anahtar aktar─▒m─▒ |
| DH-2048 | Diffie-Hellman anahtar de─şi┼şimi |
| ECDH-P256 | Eliptik e─şri tabanl─▒ anahtar de─şi┼şimi |
| ML-KEM-768 | Kuantum sonras─▒ anahtar kaps├╝lleme |

### G├£VENS─░Z Mod

Bu modda mesaj ve dosya verileri AES ile ┼şifrelenmeden g├Ânderilir. G├╝venli oturum kurulumu ve anahtar de─şi┼şimi ger├ğekle┼ştirilmez.

## 5. Metin Mesaj─▒ G├Ânderimi

─░stemci, kullan─▒c─▒dan al─▒nan metin mesaj─▒n─▒ se├ğilen haberle┼şme moduna g├Âre i┼şler.

- G├£VENL─░ modda mesaj AES-128 ile ┼şifrelenir.
- G├£VENS─░Z modda mesaj do─şrudan g├Ânderilir.
- Sunucu mesaj─▒ hedef istemciye iletir.
- Al─▒c─▒ istemci, g├╝venli modda gelen mesaj─▒ AES-128 ile ├ğ├Âzer.

## 6. PDF Dosya G├Ânderimi

─░stemci PDF dosyalar─▒n─▒ par├ğalar h├ólinde g├Ânderir.

Dosya aktar─▒m─▒nda kullan─▒lan mesaj t├╝rleri:

- `FILE_META`: Dosya bilgilerini ve aktar─▒m kimli─şini ta┼ş─▒r.
- `FILE_CHUNK`: Dosyan─▒n par├ğalar─▒n─▒ ta┼ş─▒r.
- `FILE_END`: Dosya aktar─▒m─▒n─▒n tamamland─▒─ş─▒n─▒ ve b├╝t├╝nl├╝k bilgilerini bildirir.
- `ACK`: Dosyan─▒n al─▒c─▒ taraf─▒ndan do─şrulanmas─▒na ili┼şkin onay bilgisini ta┼ş─▒r.

Dosya aktar─▒m─▒nda:

- Par├ğa boyutu 64 KiB olarak belirlenmi┼ştir.
- Dosyan─▒n boyutu takip edilir.
- SHA-256 ├Âzeti hesaplan─▒r.
- Al─▒c─▒ tarafta dosya boyutu ve SHA-256 ├Âzeti kar┼ş─▒la┼şt─▒r─▒l─▒r.
- Al─▒nan PDF dosyalar─▒ `alinan/` klas├Âr├╝ne kaydedilir.

Her dosya aktar─▒m─▒ i├ğin UUID tabanl─▒ benzersiz bir aktar─▒m kimli─şi kullan─▒l─▒r. B├Âylece farkl─▒ dosya aktar─▒mlar─▒na ait onay mesajlar─▒n─▒n birbirinden ayr─▒lmas─▒ sa─şlan─▒r.

**Not:** ACK mesajlar─▒n─▒n sunucu ├╝zerinden do─şru g├Ândericiye y├Ânlendirilmesi, sunucu taraf─▒ndaki aktar─▒m rotas─▒ deste─şinin de tamamlanmas─▒n─▒ gerektirir.

## 7. Kurulum

Proje ana dizininden a┼şa─ş─▒daki komutla istemci mod├╝l├╝n├╝n ba─ş─▒ml─▒l─▒klar─▒yla birlikte derlemesini ger├ğekle┼ştirin:

```powershell
.\mvnw.cmd -pl istemci -am clean package
```

## 8. Uygulamay─▒ ├çal─▒┼şt─▒rma

─░lk olarak sunucunun ├ğal─▒┼ş─▒r durumda olmas─▒ gerekir.

Ard─▒ndan proje ana dizininde istemciyi ├ğal─▒┼şt─▒r─▒n:

```powershell
.\mvnw.cmd -f istemci\pom.xml exec:java "-Dexec.mainClass=ktu.guvenlihaberlesme.client.Istemci"
```

─░kinci istemci i├ğin ayr─▒ bir terminal a├ğarak ayn─▒ komutu tekrar ├ğal─▒┼şt─▒r─▒n.

─░ki istemci de sunucuya ba─şland─▒ktan sonra metin mesaj─▒ veya PDF g├Ânderimi ger├ğekle┼ştirilebilir.

## 9. Testler

─░stemci mod├╝l├╝nde a┼şa─ş─▒daki senaryolar─▒n test edilmesi hedeflenmektedir:

- G├╝venli ve g├╝vensiz modda metin mesaj─▒ g├Ânderimi
- G├╝venli ve g├╝vensiz modda PDF aktar─▒m─▒
- Farkl─▒ anahtar de─şi┼şim y├Ântemleriyle g├╝venli oturum kurulmas─▒
- PDF dosya boyutu ve SHA-256 b├╝t├╝nl├╝k kontrol├╝
- Birden fazla PDF aktar─▒m─▒n─▒n birbirinden ayr─▒lmas─▒
- Al─▒c─▒ onaylar─▒n─▒n do─şru aktar─▒m kimli─şiyle e┼şle┼ştirilmesi
- Hatal─▒ veya eksik dosya aktar─▒m─▒n─▒n y├Ânetilmesi

## 10. Mod├╝l Bilgileri

- **Mod├╝l ad─▒:** `istemci`
- **Group ID:** `ktu.guvenlihaberlesme`
- **Artifact ID:** `istemci`
- **Java s├╝r├╝m├╝:** 17
- **Build arac─▒:** Maven
