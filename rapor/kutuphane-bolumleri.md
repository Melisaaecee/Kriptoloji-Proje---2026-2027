# Rapor taslağı: kütüphane bölümleri

Bu dosya teknik raporun kütüphane tarafındaki bölümleri için taslaktır: **4. Anahtar Dağıtım Yöntemleri** (kuantum dayanıklılığı paragrafı dahil) ve **5. Manuel AES**. Rapor PDF'ine aktarılırken sayılar, sunum yapılacak bilgisayarda yeniden ölçülmelidir.

Kaynak komutlar (depo kökünde):

```bash
./mvnw -q -pl kutuphane compile exec:java -Dexec.args=olcum/kex.csv
./mvnw -q -pl kutuphane compile exec:java -Dexec.mainClass=ktu.guvenlihaberlesme.crypto.aes.AesKarsilastirma
```

---

## 4. Anahtar Dağıtım Yöntemleri

Dört yöntemin hiçbiri veriyi şifrelemez. Hepsinin görevi, istemci ile sunucunun aynı AES-128 oturum anahtarına ulaşmasıdır. Akış dört yöntemde de aynıdır: sunucu bir açık mesaj gönderir (`KEX_INIT`), istemci bir yanıt döner (`KEX_PAYLOAD`), sunucu onaylar (`ACK`). DH, ECDH ve ML-KEM'de ortaya çıkan ortak sırrın SHA-256 özetinin ilk 16 baytı AES anahtarı olur.

| Yöntem | Nasıl çalışır | Dayandığı zor problem |
|---|---|---|
| RSA-2048 | İstemci rastgele bir AES anahtarı üretir, sunucunun RSA açık anahtarıyla (OAEP, SHA-256) şifreleyip gönderir. Sunucu kendi gizli anahtarıyla çözer. | Büyük sayıyı asal çarpanlarına ayırma |
| Diffie-Hellman 2048 | İki taraf da açık değerini (g^a mod p, g^b mod p) gönderir. Ortak sırrı (g^ab mod p) iki taraf ayrı ayrı hesaplar. | Ayrık logaritma |
| ECDH (P-256) | DH ile aynı fikir, ama sayılar yerine eliptik eğri (secp256r1) noktaları kullanılır. 256 bitlik anahtar, 3072 bitlik RSA/DH düzeyinde güvenlik sağlar. | Eliptik eğri ayrık logaritması |
| ML-KEM-768 (Kyber) | Sunucu açık anahtarını gönderir. İstemci rastgele bir sırrı bu anahtarla kapsüller (encapsulate) ve şifreli metni gönderir. Sunucu kapsülü açar (decapsulate). FIPS 203. | Modül kafeslerde hatalı öğrenme (Module-LWE) |

### Ölçümler

Her satır, 5 ısınma turundan sonra yapılan 10 ölçümün ortalamasıdır (`KexBenchmark`, tek süreç, JDK 17). `keygen_ms` sunucunun anahtar üretimidir. `exchange_ms` istemci yanıtı ile sunucunun tamamlamasının toplamıdır. `wire_bytes` iki mesajın yük boyudur; TCP ve çerçeve başlıkları ile ağ gecikmesi dahil değildir.

| Yöntem | Anahtar üretimi (ms) | Anahtar değişimi (ms) | Ağa giden (bayt) |
|---|---:|---:|---:|
| RSA-2048 | 48.239 | 1.165 | 550 |
| DH-2048 | 0.250 | 0.851 | 1112 |
| ECDH-P256 | 0.412 | 1.920 | 182 |
| ML-KEM-768 | 0.177 | 0.492 | 2272 |

**Yorum:**

- **RSA-2048** anahtar üretiminde açık ara en yavaş yöntemdir (~50 ms), çünkü iki büyük asal sayı aranır. Değişim hızlıdır.
- **DH-2048** JDK'nin hazır 2048 bitlik grubunu kullandığı için anahtar üretimi hızlıdır. Parametre (p, g) üretilseydi saniyeler sürerdi.
- **ECDH** ağa en az veriyi gönderen yöntemdir (182 bayt). Bant genişliğinin kısıtlı olduğu durumlarda (mobil, IoT) tercih edilir.
- **ML-KEM-768** hem anahtar üretiminde hem değişimde en hızlı yöntemdir. Bedeli boyuttur: ağa ECDH'nin yaklaşık 12 katı veri gider (1184 bayt açık anahtar + 1088 bayt şifreli metin). Yine de tek bir TCP penceresine sığar ve pratikte fark edilmez.

### Kuantum dayanıklılığı

Bugünkü açık anahtarlı yöntemlerin güvenliği, belirli matematik problemlerinin klasik bilgisayarlarda çözülemeyecek kadar zor olmasına dayanır. **Shor algoritması (1994)**, yeterince büyük ve hataya dayanıklı bir kuantum bilgisayarda hem çarpanlara ayırmayı hem ayrık logaritmayı (eliptik eğri dahil) polinom zamanda çözer. Bu durumda projemizdeki **RSA-2048, DH-2048 ve ECDH tamamen kırılır**. Anahtarı büyütmek de çözüm değildir, çünkü saldırının maliyeti anahtar boyuyla yalnızca polinom olarak artar.

Bu tehdit bugün de geçerlidir, çünkü **"şimdi topla, sonra çöz" (harvest now, decrypt later)** saldırısı mümkündür. Wireshark ile kaydettiğimiz gibi bir saldırgan da güvenli moddaki trafiği bugün kaydedebilir. İleride kuantum bilgisayara erişince RSA, DH ya da ECDH ile paylaşılan AES anahtarını bulup tüm kaydı çözebilir.

**ML-KEM-768 (Kyber)** bu yüzden projeye eklendi. Güvenliği **Module-LWE** kafes problemine dayanır ve bu problemi verimli çözen bilinen bir kuantum algoritması yoktur. NIST, Ağustos 2024'te Kyber'i **FIPS 203 (ML-KEM)**, Dilithium'u **FIPS 204 (ML-DSA)** ve SPHINCS+'ı **FIPS 205 (SLH-DSA)** olarak standartlaştırdı. ML-KEM-768, NIST'in 3. güvenlik kategorisindedir (AES-192 düzeyi). Ders notlarında geçen diğer adayların durumu şöyle:

- NTRU ve Saber elemenin son turuna kalıp seçilmedi.
- FrodoKEM ve BIKE alternatif aday olarak kaldı.
- NIST, 2025'te HQC'yi yedek KEM olarak seçti.

Anahtar paylaşımı tek başına yetmez. İmzasız bir değişimde saldırgan, sunucunun ML-KEM açık anahtarını kendi anahtarıyla değiştirerek ortadaki adam olabilir. Bunu önlemek için sunucu ilk mesajını uzun ömürlü bir **ML-DSA-65 (Dilithium, FIPS 204)** anahtarıyla imzalar (`AuthenticatedKeyExchange`). İstemci imzayı, sunucu bilgisayarından önceden kopyalanmış açık anahtarla doğrular. İmza tutmazsa anahtar kurulmaz. Böylece hem anahtar paylaşımı hem sunucu kimlik doğrulaması kuantum bilgisayara dayanıklı olur. Bu, dersteki asimetrik algoritma sınıflandırmasındaki iki post-quantum örneğin (anahtar dağıtımı için Kyber, imza için Dilithium) birlikte kullanılmasıdır.

| Yöntem (sunucu mesajı ML-DSA-65 ile imzalı) | Anahtar üretimi + imza (ms) | Değişim + doğrulama (ms) | Ağa giden (bayt) |
|---|---:|---:|---:|
| RSA-2048 + ML-DSA-65 | 51.582 | 1.300 | 3859 |
| DH-2048 + ML-DSA-65 | 0.534 | 0.888 | 4421 |
| ECDH-P256 + ML-DSA-65 | 0.757 | 1.816 | 3491 |
| ML-KEM-768 + ML-DSA-65 | 0.626 | 0.415 | 5581 |

ML-DSA-65'in kendi maliyeti (10 ölçüm ortalaması):

- Kimlik üretimi 0.294 ms. Bu işlem bir kez yapılır.
- İmzalama 0.408 ms, doğrulama 0.112 ms.
- Açık anahtar 1952 bayt, imza 3309 bayt.

İmza her oturuma yaklaşık yarım milisaniye ve 3309 bayt ekler.

Kuantum tehdidi simetrik şifreleri daha az etkiler. **Grover algoritması** kaba kuvvet aramasını yalnızca karekök oranında hızlandırır. Bu yüzden AES-128'in etkin güvenliği kuramsal olarak 64 bite iner. Ödev AES-128 istediği için onu kullandık. Uzun süre gizli kalması gereken veriler için AES-256 önerilir, çünkü Grover'a karşı da 128 bit güvenlik sağlar. Gerçek sistemler (ör. TLS 1.3'teki X25519MLKEM768) geçiş döneminde klasik ve post-quantum yöntemi birlikte (hibrit) kullanır: biri kırılsa bile diğeri anahtarı korur.

**Hangi yöntem ne zaman?**

| Durum | Uygun yöntem |
|---|---|
| Uzun süre gizli kalması gereken veri | ML-KEM-768 (+ ML-DSA-65) |
| Bant genişliği çok kısıtlı | ECDH |
| Eski sistemlerle uyumluluk | RSA ve DH. Bu ikisi kuantum açısından en zayıf seçeneklerdir |

---

## 5. Manuel AES

**Seçilen parametreler:**

- AES-128: 128 bit (16 bayt) anahtar, 128 bit blok, 10 tur.
- Durum (state) 4×4 baytlık bir matristir, baytlar sütun sütun dizilir.
- Uygulamada blok şifre CBC modunda kullanılır. Padding PKCS#7'dir. Her mesaj için rastgele 16 baytlık bir IV üretilir ve şifreli verinin başına eklenir: `[IV][şifreli bloklar]`.

**Kütüphanesiz kodlanan adımlar** (`ManualAes128`, FIPS 197):

| Adım | Ne yapar |
|---|---|
| SubBytes | Her bayt S-box tablosundaki karşılığıyla değiştirilir (doğrusal olmayan adım, karıştırma). Ters S-box, S-box'tan türetilir. |
| ShiftRows | r. satır r bayt sola kaydırılır (yayılma). |
| MixColumns | Her sütun GF(2^8)'de sabit bir matrisle çarpılır. Çarpma, kaydır-topla yöntemiyle yapılır. Taşma olursa x^8 + x^4 + x^3 + x + 1 (0x11b) polinomuyla XOR'lanarak 8 bite indirilir. |
| AddRoundKey | Durum, tur anahtarıyla XOR'lanır. |
| Anahtar genişletme | 16 baytlık anahtardan 11 tur anahtarı (44 kelime) üretilir: RotWord, SubWord, Rcon. |
| Çözme | Ters adımlar (InvShiftRows, InvSubBytes, InvMixColumns) ters sırayla uygulanır. |

Tur yapısı şöyledir: başta AddRoundKey, 9 tam tur (SubBytes, ShiftRows, MixColumns, AddRoundKey) ve son tur (MixColumns olmadan).

**Aynı girdi için manuel ve kütüphaneli çıktı** (`AesKarsilastirma`):

| Deneme | Anahtar | Düz metin | Manuel AES | JDK AES | Aynı mı? |
|---|---|---|---|---|---|
| FIPS 197 Ek C.1 | `000102…0e0f` | `00112233…eeff` | `69c4e0d86a7b0430d8cdb78070b4c55a` | `69c4e0d86a7b0430d8cdb78070b4c55a` | Evet |
| 16 karakter metin | `kriptoloji-2026!` | `Merhaba Dunya!!!` | `345746f48c431676580c733567025ca7` | `345746f48c431676580c733567025ca7` | Evet |
| 1000 rastgele blok | rastgele | rastgele | — | — | 1000/1000 aynı |

Blok düzeyinde çıktılar birebir aynıdır. Mesaj düzeyinde farklı çıktı görülmesinin üç nedeni vardır:

1. **Padding:** AES yalnızca 16 baytlık blok şifreler. 7 baytlık "Merhaba" PKCS#7 ile 9 tane `0x09` eklenerek doldurulur. JDK'deki adı `PKCS5Padding`'dir, ama 16 baytlık blokta ikisi aynıdır. Aynı padding kullanıldığında çıktılar aynıdır (`f877a704…3481`). Farklı padding kullanılırsa (ya da `NoPadding` ile) çıktılar farklılaşır veya JDK mesajı hiç kabul etmez.
2. **Çalışma modu:** ECB'de her blok bağımsız şifrelenir. Aynı iki düz blok aynı şifreli bloğu verir (`c1dc544b…8c72` iki kez), yani desen gizlenmez. CBC'de her blok önceki şifreli blokla XOR'landığı için bu olmaz. Manuel ve kütüphaneli çıktıyı karşılaştırırken iki tarafta aynı mod kullanılmalıdır.
3. **IV:** CBC'de aynı anahtar ve aynı mesaj, IV her seferinde rastgele olduğu için her şifrelemede farklı çıktı verir. Bu bir hata değil, istenen özelliktir. Manuel ve kütüphaneli CBC'yi karşılaştırmak için ikisine de aynı IV verilmelidir.
