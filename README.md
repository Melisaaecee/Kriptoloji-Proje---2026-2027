# GÃ¼venli HaberleÅŸme Projesi

**Karadeniz Teknik Ãœniversitesi**
Of Teknoloji FakÃ¼ltesi, YazÄ±lÄ±m MÃ¼hendisliÄŸi BÃ¶lÃ¼mÃ¼
**Bilgi GÃ¼venliÄŸi ve Kriptoloji â€” Dr. Hakan AYDIN**

## Proje HakkÄ±nda

Bu proje, bir sunucu ve iki istemciden oluÅŸan gÃ¼venli haberleÅŸme uygulamasÄ±dÄ±r. Ä°stemciler birbirleriyle doÄŸrudan baÄŸlantÄ± kurmaz. Metin mesajlarÄ± ve PDF dosyalarÄ± Ã¶nce sunucuya gÃ¶nderilir. Sunucu, aldÄ±ÄŸÄ± veriyi iÅŸler ve hedef istemciye iletir.

Uygulama Java 17 ve Maven kullanÄ±larak geliÅŸtirilmiÅŸtir. Projenin temel amacÄ±, farklÄ± anahtar deÄŸiÅŸim yÃ¶ntemlerini kullanarak istemci-sunucu arasÄ±nda gÃ¼venli iletiÅŸim kurmak, kÃ¼tÃ¼phanesiz AES-128 uygulamasÄ±nÄ± gerÃ§ekleÅŸtirmek ve gÃ¼venli/gÃ¼vensiz haberleÅŸme arasÄ±ndaki farkÄ± incelemektir.

## Ã–zellikler

- Bir sunucu ve iki istemci arasÄ±nda haberleÅŸme.
- Ä°stemciler arasÄ±nda doÄŸrudan baÄŸlantÄ± olmadan sunucu Ã¼zerinden mesaj yÃ¶nlendirme.
- Klavyeden metin mesajÄ± gÃ¶nderme.
- Dosya seÃ§erek PDF gÃ¶nderme ve alma.
- GÃ¼venli ve gÃ¼vensiz haberleÅŸme modlarÄ±.
- AES-128 ile mesaj ve dosya parÃ§alarÄ±nÄ±n ÅŸifrelenmesi.
- DÃ¶rt farklÄ± anahtar deÄŸiÅŸim yÃ¶ntemi.
- ML-DSA-65 ile sunucu kimliÄŸinin doÄŸrulanmasÄ±.
- Anahtar Ã¼retme sÃ¼resi, anahtar deÄŸiÅŸim sÃ¼resi ve anahtar deÄŸiÅŸimi sÄ±rasÄ±nda aktarÄ±lan veri boyutunun Ã¶lÃ§Ã¼lmesi.
- Manuel AES-128 uygulamasÄ±nÄ±n JDK AES uygulamasÄ±yla karÅŸÄ±laÅŸtÄ±rÄ±lmasÄ±.
- Wireshark ile aÄŸ trafiÄŸinin incelenmesi.

## HaberleÅŸme ModlarÄ±

### GÃ¼vensiz Mod

GÃ¼vensiz modda mesaj ve dosya iÃ§erikleri ÅŸifrelenmeden sunucuya gÃ¶nderilir. Sunucu, aldÄ±ÄŸÄ± veriyi hedef istemciye iletir. Bu mod, aÄŸ trafiÄŸinde verilerin aÃ§Ä±k biÃ§imde gÃ¶rÃ¼lebilmesini incelemek amacÄ±yla kullanÄ±lÄ±r.

### GÃ¼venli Mod

GÃ¼venli modda her istemci ile sunucu arasÄ±nda ayrÄ± bir AES-128 oturum anahtarÄ± oluÅŸturulur.

HaberleÅŸme akÄ±ÅŸÄ± ÅŸu ÅŸekildedir:

1. Ä°stemci ile sunucu arasÄ±nda seÃ§ilen yÃ¶ntem kullanÄ±larak AES-128 anahtarÄ± oluÅŸturulur.
2. Ä°stemciden gÃ¶nderilen mesaj veya dosya parÃ§alarÄ± AES-128 ile ÅŸifrelenir.
3. Sunucu gelen veriyi ilgili istemcinin anahtarÄ±yla Ã§Ã¶zer.
4. Sunucu, veriyi hedef istemcinin AES-128 anahtarÄ±yla yeniden ÅŸifreler.
5. ÅifrelenmiÅŸ veri hedef istemciye iletilir.

BÃ¶ylece istemciler arasÄ±nda doÄŸrudan baÄŸlantÄ± kurulmadan gÃ¼venli haberleÅŸme saÄŸlanÄ±r.

## KullanÄ±lan Kriptografik YÃ¶ntemler

### Anahtar DeÄŸiÅŸim YÃ¶ntemleri

AES-128 oturum anahtarÄ±nÄ±n oluÅŸturulmasÄ± ve paylaÅŸÄ±lmasÄ± iÃ§in aÅŸaÄŸÄ±daki yÃ¶ntemler kullanÄ±lÄ±r:

| YÃ¶ntem | AÃ§Ä±klama |
|---|---|
| RSA-2048 | RSA algoritmasÄ±yla anahtar aktarÄ±mÄ± |
| DH-2048 | 2048 bit Diffie-Hellman anahtar deÄŸiÅŸimi |
| ECDH | Eliptik eÄŸri tabanlÄ± anahtar deÄŸiÅŸimi |
| ML-KEM-768 | Kuantum sonrasÄ± gÃ¼venlik saÄŸlayan anahtar kapsÃ¼lleme mekanizmasÄ± (Kyber, FIPS 203) |

Bu yÃ¶ntemler mesaj veya dosya iÃ§eriÄŸini doÄŸrudan ÅŸifrelemek iÃ§in kullanÄ±lmaz. AmaÃ§larÄ±, AES-128 oturum anahtarÄ±nÄ±n taraflar arasÄ±nda gÃ¼venli biÃ§imde oluÅŸturulmasÄ±nÄ± saÄŸlamaktÄ±r.

### Sunucu Kimlik DoÄŸrulamasÄ±

Sunucunun anahtar deÄŸiÅŸimi sÃ¼recindeki kimliÄŸini doÄŸrulamak iÃ§in ML-DSA-65 (Dilithium, FIPS 204) dijital imza algoritmasÄ± kullanÄ±lÄ±r.

Sunucu, anahtar deÄŸiÅŸimi mesajÄ±nÄ± imzalar. Ä°stemci ise sunucunun aÃ§Ä±k anahtarÄ±nÄ± kullanarak imzayÄ± doÄŸrular. Bu mekanizma, sahte sunucu ve ortadaki adam saldÄ±rÄ±sÄ± riskini azaltmayÄ± amaÃ§lar.

### AES-128

Proje kapsamÄ±nda AES-128 blok ÅŸifresi harici bir kriptografi kÃ¼tÃ¼phanesi kullanÄ±lmadan uygulanmÄ±ÅŸtÄ±r.

Manuel uygulamada AES algoritmasÄ±nÄ±n temel bileÅŸenleri kullanÄ±lÄ±r:

- SubBytes ve S-box dÃ¶nÃ¼ÅŸÃ¼mÃ¼
- ShiftRows permÃ¼tasyonu
- MixColumns dÃ¶nÃ¼ÅŸÃ¼mÃ¼
- AddRoundKey iÅŸlemi
- Anahtar geniÅŸletme (Key Expansion)

Manuel AES-128 uygulamasÄ±nÄ±n Ã§Ä±ktÄ±larÄ±, JDK tarafÄ±ndan saÄŸlanan AES uygulamasÄ±nÄ±n Ã§Ä±ktÄ±larÄ±yla karÅŸÄ±laÅŸtÄ±rÄ±lÄ±r.

## Performans Ã–lÃ§Ã¼mleri

DÃ¶rt anahtar deÄŸiÅŸim yÃ¶ntemi iÃ§in aÅŸaÄŸÄ±daki deÄŸerler Ã¶lÃ§Ã¼lÃ¼r:

- **Anahtar Ã¼retme sÃ¼resi:** Anahtar Ã§iftinin veya gerekli kriptografik anahtar malzemesinin oluÅŸturulma sÃ¼resi.
- **Anahtar deÄŸiÅŸim sÃ¼resi:** Taraflar arasÄ±nda anahtar deÄŸiÅŸimi iÅŸleminin tamamlanma sÃ¼resi.
- **Anahtar deÄŸiÅŸim boyutu:** Anahtar deÄŸiÅŸimi sÄ±rasÄ±nda aÄŸ Ã¼zerinden aktarÄ±lan veri miktarÄ±.

Her yÃ¶ntem iÃ§in 10 Ã¶lÃ§Ã¼m alÄ±nÄ±r ve sonuÃ§larÄ±n ortalamasÄ± karÅŸÄ±laÅŸtÄ±rma tablosunda gÃ¶sterilir.

## Wireshark ile AÄŸ TrafiÄŸi Analizi

GÃ¼venli ve gÃ¼vensiz haberleÅŸme sÄ±rasÄ±nda oluÅŸan aÄŸ trafiÄŸi Wireshark kullanÄ±larak incelenir.

- GÃ¼vensiz modda mesaj iÃ§eriklerinin aÃ§Ä±k biÃ§imde gÃ¶rÃ¼lebildiÄŸi gÃ¶zlemlenir.
- GÃ¼venli modda uygulama verilerinin ÅŸifreli olarak aktarÄ±ldÄ±ÄŸÄ± incelenir.
- Sunucu ve istemci tarafÄ±nda aÄŸ kayÄ±tlarÄ± alÄ±nÄ±r.
- Her iki mod iÃ§in `.pcapng` formatÄ±nda kayÄ±tlar tutulur.

## Proje YapÄ±sÄ±

Proje, Maven Ã§ok modÃ¼llÃ¼ yapÄ±sÄ± kullanÄ±larak Ã¼Ã§ ana modÃ¼le ayrÄ±lmÄ±ÅŸtÄ±r:

```text
proje/
â”œâ”€â”€ pom.xml
â”œâ”€â”€ mvnw
â”œâ”€â”€ mvnw.cmd
â”œâ”€â”€ README.md
â”‚
â”œâ”€â”€ istemci/
â”‚   â”œâ”€â”€ pom.xml
â”‚   â””â”€â”€ src/
â”‚       â””â”€â”€ main/java/ktu/guvenlihaberlesme/client/
â”‚
â”œâ”€â”€ sunucu/
â”‚   â”œâ”€â”€ pom.xml
â”‚   â””â”€â”€ src/
â”‚       â””â”€â”€ main/java/ktu/guvenlihaberlesme/server/
â”‚
â”œâ”€â”€ kutuphane/
â”‚   â”œâ”€â”€ pom.xml
â”‚   â””â”€â”€ src/
â”‚       â”œâ”€â”€ main/java/ktu/guvenlihaberlesme/
â”‚       â”‚   â”œâ”€â”€ protocol/
â”‚       â”‚   â””â”€â”€ crypto/
â”‚       â”‚       â”œâ”€â”€ aes/
â”‚       â”‚       â”œâ”€â”€ kex/
â”‚       â”‚       â””â”€â”€ sig/
â”‚       â””â”€â”€ test/java/
â”‚
â”œâ”€â”€ kimlik/
â”‚   â””â”€â”€ sunucu-mldsa.pub
â”‚
â”œâ”€â”€ olcum/
â”‚   â””â”€â”€ kex.csv
â”‚
â””â”€â”€ rapor/
    â””â”€â”€ kutuphane-bolumleri.md
```

### ModÃ¼llerin GÃ¶revleri

| ModÃ¼l / KlasÃ¶r | GÃ¶revi |
|---|---|
| `istemci` | Sunucuya baÄŸlanma, metin ve PDF gÃ¶nderme, gÃ¼venli/gÃ¼vensiz mod yÃ¶netimi |
| `sunucu` | Ä°stemci baÄŸlantÄ±larÄ±nÄ± yÃ¶netme, mesajlarÄ± yÃ¶nlendirme, verileri Ã§Ã¶zme ve yeniden ÅŸifreleme |
| `kutuphane` | Protokol, AES, anahtar deÄŸiÅŸimi ve dijital imza iÅŸlemleri |
| `kimlik` | Sunucu kimlik doÄŸrulamasÄ±nda kullanÄ±lan aÃ§Ä±k anahtar |
| `olcum` | Kriptografik performans Ã¶lÃ§Ã¼m kayÄ±tlarÄ± |
| `rapor` | Proje teknik raporlarÄ± |

**Not:** Sunucunun Ã¶zel ML-DSA anahtarÄ± gizli tutulmalÄ±dÄ±r. Ã–zel anahtar Git deposuna eklenmemelidir.

## KullanÄ±lan Teknolojiler

- Java 17
- Apache Maven
- JDK Cryptography API
- Bouncy Castle (`bcprov-jdk18on`)
- Wireshark
- Git ve GitHub

## Kurulum ve Derleme

Projeyi bilgisayarÄ±nÄ±za klonladÄ±ktan sonra proje ana dizinine geÃ§in.

TÃ¼m modÃ¼lleri temizleyip derlemek ve testleri Ã§alÄ±ÅŸtÄ±rmak iÃ§in:

```bash
./mvnw clean package
```

Windows PowerShell Ã¼zerinde:

```powershell
.\mvnw.cmd clean package
```

Bu komut, kÃ¼tÃ¼phane, sunucu ve istemci modÃ¼llerini birlikte derler ve mevcut testleri Ã§alÄ±ÅŸtÄ±rÄ±r.

## Ã‡alÄ±ÅŸtÄ±rma

Uygulama en az iki bilgisayarda Ã§alÄ±ÅŸtÄ±rÄ±lacak ÅŸekilde tasarlanmÄ±ÅŸtÄ±r:

- Birinci bilgisayar: Sunucu.
- Ä°kinci bilgisayar: Ä°ki istemci.

Sunucu baÅŸlatÄ±ldÄ±ktan sonra istemciler sunucunun IP adresi ve portu Ã¼zerinden baÄŸlantÄ± kurar. Ä°stemci baÅŸlatÄ±lÄ±rken haberleÅŸme modu ve anahtar deÄŸiÅŸim yÃ¶ntemi seÃ§ilir.

GÃ¼venli modda anahtar kurulumu ve sunucu kimlik doÄŸrulamasÄ± tamamlandÄ±ktan sonra metin ve PDF aktarÄ±mÄ± gerÃ§ekleÅŸtirilebilir.


