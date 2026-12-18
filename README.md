# Güvenli Haberleşme Sistemi – İstemci Modülü

## 1. Genel Bakış

Bu modül, Güvenli Haberleşme Sistemi'nin kullanıcıyla etkileşim kuran istemci tarafını içerir.

İstemci uygulaması, sunucuya TCP bağlantısı kurarak başka bir istemciyle metin mesajı ve PDF dosyası alışverişi yapılmasını sağlar. İstemciler doğrudan birbirleriyle haberleşmez; tüm iletişim sunucu üzerinden gerçekleştirilir.

Uygulama iki haberleşme modunu destekler:

- **GÜVENLİ:** Veriler AES-128 ile şifrelenerek iletilir.
- **GÜVENSİZ:** Veriler şifrelenmeden iletilir.

## 2. Kullanılan Teknolojiler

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

## 3. Dosya ve Paket Yapısı

```text
istemci/
├── src/
│   ├── main/
│   │   └── java/
│   │       └── ktu/
│   │           └── guvenlihaberlesme/
│   │               └── client/
│   │                   ├── Istemci.java
│   │                   ├── ClientConfig.java
│   │                   ├── ClientConnection.java
│   │                   ├── MesajYonetici.java
│   │                   ├── DosyaYonetici.java
│   │                   ├── AktarimProtokolu.java
│   │                   ├── GuvenliOturumKurucu.java
│   │                   ├── KonsolYonetici.java
│   │                   ├── KonsolGirdiYonetici.java
│   │                   └── KonsolCiktiYonetici.java
│   └── test/
│       └── java/
├── pom.xml
└── README.md
```

### Sınıfların Görevleri

| Sınıf | Görevi |
|---|---|
| `Istemci` | İstemci uygulamasının başlangıç noktasıdır. Bağlantı, mesaj ve dosya işlemlerini koordine eder. |
| `ClientConfig` | İstemci bağlantı ve çalışma ayarlarını yönetir. |
| `ClientConnection` | Sunucu ile TCP bağlantısını ve mesaj alışverişini yönetir. |
| `MesajYonetici` | Mesajların AES ile şifrelenmesi ve çözülmesi işlemlerini gerçekleştirir. |
| `DosyaYonetici` | PDF gönderme, alma, dosya parçalarını işleme ve bütünlük kontrolünü yönetir. |
| `AktarimProtokolu` | PDF aktarımına ait metadata ve onay mesajlarının serileştirilmesini ve ayrıştırılmasını sağlar. |
| `GuvenliOturumKurucu` | Güvenli oturumun anahtar değişimi ve sunucu kimlik doğrulama aşamalarını yürütür. |
| `KonsolYonetici` | Kullanıcı menüsünü ve uygulama akışını yönetir. |
| `KonsolGirdiYonetici` | Kullanıcı girdilerini ve bekleyen konsol olaylarını yönetir. |
| `KonsolCiktiYonetici` | Kullanıcıya gösterilecek mesajları ve işlem sonuçlarını düzenler. |

## 4. Haberleşme Modları

### GÜVENLİ Mod

Güvenli haberleşme seçildiğinde:

1. Sunucu ile güvenli oturum kurulumu başlatılır.
2. İstemci sunucunun ML-DSA-65 kimliğini doğrular.
3. AES-128 anahtarı seçilen anahtar değişim yöntemiyle oluşturulur.
4. Mesaj ve dosya verileri AES-128 kullanılarak şifrelenir.
5. Şifreli veriler sunucuya gönderilir.

Desteklenen anahtar değişim yöntemleri:

| Yöntem | Açıklama |
|---|---|
| RSA-2048 | RSA tabanlı anahtar aktarımı |
| DH-2048 | Diffie-Hellman anahtar değişimi |
| ECDH-P256 | Eliptik eğri tabanlı anahtar değişimi |
| ML-KEM-768 | Kuantum sonrası anahtar kapsülleme |

### GÜVENSİZ Mod

Bu modda mesaj ve dosya verileri AES ile şifrelenmeden gönderilir. Güvenli oturum kurulumu ve anahtar değişimi gerçekleştirilmez.

## 5. Metin Mesajı Gönderimi

İstemci, kullanıcıdan alınan metin mesajını seçilen haberleşme moduna göre işler.

- GÜVENLİ modda mesaj AES-128 ile şifrelenir.
- GÜVENSİZ modda mesaj doğrudan gönderilir.
- Sunucu mesajı hedef istemciye iletir.
- Alıcı istemci, güvenli modda gelen mesajı AES-128 ile çözer.

## 6. PDF Dosya Gönderimi

İstemci PDF dosyalarını parçalar hâlinde gönderir.

Dosya aktarımında kullanılan mesaj türleri:

- `FILE_META`: Dosya bilgilerini ve aktarım kimliğini taşır.
- `FILE_CHUNK`: Dosyanın parçalarını taşır.
- `FILE_END`: Dosya aktarımının tamamlandığını ve bütünlük bilgilerini bildirir.
- `ACK`: Dosyanın alıcı tarafından doğrulanmasına ilişkin onay bilgisini taşır.

Dosya aktarımında:

- Parça boyutu 64 KiB olarak belirlenmiştir.
- Dosyanın boyutu takip edilir.
- SHA-256 özeti hesaplanır.
- Alıcı tarafta dosya boyutu ve SHA-256 özeti karşılaştırılır.
- Alınan PDF dosyaları `alinan/` klasörüne kaydedilir.

Her dosya aktarımı için UUID tabanlı benzersiz bir aktarım kimliği kullanılır. Böylece farklı dosya aktarımlarına ait onay mesajlarının birbirinden ayrılması sağlanır.

**Not:** ACK mesajlarının sunucu üzerinden doğru göndericiye yönlendirilmesi, sunucu tarafındaki aktarım rotası desteğinin de tamamlanmasını gerektirir.

## 7. Kurulum

Proje ana dizininden aşağıdaki komutla istemci modülünün bağımlılıklarıyla birlikte derlemesini gerçekleştirin:

```powershell
.\mvnw.cmd -pl istemci -am clean package
```

## 8. Uygulamayı Çalıştırma

İlk olarak sunucunun çalışır durumda olması gerekir.

Ardından proje ana dizininde istemciyi çalıştırın:

```powershell
.\mvnw.cmd -f istemci\pom.xml exec:java "-Dexec.mainClass=ktu.guvenlihaberlesme.client.Istemci"
```

İkinci istemci için ayrı bir terminal açarak aynı komutu tekrar çalıştırın.

İki istemci de sunucuya bağlandıktan sonra metin mesajı veya PDF gönderimi gerçekleştirilebilir.

## 9. Testler

İstemci modülünde aşağıdaki senaryoların test edilmesi hedeflenmektedir:

- Güvenli ve güvensiz modda metin mesajı gönderimi
- Güvenli ve güvensiz modda PDF aktarımı
- Farklı anahtar değişim yöntemleriyle güvenli oturum kurulması
- PDF dosya boyutu ve SHA-256 bütünlük kontrolü
- Birden fazla PDF aktarımının birbirinden ayrılması
- Alıcı onaylarının doğru aktarım kimliğiyle eşleştirilmesi
- Hatalı veya eksik dosya aktarımının yönetilmesi

## 10. Modül Bilgileri

- **Modül adı:** `istemci`
- **Group ID:** `ktu.guvenlihaberlesme`
- **Artifact ID:** `istemci`
- **Java sürümü:** 17
- **Build aracı:** Maven
