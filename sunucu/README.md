# Güvenli Haberleşme Sistemi – Sunucu Modülü

**Sorumlu: İrem Akyolal**

Karadeniz Teknik Üniversitesi  
Of Teknoloji Fakültesi, Yazılım Mühendisliği Bölümü  
Bilgi Güvenliği ve Kriptoloji — Dr. Hakan AYDIN

## 1. Genel Bakış

Bu modül, Güvenli Haberleşme Sistemi'nin sunucu tarafındaki işlemlerini gerçekleştirir.

Sunucu, istemciler arasındaki haberleşmenin merkezi noktasıdır. İstemciler birbirleriyle doğrudan bağlantı kurmaz; metin mesajları ve PDF dosyaları sunucu üzerinden iletilir.

Sunucunun temel görevleri şunlardır:

- TCP bağlantıları üzerinden istemcileri kabul etmek ve bağlantı durumlarını yönetmek.
- Aynı anda en fazla iki istemcinin bağlanmasını sağlamak.
- İstemcilere kimlik atamak ve birbirleriyle eşleştirmek.
- Güvenli oturumların kurulmasını ve anahtar değişimi işlemlerini yönetmek.
- Gelen mesajları ve dosya parçalarını ilgili istemciden almak, işlemek ve hedef istemciye iletmek.
- Dosya aktarım süreçlerini ve ACK onaylarını takip etmek.
- Alınan dosyaların bir kopyasını sunucu tarafında saklamak.
- Güvenli ve güvensiz haberleşme modlarını desteklemek.

Uygulama Java ve Maven kullanılarak geliştirilmiştir. Kriptografik işlemlerde projenin `kutuphane` modülünden yararlanılır. Kullanıcı etkileşimi ise ayrı bir Maven modülü olan `arayuz` içerisindeki JavaFX masaüstü uygulaması üzerinden sağlanır.

## 2. Kullanılan Teknolojiler

- Java 17
- Apache Maven
- TCP Socket
- JDK Cryptography API
- Bouncy Castle (`bcprov-jdk18on`)
- AES-128-CBC
- HMAC-SHA256
- HKDF
- SHA-256
- RSA-2048
- DH-2048
- ECDH-P256
- ML-KEM-768
- ML-DSA-65
- Git ve GitHub

## 3. Sistem Mimarisi

Proje, Maven çok modüllü bir yapıya sahiptir. Sunucu, istemci, kullanıcı arayüzü ve kriptografik işlemleri gerçekleştiren kütüphane birbirinden ayrılmış modüller olarak geliştirilmiştir.

### 3.1. Haberleşme Mimarisi

Sunucu, istemcilerle TCP bağlantısı üzerinden haberleşir. Aynı anda en fazla iki istemcinin bağlanmasına izin verilir.

Her istemcinin sunucu ile ayrı bir oturumu bulunur. İstemciler arasında doğrudan bağlantı kurulmaz; mesaj ve dosya aktarımları sunucu üzerinden gerçekleştirilir.

Örnek haberleşme akışı:

1. İstemci A sunucuya TCP bağlantısı kurar.
2. İstemci B sunucuya TCP bağlantısı kurar.
3. Sunucu istemcilere kimlik atar ve istemcileri eşleştirir.
4. İstemciler ile sunucu arasında seçilen moda uygun oturumlar oluşturulur.
5. İstemci A mesajını sunucuya gönderir.
6. Sunucu gelen mesajı A'nın oturumuna ait kanal üzerinden doğrular ve çözer.
7. Mesajı B'nin oturumuna ait kanal üzerinden yeniden şifreler.
8. Şifrelenmiş mesajı İstemci B'ye iletir.

Bu yapıda her istemcinin sunucu ile arasındaki güvenli iletişim için ayrı bir AES-128 oturum anahtarı bulunur.

### 3.2. JavaFX Arayüzü ile İlişkisi

Sunucu modülü, JavaFX masaüstü arayüzü üzerinden yönetilebilir. Kullanıcı uygulamayı açtığında öncelikle rol seçimi ekranıyla karşılaşır ve Sunucu rolünü seçer.

Sunucu tarafına ilk kez giriş yapılırken kullanıcıdan bir sunucu parolası belirlemesi istenir. Belirlenen parolanın kendisi yerine, güvenli parola doğrulaması için gerekli özet ve salt bilgileri saklanır. Sonraki girişlerde kullanıcı, sunucu yönetim ekranına erişmek için daha önce belirlediği parolayı girer.

Parola doğrulandıktan sonra sunucu yönetim ekranı açılır. Bu ekran üzerinden:

- Sunucu başlatılabilir.
- Sunucunun çalışma durumu takip edilebilir.
- Sunucuya bağlanan istemciler görüntülenebilir.
- İstemcilerin bağlantı ve kopma durumları izlenebilir.
- Sunucu tarafından oluşturulan log kayıtları takip edilebilir.
- Bağlantı, aktarım ve hata gibi olaylar görüntülenebilir.
- Sunucu gerektiğinde arayüz üzerinden durdurulabilir.

Böylece sunucunun çalıştırılması ve yönetilmesi için komut satırı kullanılması gerekmeden temel sunucu işlemleri grafiksel arayüz üzerinden gerçekleştirilebilir.

## 4. Sunucu Modülünün Paket Yapısı

Sunucu modülü, görevlerine göre üç ana paket altında düzenlenmiştir: `session`, `routing` ve `file`.

```text
sunucu/
│
├── src/
│   └── main/
│       └── java/
│           └── ktu/
│               └── guvenlihaberlesme/
│                   └── server/
│                       │
│                       ├── Sunucu.java
│                       ├── SunucuAyarlari.java
│                       ├── SunucuLoglayici.java
│                       │
│                       ├── file/
│                       │   ├── DosyaAlici.java
│                       │   └── DosyaHatasi.java
│                       │
│                       ├── routing/
│                       │   ├── Alici.java
│                       │   ├── PeerDurumu.java
│                       │   └── Yonlendirici.java
│                       │
│                       └── session/
│                           ├── AnahtarKurulumu.java
│                           ├── DosyaAktarimi.java
│                           ├── ElSikisma.java
│                           ├── Gonderici.java
│                           ├── HelloMesajı.java
│                           ├── Kanal.java
│                           ├── Oturum.java
│                           ├── OturumAyarlari.java
│                           └── ProtokolHatasi.java
│
├── README.md
└── pom.xml
```

### 4.1. Ana Sunucu Sınıfları

| Sınıf | Görevi |
|---|---|
| `Sunucu` | Sunucu uygulamasının başlangıç noktasıdır. TCP sunucusunu başlatır, istemci bağlantılarını kabul eder ve oturumların oluşturulmasını sağlar. |
| `SunucuAyarlari` | Sunucunun çalışma ayarlarını yönetir. Port ve oturum yapılandırmaları gibi ayarların düzenlenmesini sağlar. |
| `SunucuLoglayici` | Sunucu tarafındaki bağlantı, aktarım, hata ve işlem kayıtlarının loglanmasını sağlar. |

### 4.2. session Paketi

`session` paketi, sunucu ile istemciler arasındaki bağlantıların ve güvenli oturumların yönetilmesinden sorumludur.

| Sınıf | Görevi |
|---|---|
| `Oturum` | Bir istemciye ait oturumun ana yönetim sınıfıdır. İstemciden gelen verileri işler, ilgili bileşenlere yönlendirir ve oturumun yaşam döngüsünü yönetir. |
| `ElSikisma` | İstemci ile sunucu arasındaki ilk güvenli iletişim kurulumunu ve el sıkışma sürecini yönetir. |
| `AnahtarKurulumu` | Seçilen anahtar değişim yönteminin yürütülmesini ve güvenli oturum için gerekli anahtarların elde edilmesini sağlar. |
| `HelloMesajı` | İstemci ve sunucu arasındaki başlangıç iletişiminde kullanılan HELLO mesajının oluşturulması ve işlenmesiyle ilgilenir. |
| `Kanal` | İstemciyle kurulan iletişim kanalının şifreleme ve çözme işlemlerini tanımlar. Güvenli ve güvensiz modların ortak kullanımını sağlar. |
| `Gonderici` | İstemciye veri gönderme işlemlerini yürütür. Mesajların ve dosya aktarım verilerinin ilgili istemciye iletilmesini sağlar. |
| `DosyaAktarimi` | FILE_META, FILE_CHUNK ve FILE_END mesajlarını işler. Dosya aktarımını takip eder, dosya parçalarını sunucuya kaydeder ve hedef istemciye iletir. |
| `OturumAyarlari` | Oturumla ilgili yapılandırmaları ve dosya aktarım sınırları gibi ayarları tutar. |
| `ProtokolHatasi` | Haberleşme protokolüne uygun olmayan veya geçersiz işlemlerden kaynaklanan hataları temsil eder. |

### 4.3. routing Paketi

`routing` paketi, bağlı istemcilerin eşleştirilmesi ve aralarındaki veri aktarımının doğru hedefe yönlendirilmesinden sorumludur.

| Sınıf | Görevi |
|---|---|
| `Yonlendirici` | İstemcileri kaydeder, en fazla iki istemciyi eşleştirir ve mesajları hedef istemciye iletir. Dosya aktarımına ait gönderici-alıcı eşleşmelerini ve ACK yönlendirmesini de yönetir. |
| `Alici` | Yönlendiricinin istemci oturumlarıyla iletişim kurabilmesi için kullanılan arayüzdür. Veri gönderme, istemci durumunu öğrenme ve karşı istemci durumunu bildirme gibi işlemleri tanımlar. |
| `PeerDurumu` | İstemcilerin birbirlerine göre bağlantı durumlarını temsil eder. Örneğin bekleme, hazır olma ve bağlantının kesilmesi durumlarını belirtir. |

### 4.4. file Paketi

`file` paketi, sunucuya gelen dosyaların saklanması ve dosya yazma işlemleriyle ilgili hataların yönetilmesinden sorumludur.

| Sınıf | Görevi |
|---|---|
| `DosyaAlici` | Gelen dosyanın sunucu tarafında oluşturulmasını, parçalar hâlinde yazılmasını, tamamlanmasını ve gerekli durumlarda yarım kalan dosyanın kapatılmasını veya silinmesini sağlar. |
| `DosyaHatasi` | Dosya oluşturma, yazma ve saklama işlemleri sırasında meydana gelen hataları temsil eder. |

## 5. Haberleşme Modları

Sistem güvenli ve güvensiz olmak üzere iki haberleşme modunu destekler.

### 5.1. Güvensiz Mod

Güvensiz modda istemciden gelen metin ve dosya verileri şifrelenmeden iletilir.

- Güvenli oturum kurulumu gerçekleştirilmez.
- Anahtar değişimi yapılmaz.
- Mesaj ve dosya içerikleri açık biçimde sunucuya gönderilir.
- Sunucu aldığı veriyi hedef istemciye yönlendirir.

Bu mod, ağ trafiğinde verilerin açık biçimde görülebilmesini incelemek ve güvenli haberleşme ile karşılaştırma yapmak amacıyla kullanılır.

### 5.2. Güvenli Mod

Güvenli modda her istemci ile sunucu arasında ayrı bir AES-128 oturum anahtarı oluşturulur.

Haberleşme akışı şu şekildedir:

1. İstemci ile sunucu arasında seçilen anahtar değişim yöntemi kullanılarak oturum anahtarı elde edilir.
2. Sunucu, anahtar değişimi mesajını ML-DSA-65 dijital imza algoritmasıyla imzalar. İstemci bu imzayı sunucunun açık anahtarıyla doğrular.
3. Oturum anahtarından HKDF kullanılarak AES ve HMAC anahtarları türetilir.
4. İstemciden gelen şifreli veri sunucu tarafından doğrulanır ve çözülür.
5. Sunucu veriyi hedef istemcinin oturum anahtarına bağlı güvenli kanal üzerinden yeniden şifreler.
6. Şifrelenmiş veri hedef istemciye gönderilir.

Bu yapıda sunucu, gelen verinin açık hâline erişebilir. Dolayısıyla kullanılan yöntem uçtan uca şifreleme değil, istemci-sunucu arasındaki ayrı güvenli kanallara dayanan atlamalı şifrelemedir.

## 6. Kullanılan Kriptografik Yöntemler

### 6.1. Anahtar Değişimi

İstemci ile sunucu arasında AES-128 oturum anahtarının oluşturulması için dört farklı yöntem desteklenir:

| Yöntem | Açıklama |
|---|---|
| RSA-2048 | RSA algoritmasıyla anahtar aktarımı |
| DH-2048 | Diffie-Hellman anahtar değişimi |
| ECDH-P256 | Eliptik eğri tabanlı anahtar değişimi |
| ML-KEM-768 | Kuantum sonrası anahtar kapsülleme mekanizması (FIPS 203) |

Bu yöntemler mesaj veya dosya içeriğini doğrudan şifrelemek için kullanılmaz. Amaçları, AES-128 oturum anahtarının güvenli biçimde oluşturulmasını sağlamaktır.

### 6.2. Sunucu Kimlik Doğrulaması

Sunucunun anahtar değişimi sürecindeki kimliğini doğrulamak için ML-DSA-65 dijital imza algoritması kullanılır.

- Sunucu, anahtar değişimi mesajını özel anahtarıyla imzalar.
- İmza, anahtar değişim yöntemi ve istemci oturum bilgileri gibi el sıkışma verilerine bağlanır.
- İstemci, sunucunun açık anahtarını kullanarak imzayı doğrular.
- İmza doğrulaması başarısız olursa güvenli oturum kurulumu tamamlanmamalıdır.

Bu mekanizma sahte sunucu ve ortadaki adam (Man-in-the-Middle) saldırısı riskini azaltmayı amaçlar.

### 6.3. Güvenli Haberleşme Kanalı

Güvenli haberleşme kanalında AES-128-CBC ve HMAC-SHA256 birlikte kullanılır.

Anahtar değişimi sonucunda elde edilen 16 baytlık oturum anahtarından HKDF-SHA256 aracılığıyla iki ayrı anahtar türetilir:

| Anahtar | Görevi |
|---|---|
| AES anahtarı | Mesaj ve dosya verilerinin şifrelenmesi |
| HMAC anahtarı | İletilen verinin bütünlüğünün ve doğruluğunun kontrol edilmesi |

Şifreleme ve doğrulama işlemleri Encrypt-then-MAC yaklaşımıyla gerçekleştirilir.

İletilen verinin yapısı genel olarak şöyledir:

`[IV][Şifreli Veri][HMAC]`

AES-CBC şifrelemesinde her mesaj için rastgele bir IV kullanılır. HMAC hesaplamasında mesajın yönü, sıra numarası, mesaj türü ve IV ile şifreli veri dikkate alınır. Sunucu, HMAC doğrulamasını başarılı şekilde tamamlamadan veriyi çözmez.

Sıra numarası kontrolü sayesinde eski mesajların tekrar kullanılması (replay) ve beklenen mesaj sırasının bozulması tespit edilir. Mesaj türü kontrolü de farklı türdeki mesajların birbirinin yerine kullanılmasını önlemeye yardımcı olur.

## 7. Mesaj ve Dosya Aktarımı

### 7.1. Metin Mesajı Aktarımı

Metin mesajları, istemcinin seçtiği haberleşme moduna göre işlenir.

Güvenli modda:

1. Gönderen istemci mesajı kendi AES-128 oturum anahtarıyla şifreler.
2. Sunucu mesajı gönderen istemcinin güvenli kanalında doğrular ve çözer.
3. Sunucu mesajı hedef istemcinin güvenli kanalında yeniden şifreler.
4. Şifrelenmiş mesaj hedef istemciye iletilir.

Güvensiz modda ise mesaj şifrelenmeden sunucuya gelir ve hedef istemciye yönlendirilir.

### 7.2. PDF Dosya Aktarımı

PDF dosyaları tek bir mesaj olarak değil, dosya bilgileri ve dosya parçaları hâlinde aktarılır.

Dosya aktarımında kullanılan mesaj türleri:

| Mesaj türü | Açıklama |
|---|---|
| FILE_META | Dosya bilgilerini ve aktarım kimliğini taşır. |
| FILE_CHUNK | Dosyanın bir parçasını taşır. |
| FILE_END | Dosya gönderiminin tamamlandığını bildirir. |
| ACK | Alıcının dosya aktarım sonucunu göndericiye bildirmesini sağlar. |

Dosya aktarım süreci:

1. Gönderen istemci dosya bilgilerini FILE_META mesajıyla gönderir.
2. Sunucu aktarım kimliğini ve dosya bilgilerini kontrol eder.
3. Sunucu, alıcının bağlantı ve hazır olma durumunu denetler.
4. Dosya aktarımı için gönderici ve alıcı bilgileri kaydedilir.
5. Dosya parçaları FILE_CHUNK mesajlarıyla sunucuya iletilir.
6. Sunucu gelen parçaları çözer, kendi tarafında dosyaya yazar ve hedef istemciye iletir.
7. FILE_END mesajıyla dosya gönderiminin tamamlandığı bildirilir.
8. Sunucu alınan dosyanın bir kopyasını `alinan/` klasöründe saklar.
9. Alıcı istemci aktarım sonucunu ACK mesajıyla bildirir.

Dosya aktarımında varsayılan maksimum dosya boyutu 50 MB olarak belirlenmiştir. İstemci tarafında dosyalar 64 KiB boyutunda parçalara ayrılarak gönderilir.

### 7.3. ACK Yönetimi

ACK (Acknowledgment), alıcı istemcinin dosya aktarımının sonucunu gönderici istemciye bildirmesini sağlayan onay mesajıdır.

Örneğin İstemci A, İstemci B'ye bir dosya gönderdiğinde B dosyayı aldıktan sonra ACK mesajını sunucuya iletir.

Sunucu:

- Aktarım kimliğini kullanarak ilgili gönderici ve alıcıyı bulur.
- ACK mesajının ilgili aktarımın kayıtlı alıcısından gelip gelmediğini kontrol eder.
- Onay mesajını göndericiye yönlendirir.
- ACK başarıyla iletildiğinde aktarım kaydını bellekten kaldırır.

ACK mesajı aktarım kimliği (UUID), aktarımın başarılı olup olmadığı ve açıklama bilgisini içerir.

## 8. Dosya Saklama ve Bütünlük Kontrolü

Sunucu, aktarılan PDF dosyalarının bir kopyasını `alinan/` klasöründe saklar.

Dosya bütünlüğünün kontrol edilmesinde SHA-256 özet algoritmasından yararlanılır. Gönderen ve alıcı tarafında hesaplanan özet değerleri karşılaştırılarak dosya içeriğinin aktarım sırasında değişip değişmediği kontrol edilebilir.

Sunucunun dosyayı kendi tarafında saklaması, aktarımın sunucu üzerinde de takip edilebilmesini sağlar.

## 9. Diğer Modüllerle İlişkisi

| Modül | Sorumluluğu |
|---|---|
| `sunucu` | Bağlantı, oturum, yönlendirme ve dosya aktarım yönetimi |
| `istemci` | Sunucuya bağlanma, mesaj gönderme ve dosya aktarım işlemleri |
| `kutuphane` | Kriptografik algoritmalar, anahtar türetme ve güvenli kanal işlemleri |
| `arayuz` | JavaFX masaüstü arayüzü ve kullanıcı etkileşimi |

## 10. Kurulum ve Derleme

Projenin ana dizininde aşağıdaki komut çalıştırılarak tüm modüller derlenebilir ve mevcut testler çalıştırılabilir.

**Windows PowerShell:**

```powershell
.\mvnw.cmd clean package
```

**Linux / macOS:**

```bash
./mvnw clean package
```

Yalnızca sunucu modülünü ve ihtiyaç duyduğu diğer modülleri derlemek için proje ana dizininden:

```powershell
.\mvnw.cmd -pl sunucu -am clean package
```

`-am` parametresi, sunucu modülünün ihtiyaç duyduğu diğer proje modüllerinin de derlenmesini sağlar.

## 11. Çalıştırma

Sunucu varsayılan olarak TCP 5000 portunu kullanır.

Farklı bir port kullanmak için sunucu başlatılırken `--port` parametresi verilebilir:

```text
--port 6000
```

Sunucu başlatıldıktan sonra istemciler, sunucunun IP adresi ve portu üzerinden bağlantı kurabilir.

- **Sunucu:** İstemci bağlantılarını kabul eder ve haberleşmeyi yönetir.
- **İstemci 1:** Sunucuya bağlanır ve diğer istemciyle haberleşir.
- **İstemci 2:** Sunucuya bağlanır ve diğer istemciyle haberleşir.

İstemci bağlantıları tamamlandıktan sonra seçilen haberleşme moduna göre güvenli veya güvensiz oturum oluşturulur.

JavaFX arayüzünü başlatmak için proje ana dizinindeki PowerShell üzerinden:

```powershell
.\baslat.ps1
```

komutu kullanılabilir. Açılan arayüzden Sunucu rolü seçilerek sunucu yönetim ekranına geçilir. İstemciler kendi uygulamaları üzerinden ayrıca başlatılır.

## 12. Güvenlik Notları

- Sunucu kimlik doğrulamasında kullanılan ML-DSA-65 özel anahtarı gizli tutulmalıdır.
- Özel anahtar dosyaları Git deposuna eklenmemelidir.
- İstemcilerde sunucunun doğrulanması için kullanılan açık anahtar paylaşılabilir.
- Güvenli modda her istemcinin sunucu ile ayrı bir oturum anahtarı bulunur.
- Sunucu gelen veriyi çözdüğü için mesaj ve dosya içeriklerine erişebilir. Bu nedenle sistem uçtan uca şifreleme sağlamaz.
- HMAC doğrulaması ve sıra numarası kontrolleri güvenli kanalın bütünlük ve tekrar saldırılarına karşı koruma mekanizmalarıdır.

## 13. Modül Bilgileri

| Özellik | Değer |
|---|---|
| Modül adı | sunucu |
| Group ID | ktu.guvenlihaberlesme |
| Artifact ID | sunucu |
| Java sürümü | 17 |
| Build aracı | Apache Maven |
| İletişim protokolü | TCP |
| Varsayılan port | 5000 |
| Maksimum istemci sayısı | 2 |
| Varsayılan maksimum dosya boyutu | 50 MB |