# Güvenli Haberleşme Projesi

**Karadeniz Teknik Üniversitesi**  
Of Teknoloji Fakültesi, Yazılım Mühendisliği Bölümü  
**Bilgi Güvenliği ve Kriptoloji — Dr. Hakan AYDIN**

## Proje Hakkında

Bu proje, bir sunucu ve iki istemciden oluşan güvenli haberleşme uygulamasıdır. İstemciler birbirleriyle doğrudan bağlantı kurmaz. Metin mesajları ve PDF dosyaları önce sunucuya gönderilir. Sunucu, aldığı veriyi işler ve hedef istemciye iletir.

Uygulama Java 17 ve Maven kullanılarak geliştirilmiştir. Projenin temel amacı, farklı anahtar değişim yöntemlerini kullanarak istemci-sunucu arasında güvenli iletişim kurmak, kütüphanesiz AES-128 uygulamasını gerçekleştirmek ve güvenli/güvensiz haberleşme arasındaki farkı incelemektir.

## Özellikler

- Bir sunucu ve iki istemci arasında haberleşme.
- İstemciler arasında doğrudan bağlantı olmadan sunucu üzerinden mesaj yönlendirme.
- Klavyeden metin mesajı gönderme.
- Dosya seçerek PDF gönderme ve alma.
- Güvenli ve güvensiz haberleşme modları.
- AES-128 ile mesaj ve dosya parçalarının şifrelenmesi.
- Dört farklı anahtar değişim yöntemi.
- ML-DSA-65 ile sunucu kimliğinin doğrulanması.
- Anahtar üretme süresi, anahtar değişim süresi ve anahtar değişimi sırasında aktarılan veri boyutunun ölçülmesi.
- Manuel AES-128 uygulamasının JDK AES uygulamasıyla karşılaştırılması.
- Wireshark ile ağ trafiğinin incelenmesi.

## Haberleşme Modları

### Güvensiz Mod

Güvensiz modda mesaj ve dosya içerikleri şifrelenmeden sunucuya gönderilir. Sunucu, aldığı veriyi hedef istemciye iletir. Bu mod, ağ trafiğinde verilerin açık biçimde görülebilmesini incelemek amacıyla kullanılır.

### Güvenli Mod

Güvenli modda her istemci ile sunucu arasında ayrı bir AES-128 oturum anahtarı oluşturulur.

Haberleşme akışı şu şekildedir:

1. İstemci ile sunucu arasında seçilen yöntem kullanılarak AES-128 anahtarı oluşturulur.
2. İstemciden gönderilen mesaj veya dosya parçaları AES-128 ile şifrelenir.
3. Sunucu gelen veriyi ilgili istemcinin anahtarıyla çözer.
4. Sunucu, veriyi hedef istemcinin AES-128 anahtarıyla yeniden şifreler.
5. Şifrelenmiş veri hedef istemciye iletilir.

Böylece istemciler arasında doğrudan bağlantı kurulmadan güvenli haberleşme sağlanır.

## Kullanılan Kriptografik Yöntemler

### Anahtar Değişim Yöntemleri

AES-128 oturum anahtarının oluşturulması ve paylaşılması için aşağıdaki yöntemler kullanılır:

| Yöntem | Açıklama |
|---|---|
| RSA-2048 | RSA algoritmasıyla anahtar aktarımı |
| DH-2048 | 2048 bit Diffie-Hellman anahtar değişimi |
| ECDH | Eliptik eğri tabanlı anahtar değişimi |
| ML-KEM-768 | Kuantum sonrası güvenlik sağlayan anahtar kapsülleme mekanizması (FIPS 203) |

Bu yöntemler mesaj veya dosya içeriğini doğrudan şifrelemek için kullanılmaz. Amaçları, AES-128 oturum anahtarının taraflar arasında güvenli biçimde oluşturulmasını sağlamaktır.

### Sunucu Kimlik Doğrulaması

Sunucunun anahtar değişimi sürecindeki kimliğini doğrulamak için ML-DSA-65 (Dilithium, FIPS 204) dijital imza algoritması kullanılır.

Sunucu, anahtar değişimi mesajını imzalar. İstemci ise sunucunun açık anahtarını kullanarak imzayı doğrular. Bu mekanizma, sahte sunucu ve ortadaki adam saldırısı riskini azaltmayı amaçlar.

### AES-128

Proje kapsamında AES-128 blok şifresi harici bir kriptografi kütüphanesi kullanılmadan uygulanmıştır.

Manuel uygulamada AES algoritmasının temel bileşenleri kullanılır:

- SubBytes ve S-box dönüşümü
- ShiftRows permütasyonu
- MixColumns dönüşümü
- AddRoundKey işlemi
- Anahtar genişletme (Key Expansion)

Manuel AES-128 uygulamasının çıktıları, JDK tarafından sağlanan AES uygulamasının çıktılarıyla karşılaştırılır.

## Performans Ölçümleri

Dört anahtar değişim yöntemi için aşağıdaki değerler ölçülür:

- **Anahtar üretme süresi:** Anahtar çiftinin veya gerekli kriptografik anahtar malzemesinin oluşturulma süresi.
- **Anahtar değişim süresi:** Taraflar arasında anahtar değişimi işleminin tamamlanma süresi.
- **Anahtar değişim boyutu:** Anahtar değişimi sırasında ağ üzerinden aktarılan veri miktarı.

Her yöntem için 10 ölçüm alınır ve sonuçların ortalaması karşılaştırma tablosunda gösterilir.

## Wireshark ile Ağ Trafiği Analizi

Güvenli ve güvensiz haberleşme sırasında oluşan ağ trafiği Wireshark kullanılarak incelenir.

- Güvensiz modda mesaj içeriklerinin açık biçimde görülebildiği gözlemlenir.
- Güvenli modda uygulama verilerinin şifreli olarak aktarıldığı incelenir.
- Sunucu ve istemci tarafında ağ kayıtları alınır.
- Her iki mod için `.pcapng` formatında kayıtlar tutulur.

## Proje Yapısı

Proje, Maven çok modüllü yapısı kullanılarak üç ana modüle ayrılmıştır:

```text
proje/
├── pom.xml
├── mvnw
├── mvnw.cmd
├── README.md
│
├── istemci/
│   ├── pom.xml
│   └── src/
│       └── main/java/ktu/guvenlihaberlesme/client/
│
├── sunucu/
│   ├── pom.xml
│   └── src/
│       └── main/java/ktu/guvenlihaberlesme/server/
│
├── kutuphane/
│   ├── pom.xml
│   └── src/
│       ├── main/java/ktu/guvenlihaberlesme/
│       │   ├── protocol/
│       │   └── crypto/
│       │       ├── aes/
│       │       ├── kex/
│       │       └── sig/
│       └── test/java/
│
├── kimlik/
│   └── sunucu-mldsa.pub
│
├── olcum/
│   └── kex.csv
│
└── rapor/
    └── kutuphane-bolumleri.md
```

### Modüllerin Görevleri

| Modül / Klasör | Görevi |
|---|---|
| `istemci` | Sunucuya bağlanma, metin ve PDF gönderme, güvenli/güvensiz mod yönetimi |
| `sunucu` | İstemci bağlantılarını yönetme, mesajları yönlendirme, verileri çözme ve yeniden şifreleme |
| `kutuphane` | Protokol, AES, anahtar değişimi ve dijital imza işlemleri |
| `kimlik` | Sunucu kimlik doğrulamasında kullanılan açık anahtar |
| `olcum` | Kriptografik performans ölçüm kayıtları |
| `rapor` | Proje teknik raporları |

**Not:** Sunucunun özel ML-DSA anahtarı gizli tutulmalıdır. Özel anahtar Git deposuna eklenmemelidir.

## Kullanılan Teknolojiler

- Java 17
- Apache Maven
- JDK Cryptography API
- Bouncy Castle (`bcprov-jdk18on`)
- Wireshark
- Git ve GitHub

## Kurulum ve Derleme

Projeyi bilgisayarınıza klonladıktan sonra proje ana dizinine geçin.

Tüm modülleri temizleyip derlemek ve testleri çalıştırmak için:

Linux / macOS:

```bash
./mvnw clean package
```

Windows PowerShell:

```powershell
.\mvnw.cmd clean package
```

Bu komut, kütüphane, sunucu ve istemci modüllerini birlikte derler ve mevcut testleri çalıştırır.

## Çalıştırma

Uygulama, bir sunucu ve iki istemci olacak şekilde çalıştırılmak üzere tasarlanmıştır:

- Sunucu: İstemci bağlantılarını kabul eder ve haberleşmeyi yönetir.
- İstemci 1: Sunucuya bağlanır.
- İstemci 2: Sunucuya bağlanır.

Sunucu başlatıldıktan sonra istemciler sunucunun IP adresi ve portu üzerinden bağlantı kurar. İstemci başlatılırken haberleşme modu ve anahtar değişim yöntemi seçilir.

Güvenli modda anahtar kurulumu ve sunucu kimlik doğrulaması tamamlandıktan sonra metin ve PDF aktarımı gerçekleştirilebilir.