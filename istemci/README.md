# Güvenli Haberleşme Sistemi – İstemci Modülü

Sorumlu: Melisa Ece

## 1. Genel Bakış

Bu modül, Güvenli Haberleşme Sistemi'nin istemci tarafındaki haberleşme işlemlerini gerçekleştirir.

İstemci, sunucuya TCP bağlantısı kurarak diğer istemciyle metin mesajı ve PDF dosyası alışverişi yapar. İstemciler birbirleriyle doğrudan bağlantı kurmaz; tüm iletişim sunucu üzerinden gerçekleştirilir.

Kullanıcı etkileşimi, ayrı bir Maven modülü olan `arayuz` içerisindeki JavaFX masaüstü arayüzü üzerinden sağlanır. İstemci modülü ise bağlantı, mesajlaşma, dosya aktarımı ve güvenli oturum işlemlerini yürütür.

Uygulama iki haberleşme modunu destekler:

- **GÜVENLİ:** Mesaj ve dosya verileri AES-128 ile şifrelenerek iletilir.
- **GÜVENSİZ:** Mesaj ve dosya verileri şifrelenmeden iletilir.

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
│   └── main/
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
├── pom.xml
└── README.md
```

### Sınıfların Görevleri

| Sınıf | Görevi |
|---|---|
| `Istemci` | Konsol tabanlı istemci uygulamasının başlangıç noktasıdır. |
| `ClientConfig` | İstemci bağlantı ve çalışma ayarlarını yönetir. |
| `ClientConnection` | Sunucu ile TCP bağlantısını ve mesaj alışverişini yönetir. |
| `MesajYonetici` | Mesajların şifrelenmesi, çözülmesi ve güvenli haberleşme işlemlerini yönetir. |
| `DosyaYonetici` | PDF gönderme, alma, dosya parçalarını işleme ve bütünlük kontrolünü gerçekleştirir. |
| `AktarimProtokolu` | PDF aktarımına ait metadata ve onay mesajlarının serileştirilmesini ve ayrıştırılmasını sağlar. |
| `GuvenliOturumKurucu` | Güvenli oturumun anahtar değişimi ve sunucu kimlik doğrulama aşamalarını yürütür. |
| `KonsolYonetici` | Konsol tabanlı istemci kullanım akışını yönetir. |
| `KonsolGirdiYonetici` | Konsol girdilerini yönetir. |
| `KonsolCiktiYonetici` | Konsol üzerinde gösterilen mesajları ve işlem sonuçlarını düzenler. |

## 4. Haberleşme Modları

### GÜVENLİ Mod

Güvenli haberleşme seçildiğinde:

1. İstemci ile sunucu arasında güvenli oturum kurulumu başlatılır.
2. İstemci sunucunun ML-DSA-65 kimliğini doğrular.
3. AES-128 oturum anahtarı seçilen anahtar değişim yöntemiyle oluşturulur.
4. Mesaj ve dosya verileri AES-128 kullanılarak şifrelenir.
5. Şifreli veriler sunucuya gönderilir.
6. Alınan şifreli veriler istemci tarafında çözülür.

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

İstemci, kullanıcı tarafından girilen metin mesajını seçilen haberleşme moduna göre işler.

- GÜVENLİ modda mesaj AES-128 ile şifrelenir.
- GÜVENSİZ modda mesaj şifrelenmeden gönderilir.
- Sunucu mesajı hedef istemciye yönlendirir.
- Alıcı istemci, güvenli modda gelen mesajı kendi oturum anahtarıyla çözer.

## 6. PDF Dosya Gönderimi

İstemci PDF dosyalarını parçalar hâlinde gönderir.

Dosya aktarımında kullanılan mesaj türleri:

- `FILE_META`: Dosya bilgilerini ve aktarım kimliğini taşır.
- `FILE_CHUNK`: Dosyanın parçalarını taşır.
- `FILE_END`: Dosya aktarımının tamamlandığını ve bütünlük bilgisini bildirir.
- `ACK`: Dosyanın alıcı tarafından doğrulanmasına ilişkin onay bilgisini taşır.

Dosya aktarımında:

- Parça boyutu 64 KiB olarak belirlenmiştir.
- Dosyanın boyutu takip edilir.
- SHA-256 özeti hesaplanır.
- Alıcı tarafta dosya boyutu ve SHA-256 özeti karşılaştırılır.
- Alınan PDF dosyaları `alinan/` klasörüne kaydedilir.
- Her dosya aktarımı için UUID tabanlı benzersiz bir aktarım kimliği kullanılır.

Bu yapı, farklı dosya aktarımlarının birbirinden ayrılmasını ve dosya bütünlüğünün kontrol edilmesini sağlar.

## 7. JavaFX Arayüzü ile İlişki

Kullanıcı arayüzü `arayuz` modülünde geliştirilmiştir. Bu modül, istemci modülündeki haberleşme işlevlerini kullanarak kullanıcı etkileşimini sağlar.

İstemci tarafındaki arayüz akışı:

1. Kullanıcı rol seçim ekranından istemci rolünü seçer.
2. Bağlantı ekranında sunucu bağlantı bilgilerini ve haberleşme ayarlarını belirler.
3. Bağlantı kurulduğunda istemci ana ekranına geçilir.
4. Kullanıcı metin mesajı gönderebilir ve PDF dosyası seçerek aktarabilir.
5. Gelen mesajlar, dosyalar ve aktarım sonuçları arayüzde görüntülenir.
6. Karşı istemcinin bağlantı durumu takip edilir.

Arayüz ile istemci haberleşmesi `ArayuzIstemciServisi` üzerinden yürütülür. Böylece JavaFX ekranları ağ iletişiminin ayrıntılarından ayrılmış olur.

## 8. Kurulum ve Derleme

JDK 17 gerekir. Proje ana dizininde:

```powershell
.\mvnw.cmd clean install
```

## 9. Uygulamayı Çalıştırma

Sunucu çalışır durumda olmalıdır. Arayüz için `.\baslat.ps1` çalıştırıp istemci rolünü seçin.

Konsol istemcisi:

```powershell
.\mvnw.cmd clean install
.\mvnw.cmd -pl istemci exec:java "-Dexec.args=--host 192.168.1.10 --port 5000 --mode GUVENLI --kex ML_KEM_768"
```

| Parametre | Değerler | Varsayılan |
|---|---|---|
| `--host` | Sunucu IP adresi | `127.0.0.1` |
| `--port` | 1–65535 | `5000` |
| `--mode` | `GUVENSIZ`, `GUVENLI` | `GUVENSIZ` |
| `--kex` | `RSA_2048`, `DH_2048`, `ECDH_P256`, `ML_KEM_768` | `RSA_2048` |

Verilmeyen değerler konsolda sorulur. `--kex` yalnızca güvenli modda kullanılır.

## 10. Sunucu Doğrulaması

İstemci, uygulamaya gömülü `sunucu-mldsa.pub` dosyasını ve sabit parmak izini kullanır. İmza doğrulanmazsa güvenli bağlantı kurulmaz. Yeni bir sunucu anahtarı kullanılacaksa ana [README](../README.md) içindeki adımlar uygulanmalıdır.

## 11. Testler

İstemci modülünde test edilmesi gereken temel senaryolar:

- Güvenli ve güvensiz modda metin mesajı gönderimi
- Güvenli ve güvensiz modda PDF aktarımı
- Farklı anahtar değişim yöntemleriyle güvenli oturum kurulması
- Sunucu ML-DSA-65 kimlik doğrulamasının başarılı ve başarısız durumları
- PDF dosya boyutu ve SHA-256 bütünlük kontrolü
- Birden fazla PDF aktarımının birbirinden ayrılması
- Alıcı onaylarının doğru aktarım kimliğiyle eşleştirilmesi
- Hatalı veya eksik dosya aktarımının yönetilmesi
- Bağlantı kesilmesi durumunun yönetilmesi

## 12. Modül Bilgileri

- **Modül adı:** `istemci`
- **Group ID:** `ktu.guvenlihaberlesme`
- **Artifact ID:** `istemci`
- **Java sürümü:** 17
- **Build aracı:** Maven


