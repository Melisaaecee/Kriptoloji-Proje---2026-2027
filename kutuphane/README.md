# kutuphane

Sorumlu: _(isim)_ — branch: `kutuphane`

- Anahtar dağıtım yöntemleri: RSA-2048, Diffie-Hellman 2048, ECDH (JDK), ML-KEM-768 (Bouncy Castle)
- Post-quantum sunucu kimlik doğrulaması: sunucunun anahtar değişimi mesajı ML-DSA-65 (Dilithium) ile imzalanır
- Her yöntem için ölçüm: anahtar üretme süresi, anahtar değişim süresi, ağa giden byte (10 ölçüm ortalaması)
- Kütüphanesiz AES-128 (round yapısı, S-box, permütasyonlar) ve aynı girdi için kütüphane çıktısıyla karşılaştırma

## Kurulum ve çalıştırma

Gereken tek şey JDK 17. Maven kurmak gerekmez, depo kökündeki `mvnw` onu kendisi indirir. Komutlar depo kökünde çalıştırılır (PowerShell'de `./mvnw` yerine `.\mvnw.cmd`).

```bash
./mvnw verify
```

```bash
./mvnw -q -pl kutuphane compile exec:java
```

İlki derler ve testleri çalıştırır, ikincisi ölçüm tablosunu yazar. Tablonun ilk dört satırı ödevin istediği dört yöntemdir; sonraki dört satır aynı yöntemlerin ML-DSA-65 imzalı hâlidir, en altta ML-DSA-65'in kendi süreleri yer alır. Sonucu dosyaya almak için ikinci komuta `-Dexec.args=olcum/kex.csv` eklenir; dosya depo kökündeki `olcum/` klasörüne yazılır.

Manuel AES ile JDK AES'i aynı girdiyle karşılaştırmak için (rapordaki Manuel AES bölümü):

```bash
./mvnw -q -pl kutuphane compile exec:java -Dexec.mainClass=ktu.guvenlihaberlesme.crypto.aes.AesKarsilastirma
```

## Sürümler

| Bileşen | Sürüm |
|---|---|
| JDK | 17 |
| Bouncy Castle (`bcprov-jdk18on`) | 1.86 |
| JUnit | 6.1.3 (yalnızca test) |

## Sunucu ve istemciden kullanım

Yöntem `KexMethod` ile seçilir, akış dört yöntemde de aynıdır:

```java
KeyExchange kex = KexMethod.ML_KEM_768.create();

// Sunucu: her istemci için ayrı başlatılır
KeyExchange.ServerSide server = kex.startServer();
byte[] toClient = server.publicMessage();            // istemciye gönder

// İstemci
KeyExchange.ClientResult result = kex.respond(toClient);
byte[] toServer = result.replyMessage();             // sunucuya gönder
SecretKey clientKey = result.aesKey();

// Sunucu
SecretKey serverKey = server.complete(toServer);     // clientKey ile aynı anahtar
```

## Sunucu kimliği (ML-DSA-65) ile imzalı anahtar değişimi

İmzasız anahtar değişiminde ağdaki bir saldırgan sunucunun açık anahtarını kendi anahtarıyla değiştirebilir (ortadaki adam). `AuthenticatedKeyExchange` dört yöntemden herhangi birini sarar: sunucu ilk mesajını uzun ömürlü ML-DSA-65 kimliğiyle imzalar, istemci imzayı önceden kopyalanmış açık anahtarla doğrular. İmza tutmazsa `respond(..)` bir `SignatureException` fırlatır ve anahtar kurulmaz. ML-KEM-768 ile birlikte kullanıldığında hem anahtar paylaşımı hem kimlik doğrulama kuantum bilgisayara dayanıklıdır.

Mesaj sayısı ve protokol değişmez. Sadece `KEX_INIT` mesajının sonuna 3309 baytlık imza eklenir.

**1. Sunucu bilgisayarında kimliği bir kez üret:**

```bash
./mvnw -q -pl kutuphane compile exec:java -Dexec.mainClass=ktu.guvenlihaberlesme.crypto.sig.ServerIdentityTool -Dexec.args=kimlik
```

Bu komut `kimlik/sunucu-mldsa.key` (gizli, sunucuda kalır, `.gitignore`'da) ve `kimlik/sunucu-mldsa.pub` (istemci bilgisayarlarına kopyalanır) dosyalarını oluşturur ve parmak izini yazar. İstemci açılışta aynı parmak izini göstermelidir.

**2. Sunucu:**

```java
ServerIdentity kimlik = ServerIdentity.loadOrCreate(
        Path.of("kimlik/sunucu-mldsa.key"), Path.of("kimlik/sunucu-mldsa.pub"));
System.out.println("Sunucu parmak izi: " + kimlik.publicKey().fingerprint());

// Her istemci için, imzasız akıştaki yontem.create() yerine:
KeyExchange kex = AuthenticatedKeyExchange.forServer(yontem.create(), kimlik);
KeyExchange.ServerSide server = kex.startServer();   // publicMessage() artık imzalı
```

**3. İstemci:**

```java
TrustedServerKey sunucuAnahtari = TrustedServerKey.load(Path.of("kimlik/sunucu-mldsa.pub"));
System.out.println("Sunucu parmak izi: " + sunucuAnahtari.fingerprint());

KeyExchange kex = AuthenticatedKeyExchange.forClient(yontem.create(), sunucuAnahtari);
KeyExchange.ClientResult result = kex.respond(kexInitVerisi);   // imza tutmazsa SignatureException
```

`complete(..)`, `replyMessage()` ve `aesKey()` imzasız akıştakiyle aynıdır. Tek süreçte iki tarafı birden çalıştırmak için (test, ölçüm) `AuthenticatedKeyExchange.forBothSides(..)` kullanılır.

## AES'in uygulamada kullanımı

Sunucu ve istemci dallarındaki `AesCbc`, bir `Aes128BlockCipher` alır. Uygulamada kütüphanesiz AES'i kullanmak için `new AesCbc(new JdkAes128())` yerine `new AesCbc(new ManualAes128())` yazmak yeterlidir. İkisi aynı girdiye aynı çıktıyı verir (`ManualAes128Test`), bu yüzden iki taraftan biri manuel, diğeri JDK AES kullansa bile haberleşme bozulmaz.

## Doğrulamalı kanal: AES-128-CBC + HMAC-SHA256 (Encrypt-then-MAC)

`AesCbc` tek başına verinin değiştirilmediğini kanıtlamaz: IV'deki bir bit çevrilirse ilk düz metin bloğundaki aynı bit çevrilir, eski mesajlar tekrar gönderilebilir, sıraları değiştirilebilir. Güvenli modda bunun yerine `GuvenliKanal` kullanılır:

- `HmacSha256`: kütüphanesiz HMAC-SHA256 (RFC 2104). Yalnızca SHA-256 JDK'den alınır. RFC 4231 vektörleri ve 500 rastgele girdide JDK `HmacSHA256` çıktısıyla karşılaştırılır.
- `Hkdf`: HKDF-SHA256 (RFC 5869), `HmacSha256` üzerine kurulu.
- `OturumAnahtarlari`: anahtar değişiminden gelen 16 baytlık anahtardan HKDF ile ayrı AES anahtarı (16 bayt) ve MAC anahtarı (32 bayt) türetir. `KeyExchange` arayüzü değişmez.
- `GuvenliKanal`: `etiket = HMAC(mac anahtarı, [yön][sıra no][mesaj tipi][IV ‖ şifreli])`, ağdaki veri `[IV][şifreli][32 bayt etiket]`. Alıcı önce etiketi doğrular, sonra çözer. Değiştirme, tekrar, sıra değiştirme, tip değiştirme ve geri yansıtma `AEADBadTagException` verir. Sıra numarası ağda gönderilmez, iki taraf da sayar.

```java
// İstemci, anahtar değişiminden sonra:
GuvenliKanal kanal = GuvenliKanal.istemci(result.aesKey());
byte[] giden = kanal.sifrele(MessageType.FILE_CHUNK, parca);   // çerçeve tipiyle aynı tip verilir
byte[] gelen = kanal.coz(mesaj.tip(), mesaj.veri());           // etiket tutmazsa AEADBadTagException

// Sunucu, her istemci bağlantısı için ayrı:
GuvenliKanal kanal = GuvenliKanal.sunucu(server.complete(toServer));
```

Entegrasyonda dikkat edilecekler:

- Her bağlantı için **bir** `GuvenliKanal` nesnesi olur; sunucuda her istemcinin kendi kanalı vardır. Sunucu bir istemciden gelen veriyi o istemcinin kanalıyla çözer, diğer istemcinin kanalıyla yeniden şifreler.
- `sifrele(..)` çıktıları ağa üretildikleri sırayla yazılmalıdır. Aynı sokete birden çok thread yazıyorsa `sifrele(..)` ve `Cerceve.yaz(..)` aynı kilit altında yapılmalıdır.
- `coz(..)` hata verirse bağlantı kapatılmalıdır; sayaçlar artık eşleşmez.
- Şifreli gönderilen her mesaj (`TEXT_MSG`, `FILE_META`, `FILE_CHUNK`, `FILE_END`, PDF `ACK`) kanaldan geçmelidir. Şifresiz giden `ERROR`, `PEER_STATUS` ve el sıkışma mesajları bu korumanın dışındadır.

## Durum ve sınırlar

- `ManualAes128` kütüphanesiz AES-128'dir (S-box, ShiftRows, MixColumns, AddRoundKey, anahtar genişletme). `ManualAes128Test` onu FIPS 197 örneğiyle ve 1000 rastgele blokta JDK çıktısıyla karşılaştırır.
- `KexBenchmark` tek süreçte ölçer: `exchange_ms` ağ gecikmesini, `wire_bytes` TCP ve çerçeve başlıklarını içermez.
- DH'de `keygen_ms` yalnızca anahtar çiftini kapsar; JDK 2048 bit için hazır grup kullanır, parametre üretmez.
- İmzasız akışta kimlik doğrulama yoktur; ağdaki aktif bir saldırgan ortadaki adam saldırısı yapabilir. `AuthenticatedKeyExchange` bunu sunucu tarafı için kapatır (ML-DSA-65). İstemcinin kimliği doğrulanmaz (TLS'teki gibi).
- İmza, oturuma özel bir rastgele değer içermez. Eski bir imzalı mesajın tekrar gönderilmesi saldırgana anahtar kazandırmaz, çünkü ilgili gizli anahtarı bilmez. Yine de sunucu kimliği çalınırsa eski imzalar da kullanılabilir hâle gelir.
- `ServerIdentity` gizli anahtarı yalnızca 32 baytlık tohum olarak saklar (FIPS 204). Dosya şifrelenmez; sunucu bilgisayarından çıkmamalıdır.
