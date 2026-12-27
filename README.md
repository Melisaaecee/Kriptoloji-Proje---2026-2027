# Güvenli Haberleşme Projesi

**Karadeniz Teknik Üniversitesi**  
Of Teknoloji Fakültesi, Yazılım Mühendisliği Bölümü  
**Bilgi Güvenliği ve Kriptoloji — Dr. Hakan AYDIN**

## Proje Hakkında

Bu proje, bir sunucu ve iki istemciden oluşan güvenli haberleşme uygulamasıdır. İstemciler birbirleriyle doğrudan bağlantı kurmaz. Metin mesajları ve PDF dosyaları sunucu üzerinden iletilir.

Uygulama Java 17 ve Maven kullanılarak geliştirilmiştir. Kullanıcı arayüzü JavaFX ile hazırlanmıştır. Projenin temel amacı; farklı anahtar değişim yöntemlerini kullanarak güvenli iletişim kurmak, manuel AES-128 uygulamasını JDK AES ile karşılaştırmak ve güvenli/güvensiz haberleşme arasındaki farkı incelemektir.

## Özellikler

- Bir sunucu ve iki istemci arasında haberleşme.
- İstemciler arasında doğrudan bağlantı olmadan sunucu üzerinden mesaj yönlendirme.
- JavaFX masaüstü arayüzü.
- Sunucu ve istemci rollerinin arayüz üzerinden seçilmesi.
- Sunucu yönetimi ve istemci bağlantı ekranları.
- Metin mesajı gönderme ve alma.
- PDF dosyası gönderme ve alma.
- Güvenli ve güvensiz haberleşme modları.
- AES-128 ile mesaj ve dosya verilerinin şifrelenmesi.
- Dört farklı anahtar değişim yöntemi.
- ML-DSA-65 ile sunucu kimliğinin doğrulanması.
- Kriptografik performans ölçümleri.
- Manuel AES-128 ve JDK AES uygulamalarının karşılaştırılması.
- Wireshark ile ağ trafiğinin incelenmesi.

## Haberleşme Modları

### Güvensiz Mod

Güvensiz modda mesaj ve dosya içerikleri şifrelenmeden sunucuya gönderilir. Sunucu, aldığı veriyi hedef istemciye iletir. Bu mod, ağ trafiğinde verilerin açık biçimde görülebilmesini incelemek amacıyla kullanılır.

### Güvenli Mod

Güvenli modda her istemci ile sunucu arasında ayrı bir AES-128 oturum anahtarı oluşturulur.

Haberleşme akışı şu şekildedir:

1. İstemci ile sunucu arasında seçilen anahtar değişim yöntemi kullanılarak oturum anahtarı oluşturulur.
2. İstemciden gönderilen mesaj veya dosya verileri şifrelenir.
3. Sunucu gelen veriyi ilgili istemcinin oturum anahtarıyla çözer.
4. Sunucu veriyi hedef istemcinin oturum anahtarıyla yeniden şifreler.
5. Şifrelenmiş veri hedef istemciye iletilir.

Sunucu içeriği açık görür; şifreleme uçtan uca değil, her istemci ile sunucu arasındadır.

Böylece istemciler arasında doğrudan bağlantı kurulmadan sunucu üzerinden güvenli haberleşme gerçekleştirilir.

## Kullanılan Kriptografik Yöntemler

### Anahtar Değişim Yöntemleri

AES-128 oturum anahtarının oluşturulması için aşağıdaki yöntemler desteklenir:

| Yöntem | Açıklama |
|---|---|
| RSA-2048 | RSA algoritmasıyla anahtar aktarımı |
| DH-2048 | 2048 bit Diffie-Hellman anahtar değişimi |
| ECDH-P256 | Eliptik eğri tabanlı anahtar değişimi |
| ML-KEM-768 | Kuantum sonrası anahtar kapsülleme mekanizması (FIPS 203) |

Bu yöntemler mesaj veya dosya içeriğini doğrudan şifrelemek için kullanılmaz. Amaçları, AES-128 oturum anahtarının taraflar arasında güvenli biçimde oluşturulmasını sağlamaktır.

### Sunucu Kimlik Doğrulaması

Sunucunun anahtar değişimi sürecindeki kimliğini doğrulamak için ML-DSA-65 (FIPS 204) dijital imza algoritması kullanılır.

Sunucu, anahtar değişimi mesajını imzalar. İstemci ise sunucunun açık anahtarını kullanarak imzayı doğrular.

### AES-128

Proje kapsamında AES-128 blok şifresi harici bir kriptografi kütüphanesi kullanılmadan uygulanmıştır.

Manuel uygulamada AES algoritmasının temel bileşenleri kullanılır:

- SubBytes ve S-box dönüşümü
- ShiftRows permütasyonu
- MixColumns dönüşümü
- AddRoundKey işlemi
- Anahtar genişletme (Key Expansion)

Manuel AES-128 uygulaması, JDK tarafından sağlanan AES uygulamasıyla karşılaştırılır.

## Performans Ölçümleri

Dört anahtar değişim yöntemi için aşağıdaki değerler ölçülür:

- **Anahtar üretme süresi:** Gerekli kriptografik anahtar malzemesinin oluşturulma süresi.
- **Anahtar değişim süresi:** Anahtar değişimi işleminin tamamlanma süresi.
- **Anahtar değişim boyutu:** Anahtar değişimi sırasında aktarılan veri miktarı.

Her yöntem için 10 ölçüm alınarak sonuçlar karşılaştırılır.

Ölçümleri ve AES karşılaştırmasını çalıştırmak için:

```powershell
.\mvnw.cmd -pl kutuphane compile exec:java
.\mvnw.cmd -pl kutuphane compile exec:java "-Dexec.mainClass=ktu.guvenlihaberlesme.crypto.aes.AesKarsilastirma"
```

### Ölçüm Sonuçları

10 ölçümün ortalaması ([`olcum/kex.csv`](olcum/kex.csv)). İki taraf aynı süreçte çalıştırıldığı için ağ gecikmesi dahil değildir.

| Yöntem | Anahtar üretme (ms) | Anahtar değişimi (ms) | Paket boyutu (bayt) |
|---|---|---|---|
| RSA-2048 | 48,239 | 1,165 | 550 |
| DH-2048 | 0,250 | 0,851 | 1112 |
| ECDH P-256 | 0,412 | 1,920 | 182 |
| ML-KEM-768 | 0,177 | 0,492 | 2272 |

## Wireshark ile Ağ Trafiği Analizi

Güvenli ve güvensiz haberleşme sırasında oluşan ağ trafiği Wireshark kullanılarak incelenir.

[`wireshark/`](wireshark) klasöründe güvensiz mod ve dört güvenli mod için ikişer kayıt vardır (port 5000).

- `bilgisayar1`: sunucu ve istemci 2
- `bilgisayar2`: istemci 1

Güvensiz modda mesajlar ve PDF içeriği okunabilir. Güvenli modlarda mod, kimlik ve durum bilgileri görünür; mesaj ve dosya içerikleri okunamaz.

## Proje Yapısı

Proje, Maven çok modüllü yapısı kullanılarak dört modüle ayrılmıştır:

```text
proje/
├── pom.xml
├── mvnw
├── mvnw.cmd
├── baslat.ps1
├── README.md
│
├── arayuz/
│   ├── pom.xml
│   └── src/main/java/ktu/guvenlihaberlesme/ui/
│
├── istemci/
│   ├── pom.xml
│   └── src/main/java/ktu/guvenlihaberlesme/client/
│
├── sunucu/
│   ├── pom.xml
│   └── src/main/java/ktu/guvenlihaberlesme/server/
│
└── kutuphane/
    ├── pom.xml
    └── src/
        ├── main/java/
        └── test/java/
```

### Modüllerin Görevleri

| Modül | Görevi | Sorumlu |
|---|---|---|
| [`sunucu`](sunucu/README.md) | Bağlantılar, el sıkışma, yönlendirme | İrem Akyolal |
| [`istemci`](istemci/README.md) | Bağlantı, mesaj ve PDF gönderme/alma | Melisa Ece |
| [`kutuphane`](kutuphane/README.md) | Protokol, AES, anahtar değişimi, imza, ölçüm | Mehmet Yılmaz |
| `arayuz` | JavaFX masaüstü arayüzü | Melisa Ece |

## Kullanılan Teknolojiler

- Java 17
- JavaFX 21.0.6
- Apache Maven
- TCP Socket
- JDK Cryptography API
- Bouncy Castle (`bcprov-jdk18on`)
- Wireshark
- Git ve GitHub

## Kurulum ve Derleme

Projeyi bilgisayarınıza klonladıktan sonra proje ana dizinine geçin.

Java 17 (JDK) kurulu olmalıdır. Tüm modülleri derlemek, testleri çalıştırmak ve modülleri yerel Maven deposuna kurmak için:

**Windows PowerShell:**

```powershell
.\mvnw.cmd clean install
```

**Linux / macOS:**

```bash
./mvnw clean install
```

## Sunucu Kimliğinin Hazırlanması

Sunucunun ML-DSA-65 özel anahtarı depoda bulunmaz. İstemci yalnızca koda sabitlenmiş açık anahtara güvendiği için, projeyi yeni bir sunucu bilgisayarında çalıştırmadan önce şu adımlar uygulanmalıdır:

1. Proje ana dizininde yeni kimliği üretin:

   ```powershell
   .\mvnw.cmd -pl kutuphane compile exec:java "-Dexec.mainClass=ktu.guvenlihaberlesme.crypto.sig.ServerIdentityTool" "-Dexec.args=kimlik"
   ```

2. Oluşan `kimlik/sunucu-mldsa.pub` dosyasını `istemci/src/main/resources/ktu/guvenlihaberlesme/client/` klasörüne kopyalayın.
3. Komutun yazdırdığı parmak izini `GuvenliOturumKurucu.java` dosyasındaki `BEKLENEN_PARMAK_IZI` sabitine yazın.
4. Projeyi yeniden derleyin (`.\mvnw.cmd clean install`). Aynı açık anahtar ve parmak izi bütün istemci bilgisayarlarında kullanılmalıdır.

## Uygulamayı Çalıştırma

Proje ana dizininde JavaFX arayüzünü başlatmak için:

```powershell
.\baslat.ps1
```

PowerShell betik çalıştırma ilkesi nedeniyle betik başlatılamazsa mevcut terminal oturumu için izin verin:

```powershell
Set-ExecutionPolicy -Scope Process Bypass
```

Ardından:

```powershell
.\baslat.ps1
```

Arayüzü betik kullanmadan başlatmak için:

```powershell
.\mvnw.cmd -pl arayuz javafx:run
```

### Hangi Bilgisayarda Ne Çalışır?
 
Testlerde iki bilgisayar aynı ağa bağlanmıştır:
 
| Bilgisayar | Çalışan program | Bağlanılan adres |
|---|---|---|
| Bilgisayar 1 (`10.65.110.167`) | Sunucu (port 5000) | |
| Bilgisayar 1 (`10.65.110.167`) | İstemci 2 (ayrı pencere) | `10.65.110.167:5000` |
| Bilgisayar 2 (`10.65.110.236`) | İstemci 1 | `10.65.110.167:5000` |
 
1. Her iki bilgisayarda projeyi derleyin.
2. Bilgisayar 1'de `ipconfig` ile IPv4 adresini öğrenin ve sunucuyu başlatın. Güvenlik duvarında 5000 portuna izin verin.
3. Bilgisayar 2'de istemciyi açıp bu adrese bağlanın. İlk bağlanan istemci `istemci-1` olur.
4. Bilgisayar 1'de ikinci bir pencerede istemciyi açıp aynı adrese bağlanın.
 
IP adresleri ağa göre değişir. Tek bilgisayarda denemek için üç ayrı pencere açıp istemcilerde `127.0.0.1` kullanın.
 
### Uygulama Akışı
 
1. Uygulama açıldığında sunucu veya istemci rolü seçilir.
2. Sunucu rolünde parola ekranı üzerinden sunucu yönetim ekranına geçilir.
3. İstemci rolünde bağlantı bilgileri girilerek sunucuya bağlanılır.
4. İki istemci de bağlandıktan sonra metin mesajı ve PDF aktarımı gerçekleştirilebilir.
5. İstemciler güvenli veya güvensiz haberleşme modunu kullanabilir.
 
## Güvenlik Notu
 
Sunucu kimlik doğrulamasında kullanılan ML-DSA-65 özel anahtarı gizli tutulmalıdır. Özel anahtar dosyaları Git deposuna eklenmemelidir. İstemcilerin sunucuyu doğrulaması için kullanılan açık anahtar paylaşılabilir.
