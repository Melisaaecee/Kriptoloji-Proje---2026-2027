# Güvenli Haberleşme Projesi – Sunucu Modülü

**Karadeniz Teknik Üniversitesi**  
Of Teknoloji Fakültesi, Yazılım Mühendisliği Bölümü  
**Bilgi Güvenliği ve Kriptoloji — Dr. Hakan AYDIN**

## Proje Hakkında

Bu modül, güvenli haberleşme uygulamasının sunucu tarafını içerir. Sunucu, istemciler arasındaki haberleşmenin merkezi noktasıdır. İstemciler birbirleriyle doğrudan bağlantı kurmaz; metin mesajları ve PDF dosyaları sunucu üzerinden iletilir.

Sunucunun temel görevi, istemci bağlantılarını yönetmek, istemciler arasında mesaj ve dosya yönlendirmesi yapmak, güvenli oturumların kurulmasını sağlamak ve aktarım süreçlerini kontrol etmektir.

Uygulama Java ve Maven kullanılarak geliştirilmiştir. Kriptografik işlemlerde projenin `kutuphane` modülünden yararlanılır.

## Özellikler

- TCP soketleri üzerinden istemci bağlantılarının kabul edilmesi.
- Aynı anda iki istemcinin sunucuya bağlanabilmesi.
- İstemcilere kimlik atanması ve istemcilerin eşleştirilmesi.
- İstemciler arasında doğrudan bağlantı olmadan mesaj yönlendirilmesi.
- Metin mesajlarının ve PDF dosyalarının sunucu üzerinden aktarılması.
- Güvenli ve güvensiz haberleşme modlarının desteklenmesi.
- İstemci ile sunucu arasında ayrı güvenli oturumların oluşturulması.
- Dört farklı anahtar değişim yönteminin desteklenmesi.
- ML-DSA-65 ile sunucu kimliğinin doğrulanması.
- AES-128 ile mesaj ve dosya verilerinin şifrelenmesi.
- HMAC-SHA256 ile mesaj bütünlüğünün doğrulanması.
- Mesaj türü ve sıra numarası kontrollerinin gerçekleştirilmesi.
- Dosya aktarım durumunun ve ACK mesajlarının yönetilmesi.
- Alınan dosyaların sunucu tarafında saklanması.

## Haberleşme Mimarisi

Sunucu, istemcilerle TCP bağlantısı üzerinden haberleşir. İstemciler arasında doğrudan bağlantı bulunmaz. Her istemcinin sunucu ile ayrı bir oturumu vardır.

Örneğin, İstemci A'nın İstemci B'ye mesaj göndermek istediği durumda haberleşme şu şekilde gerçekleşir:

1. İstemci A sunucuya bağlanır.
2. İstemci B sunucuya bağlanır.
3. Sunucu istemcilere kimlik atar ve iki istemciyi eşleştirir.
4. İstemciler ile sunucu arasında gerekli oturum kurulumu gerçekleştirilir.
5. İstemci A mesajını sunucuya gönderir.
6. Sunucu mesajı A'nın oturumuna ait kanal üzerinden çözer.
7. Mesaj, B'nin oturumuna ait kanal kullanılarak yeniden şifrelenir.
8. Şifrelenmiş mesaj İstemci B'ye iletilir.

Bu yapıda her istemcinin sunucu ile arasındaki güvenli iletişim için ayrı bir AES-128 oturum anahtarı bulunur.

## Haberleşme Modları

### Güvensiz Mod

Güvensiz modda istemciden gelen mesaj ve dosya içerikleri şifrelenmeden iletilir. Sunucu aldığı veriyi hedef istemciye yönlendirir.

Bu mod, ağ trafiğinde verilerin açık biçimde görülebilmesini incelemek ve güvenli haberleşme ile karşılaştırma yapmak amacıyla kullanılır.

### Güvenli Mod

Güvenli modda her istemci ile sunucu arasında ayrı bir AES-128 oturum anahtarı oluşturulur.

Haberleşme akışı şu şekildedir:

1. İstemci ile sunucu arasında seçilen anahtar değişim yöntemi kullanılarak ortak bir oturum anahtarı elde edilir.
2. Sunucu kimliği ML-DSA-65 dijital imza mekanizmasıyla doğrulanır.
3. Oturum anahtarından HKDF kullanılarak AES ve HMAC anahtarları türetilir.
4. İstemciden gelen şifreli veri sunucu tarafından doğrulanır ve çözülür.
5. Sunucu veriyi hedef istemcinin oturum anahtarıyla yeniden şifreler.
6. Şifrelenmiş veri hedef istemciye gönderilir.

Bu sayede sunucu, iki istemci arasındaki haberleşmeyi ayrı güvenli oturumlar üzerinden yönetir.

## Kullanılan Kriptografik Yöntemler

### Anahtar Değişimi

İstemci ile sunucu arasında AES-128 oturum anahtarının oluşturulması için dört farklı yöntem desteklenir:

| Yöntem | Açıklama |
|---|---|
| RSA-2048 | RSA algoritmasıyla anahtar aktarımı |
| DH-2048 | Diffie-Hellman anahtar değişimi |
| ECDH-P256 | Eliptik eğri tabanlı anahtar değişimi |
| ML-KEM-768 | Kuantum sonrası anahtar kapsülleme mekanizması (FIPS 203) |

Bu yöntemler mesaj veya dosya içeriğini doğrudan şifrelemek için kullanılmaz. Amaçları, AES-128 oturum anahtarının güvenli biçimde oluşturulmasını sağlamaktır.

### Sunucu Kimlik Doğrulaması

Sunucunun anahtar değişimi sürecindeki kimliğini doğrulamak için ML-DSA-65 dijital imza algoritması kullanılır.

Sunucu, anahtar değişimi mesajını özel anahtarıyla imzalar. İstemci ise sunucunun açık anahtarını kullanarak imzayı doğrular.

Bu mekanizma, sahte sunucu ve ortadaki adam saldırısı riskini azaltmayı amaçlar.

### Güvenli Haberleşme Kanalı

Güvenli haberleşme kanalında AES-128-CBC ve HMAC-SHA256 birlikte kullanılır.

Anahtar değişimi sonucunda elde edilen oturum anahtarından HKDF aracılığıyla iki ayrı anahtar türetilir:

- AES anahtarı: Mesaj ve dosya verilerinin şifrelenmesinde kullanılır.
- HMAC anahtarı: İletilen verinin bütünlüğünü ve doğruluğunu kontrol etmekte kullanılır.

Şifreleme ve doğrulama işlemleri Encrypt-then-MAC yaklaşımıyla gerçekleştirilir.

İletilen verinin yapısı genel olarak şöyledir:

```text
[IV][Şifreli Veri][HMAC]
```

HMAC hesaplamasında mesajın yönü, sıra numarası, mesaj türü ve şifreli veri dikkate alınır. Sunucu, HMAC doğrulamasını başarılı şekilde tamamlamadan veriyi çözmez.

Sıra numarası kontrolü sayesinde eski mesajların tekrar kullanılması ve mesajların sırasının değiştirilmesi tespit edilir.

## Mesaj ve Dosya Aktarımı

### Metin Mesajı Aktarımı

İstemciden gelen metin mesajı sunucuya iletilir. Sunucu mesajı gönderen istemcinin oturumunda çözer ve hedef istemcinin oturumunda yeniden şifreleyerek iletir.

Böylece mesajın iki istemci arasında sunucu üzerinden aktarılması sağlanır.

### Dosya Aktarımı

PDF dosyaları tek bir mesaj olarak değil, dosya bilgileri ve dosya parçaları hâlinde aktarılır.

Dosya aktarımında kullanılan mesaj türleri:

| Mesaj türü | Açıklama |
|---|---|
| `FILE_META` | Dosya bilgilerini ve aktarım kimliğini taşır. |
| `FILE_CHUNK` | Dosyanın bir parçasını taşır. |
| `FILE_END` | Dosya gönderiminin tamamlandığını bildirir. |

Dosya aktarım süreci şu şekilde gerçekleşir:

1. Gönderen istemci dosya bilgilerini `FILE_META` mesajıyla gönderir.
2. Sunucu aktarım bilgilerini kontrol eder ve alıcının hazır olup olmadığını denetler.
3. Dosya parçaları `FILE_CHUNK` mesajlarıyla sunucuya iletilir.
4. Sunucu gelen parçaları hedef istemciye yönlendirir.
5. `FILE_END` mesajıyla dosya aktarımının tamamlandığı bildirilir.
6. Sunucu alınan dosyanın bir kopyasını `alinan` klasöründe saklar.
7. Alıcı istemci aktarım sonucunu ACK mesajıyla bildirir.

Dosya aktarımında varsayılan maksimum dosya boyutu 50 MB olarak belirlenmiştir.

## ACK Yönetimi

ACK (Acknowledgment), alıcı istemcinin dosya aktarımının sonucunu gönderen istemciye bildirmesini sağlayan onay mesajıdır.

Örneğin İstemci A, İstemci B'ye bir dosya gönderdiğinde B dosyayı aldıktan sonra ACK mesajını sunucuya iletir. Sunucu, ACK mesajını gönderen istemcinin ilgili aktarımın alıcısı olup olmadığını kontrol eder ve onayı A'ya yönlendirir.

ACK mesajı şu bilgileri içerir:

- Aktarım kimliği (UUID)
- Aktarımın başarılı olup olmadığı
- Açıklama mesajı

Sunucu, aktarım kimliğini kullanarak ilgili gönderen ve alıcı oturumlarını eşleştirir. ACK mesajının yalnızca ilgili alıcı tarafından gönderilmesine izin verilir.

**Mevcut ACK yönetimi**, aktarım kayıtlarını sunucu belleğinde tutar ve ACK başarıyla yönlendirildiğinde ilgili kaydı kaldırır.

Kalıcı ACK saklama, otomatik yeniden gönderim, istemci tarafında yinelenen ACK kontrolü ve `ACK_CONFIRM` mekanizmaları ise sonraki geliştirme aşamalarıdır.

## Dosya Saklama ve Bütünlük Kontrolü

Sunucu, aktarılan dosyaların bir kopyasını `alinan` klasöründe saklar.

Dosya bütünlüğünün kontrol edilmesinde SHA-256 özet algoritmasından yararlanılır. Gönderen ve alıcı tarafında hesaplanan özet değerleri karşılaştırılarak dosya içeriğinin aktarım sırasında değişip değişmediği kontrol edilebilir.

## Proje Yapısı

Sunucu modülü, Maven çok modüllü proje yapısının bir parçasıdır.

```text
sunucu/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── ktu/
                └── guvenlihaberlesme/
                    └── server/
                        ├── Sunucu.java
                        ├── ...
                        ├── routing/
                        └── ...
```

Sunucu tarafındaki kodlar temel olarak aşağıdaki sorumluluklara ayrılmıştır:

| Bileşen | Görevi |
|---|---|
| Sunucu başlatma ve ayarlar | TCP sunucusunu başlatma, port ve çalışma ayarlarını yönetme |
| Oturum yönetimi | İstemci bağlantılarını, gelen mesajları ve oturumların sonlandırılmasını yönetme |
| El sıkışma | Anahtar değişimi ve güvenli oturum kurulumunu gerçekleştirme |
| Güvenli kanal | Mesajların şifrelenmesini ve çözülmesini sağlama |
| Yönlendirme | İstemcileri eşleştirme ve mesajları doğru hedefe iletme |
| Dosya aktarımı | Dosya parçalarını, aktarım durumunu ve dosya saklama işlemlerini yönetme |
| ACK yönetimi | Dosya aktarım sonuçlarını gönderen istemciye iletme |

## Kullanılan Teknolojiler

- Java
- Apache Maven
- TCP Socket
- JDK Cryptography API
- Bouncy Castle (`bcprov-jdk18on`)
- SQLite (planlanan ACK kalıcılığı için)
- Git ve GitHub

## Kurulum ve Derleme

Proje ana dizininde aşağıdaki komut çalıştırılarak tüm modüller derlenebilir ve testler çalıştırılabilir.

**Linux / macOS:**

```bash
./mvnw clean package
```

**Windows PowerShell:**

```powershell
.\mvnw.cmd clean package
```

Yalnızca sunucu modülünü derlemek için proje ana dizininden:

```bash
mvn -pl sunucu -am clean package
```

`-am` parametresi, sunucu modülünün ihtiyaç duyduğu diğer proje modüllerinin de derlenmesini sağlar.

## Çalıştırma

Öncelikle sunucu uygulaması başlatılır. Sunucu varsayılan olarak `5000` portunu kullanır.

Port belirtilmeden çalıştırıldığında:

```text
Varsayılan port: 5000
```

Farklı bir port kullanmak için `--port` parametresi verilebilir:

```text
--port 6000
```

Sunucu başlatıldıktan sonra iki istemci, sunucunun IP adresi ve portu üzerinden bağlantı kurabilir.

- **Sunucu:** İstemci bağlantılarını kabul eder ve haberleşmeyi yönetir.
- **İstemci 1:** Sunucuya bağlanır ve diğer istemciyle haberleşir.
- **İstemci 2:** Sunucuya bağlanır ve diğer istemciyle haberleşir.

İstemciler bağlandıktan sonra seçilen haberleşme moduna göre güvenli veya güvensiz oturum oluşturulur. Güvenli modda anahtar değişimi ve sunucu kimlik doğrulaması tamamlandıktan sonra metin ve PDF aktarımı gerçekleştirilebilir.

## Güvenlik Notu

Sunucu kimlik doğrulamasında kullanılan ML-DSA-65 özel anahtarı gizli tutulmalıdır. Özel anahtar dosyaları Git deposuna eklenmemelidir. İstemcilerde sunucunun doğrulanması için kullanılan açık anahtar paylaşılabilir.