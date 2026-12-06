package ktu.guvenlihaberlesme.crypto.aes;

/**
 * Kütüphane kullanmadan yazılmış AES-128 (FIPS 197).
 *
 * Tek bir 16 baytlık bloğu şifreler / çözer. Padding, IV ve çalışma modu (CBC vs.)
 * burada yok, onlar bir üst katmanda yapılıyor.
 *
 * Durum (state) 16 elemanlı bir dizi olarak tutuluyor. AES'te bloğun baytları
 * sütun sütun dizildiği için satır r, sütun c'deki bayt durum[r + 4*c] oluyor.
 * Yani durum[0..3] birinci sütun, durum[4..7] ikinci sütun...
 *
 * Baytları Java'daki byte yerine 0-255 arası int olarak tutuyorum,
 * çünkü byte işaretli ve 0x80 üstü değerlerde tablo indeksi negatif çıkıyor.
 */
public final class ManualAes128 implements Aes128BlockCipher {

    private static final int TUR_SAYISI = 10; // AES-128 için 10 tur

    // S-box: SubBytes adımında her bayt bu tablodan karşılığıyla değiştirilir.
    private static final int[] SBOX = {
        0x63, 0x7c, 0x77, 0x7b, 0xf2, 0x6b, 0x6f, 0xc5, 0x30, 0x01, 0x67, 0x2b, 0xfe, 0xd7, 0xab, 0x76,
        0xca, 0x82, 0xc9, 0x7d, 0xfa, 0x59, 0x47, 0xf0, 0xad, 0xd4, 0xa2, 0xaf, 0x9c, 0xa4, 0x72, 0xc0,
        0xb7, 0xfd, 0x93, 0x26, 0x36, 0x3f, 0xf7, 0xcc, 0x34, 0xa5, 0xe5, 0xf1, 0x71, 0xd8, 0x31, 0x15,
        0x04, 0xc7, 0x23, 0xc3, 0x18, 0x96, 0x05, 0x9a, 0x07, 0x12, 0x80, 0xe2, 0xeb, 0x27, 0xb2, 0x75,
        0x09, 0x83, 0x2c, 0x1a, 0x1b, 0x6e, 0x5a, 0xa0, 0x52, 0x3b, 0xd6, 0xb3, 0x29, 0xe3, 0x2f, 0x84,
        0x53, 0xd1, 0x00, 0xed, 0x20, 0xfc, 0xb1, 0x5b, 0x6a, 0xcb, 0xbe, 0x39, 0x4a, 0x4c, 0x58, 0xcf,
        0xd0, 0xef, 0xaa, 0xfb, 0x43, 0x4d, 0x33, 0x85, 0x45, 0xf9, 0x02, 0x7f, 0x50, 0x3c, 0x9f, 0xa8,
        0x51, 0xa3, 0x40, 0x8f, 0x92, 0x9d, 0x38, 0xf5, 0xbc, 0xb6, 0xda, 0x21, 0x10, 0xff, 0xf3, 0xd2,
        0xcd, 0x0c, 0x13, 0xec, 0x5f, 0x97, 0x44, 0x17, 0xc4, 0xa7, 0x7e, 0x3d, 0x64, 0x5d, 0x19, 0x73,
        0x60, 0x81, 0x4f, 0xdc, 0x22, 0x2a, 0x90, 0x88, 0x46, 0xee, 0xb8, 0x14, 0xde, 0x5e, 0x0b, 0xdb,
        0xe0, 0x32, 0x3a, 0x0a, 0x49, 0x06, 0x24, 0x5c, 0xc2, 0xd3, 0xac, 0x62, 0x91, 0x95, 0xe4, 0x79,
        0xe7, 0xc8, 0x37, 0x6d, 0x8d, 0xd5, 0x4e, 0xa9, 0x6c, 0x56, 0xf4, 0xea, 0x65, 0x7a, 0xae, 0x08,
        0xba, 0x78, 0x25, 0x2e, 0x1c, 0xa6, 0xb4, 0xc6, 0xe8, 0xdd, 0x74, 0x1f, 0x4b, 0xbd, 0x8b, 0x8a,
        0x70, 0x3e, 0xb5, 0x66, 0x48, 0x03, 0xf6, 0x0e, 0x61, 0x35, 0x57, 0xb9, 0x86, 0xc1, 0x1d, 0x9e,
        0xe1, 0xf8, 0x98, 0x11, 0x69, 0xd9, 0x8e, 0x94, 0x9b, 0x1e, 0x87, 0xe9, 0xce, 0x55, 0x28, 0xdf,
        0x8c, 0xa1, 0x89, 0x0d, 0xbf, 0xe6, 0x42, 0x68, 0x41, 0x99, 0x2d, 0x0f, 0xb0, 0x54, 0xbb, 0x16
    };

    // Ters S-box'ı elle yazmak yerine S-box'tan çıkarıyorum:
    // SBOX[x] = y ise TERS_SBOX[y] = x.
    private static final int[] TERS_SBOX = new int[256];

    static {
        for (int i = 0; i < 256; i++) {
            TERS_SBOX[SBOX[i]] = i;
        }
    }

    // Anahtar genişletmede kullanılan tur sabitleri (Rcon). Her biri bir öncekinin 2 katı (GF(2^8)'de).
    private static final int[] RCON = {0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1b, 0x36};

    @Override
    public byte[] encryptBlock(byte[] key, byte[] block) {
        kontrol(key, block);
        int[][] turAnahtarlari = anahtarGenislet(key);
        int[] durum = intDiziyeCevir(block);

        // Başta sadece anahtar eklenir
        turAnahtariEkle(durum, turAnahtarlari[0]);

        // 1..9. turlar: dört adımın hepsi
        for (int tur = 1; tur < TUR_SAYISI; tur++) {
            subBytes(durum);
            shiftRows(durum);
            mixColumns(durum);
            turAnahtariEkle(durum, turAnahtarlari[tur]);
        }

        // Son turda MixColumns yok
        subBytes(durum);
        shiftRows(durum);
        turAnahtariEkle(durum, turAnahtarlari[TUR_SAYISI]);

        return byteDiziyeCevir(durum);
    }

    @Override
    public byte[] decryptBlock(byte[] key, byte[] block) {
        kontrol(key, block);
        int[][] turAnahtarlari = anahtarGenislet(key);
        int[] durum = intDiziyeCevir(block);

        // Şifrelemenin tersi: tur anahtarları sondan başa doğru kullanılır
        turAnahtariEkle(durum, turAnahtarlari[TUR_SAYISI]);

        for (int tur = TUR_SAYISI - 1; tur >= 1; tur--) {
            tersShiftRows(durum);
            tersSubBytes(durum);
            turAnahtariEkle(durum, turAnahtarlari[tur]);
            tersMixColumns(durum);
        }

        tersShiftRows(durum);
        tersSubBytes(durum);
        turAnahtariEkle(durum, turAnahtarlari[0]);

        return byteDiziyeCevir(durum);
    }

    // ---------------------------------------------------------------------
    // Anahtar genişletme (Key Expansion)
    // ---------------------------------------------------------------------

    /**
     * 16 baytlık anahtardan 11 tane 16 baytlık tur anahtarı üretir.
     *
     * Anahtar 4 baytlık "kelime"lere bölünür (w[0]..w[3]), sonra w[4]..w[43] hesaplanır:
     *   w[i] = w[i-4] XOR w[i-1]
     * i 4'ün katıysa w[i-1] önce RotWord, SubWord ve Rcon'dan geçirilir.
     * Her tur anahtarı art arda 4 kelimeden oluşur.
     */
    private static int[][] anahtarGenislet(byte[] anahtar) {
        int[][] w = new int[4 * (TUR_SAYISI + 1)][4]; // 44 kelime

        // İlk 4 kelime anahtarın kendisi
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                w[i][j] = anahtar[4 * i + j] & 0xff;
            }
        }

        for (int i = 4; i < w.length; i++) {
            int[] gecici = w[i - 1].clone();

            if (i % 4 == 0) {
                // RotWord: [a0,a1,a2,a3] -> [a1,a2,a3,a0]
                int ilk = gecici[0];
                gecici[0] = gecici[1];
                gecici[1] = gecici[2];
                gecici[2] = gecici[3];
                gecici[3] = ilk;

                // SubWord: her bayt S-box'tan geçer
                for (int j = 0; j < 4; j++) {
                    gecici[j] = SBOX[gecici[j]];
                }

                // Rcon sadece ilk bayta eklenir
                gecici[0] ^= RCON[i / 4 - 1];
            }

            for (int j = 0; j < 4; j++) {
                w[i][j] = w[i - 4][j] ^ gecici[j];
            }
        }

        // Kelimeleri tur anahtarlarına topla: tur t -> w[4t], w[4t+1], w[4t+2], w[4t+3]
        // Kelime c, durumdaki c. sütuna denk geliyor.
        int[][] turAnahtarlari = new int[TUR_SAYISI + 1][16];
        for (int tur = 0; tur <= TUR_SAYISI; tur++) {
            for (int c = 0; c < 4; c++) {
                for (int r = 0; r < 4; r++) {
                    turAnahtarlari[tur][r + 4 * c] = w[4 * tur + c][r];
                }
            }
        }
        return turAnahtarlari;
    }

    // ---------------------------------------------------------------------
    // Tur adımları
    // ---------------------------------------------------------------------

    /** AddRoundKey: durumdaki her bayt, tur anahtarının aynı yerdeki baytıyla XOR'lanır. */
    private static void turAnahtariEkle(int[] durum, int[] turAnahtari) {
        for (int i = 0; i < 16; i++) {
            durum[i] ^= turAnahtari[i];
        }
    }

    /** SubBytes: her bayt S-box'taki karşılığıyla değişir. */
    private static void subBytes(int[] durum) {
        for (int i = 0; i < 16; i++) {
            durum[i] = SBOX[durum[i]];
        }
    }

    private static void tersSubBytes(int[] durum) {
        for (int i = 0; i < 16; i++) {
            durum[i] = TERS_SBOX[durum[i]];
        }
    }

    /**
     * ShiftRows: r. satır r kadar sola kaydırılır.
     * 0. satır yerinde kalır, 1. satır 1, 2. satır 2, 3. satır 3 sola döner.
     */
    private static void shiftRows(int[] durum) {
        int[] eski = durum.clone();
        for (int r = 1; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                durum[r + 4 * c] = eski[r + 4 * ((c + r) % 4)];
            }
        }
    }

    /** Ters ShiftRows: bu sefer sağa kaydırılır. */
    private static void tersShiftRows(int[] durum) {
        int[] eski = durum.clone();
        for (int r = 1; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                durum[r + 4 * c] = eski[r + 4 * ((c - r + 4) % 4)];
            }
        }
    }

    /**
     * MixColumns: her sütun şu matrisle çarpılır (çarpma GF(2^8)'de, toplama XOR):
     *   | 2 3 1 1 |
     *   | 1 2 3 1 |
     *   | 1 1 2 3 |
     *   | 3 1 1 2 |
     */
    private static void mixColumns(int[] durum) {
        for (int c = 0; c < 4; c++) {
            int a0 = durum[4 * c];
            int a1 = durum[4 * c + 1];
            int a2 = durum[4 * c + 2];
            int a3 = durum[4 * c + 3];

            durum[4 * c]     = carp(a0, 2) ^ carp(a1, 3) ^ a2 ^ a3;
            durum[4 * c + 1] = a0 ^ carp(a1, 2) ^ carp(a2, 3) ^ a3;
            durum[4 * c + 2] = a0 ^ a1 ^ carp(a2, 2) ^ carp(a3, 3);
            durum[4 * c + 3] = carp(a0, 3) ^ a1 ^ a2 ^ carp(a3, 2);
        }
    }

    /**
     * Ters MixColumns: yukarıdaki matrisin tersiyle çarpılır:
     *   | 14 11 13  9 |
     *   |  9 14 11 13 |
     *   | 13  9 14 11 |
     *   | 11 13  9 14 |
     */
    private static void tersMixColumns(int[] durum) {
        for (int c = 0; c < 4; c++) {
            int a0 = durum[4 * c];
            int a1 = durum[4 * c + 1];
            int a2 = durum[4 * c + 2];
            int a3 = durum[4 * c + 3];

            durum[4 * c]     = carp(a0, 14) ^ carp(a1, 11) ^ carp(a2, 13) ^ carp(a3, 9);
            durum[4 * c + 1] = carp(a0, 9) ^ carp(a1, 14) ^ carp(a2, 11) ^ carp(a3, 13);
            durum[4 * c + 2] = carp(a0, 13) ^ carp(a1, 9) ^ carp(a2, 14) ^ carp(a3, 11);
            durum[4 * c + 3] = carp(a0, 11) ^ carp(a1, 13) ^ carp(a2, 9) ^ carp(a3, 14);
        }
    }

    /**
     * GF(2^8)'de iki baytın çarpımı.
     *
     * b'nin her biti için: bit 1 ise sonuca a eklenir (XOR), sonra a 2 ile çarpılır.
     * a'yı 2 ile çarpmak = 1 bit sola kaydırmak; taşma olursa (0x100'ü geçerse)
     * AES polinomu x^8 + x^4 + x^3 + x + 1 (0x11b) ile XOR'lanarak 8 bite indirilir.
     */
    private static int carp(int a, int b) {
        int sonuc = 0;
        while (b > 0) {
            if ((b & 1) != 0) {
                sonuc ^= a;
            }
            a <<= 1;
            if ((a & 0x100) != 0) {
                a ^= 0x11b;
            }
            b >>= 1;
        }
        return sonuc;
    }

    // ---------------------------------------------------------------------
    // Yardımcılar
    // ---------------------------------------------------------------------

    private static void kontrol(byte[] key, byte[] block) {
        if (key == null || key.length != KEY_BYTES) {
            throw new IllegalArgumentException("Anahtar 16 bayt olmalı");
        }
        if (block == null || block.length != BLOCK_BYTES) {
            throw new IllegalArgumentException("Blok 16 bayt olmalı");
        }
    }

    private static int[] intDiziyeCevir(byte[] dizi) {
        int[] sonuc = new int[dizi.length];
        for (int i = 0; i < dizi.length; i++) {
            sonuc[i] = dizi[i] & 0xff; // işaretsiz hale getir
        }
        return sonuc;
    }

    private static byte[] byteDiziyeCevir(int[] dizi) {
        byte[] sonuc = new byte[dizi.length];
        for (int i = 0; i < dizi.length; i++) {
            sonuc[i] = (byte) dizi[i];
        }
        return sonuc;
    }
}
