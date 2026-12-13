package ktu.guvenlihaberlesme.crypto.aes;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.BadPaddingException;
import javax.crypto.IllegalBlockSizeException;

/** AES-128 CBC, PKCS7 padding. Çıktı: [16 bayt IV][şifreli bloklar]. */
public final class AesCbc implements MesajSifreleyici {

    private static final int B = Aes128BlockCipher.BLOCK_BYTES;
    private static final SecureRandom RNG = new SecureRandom();

    private final Aes128BlockCipher cipher;

    public AesCbc(Aes128BlockCipher cipher) {
        this.cipher = cipher;
    }

    @Override
    public byte[] encrypt(byte[] key, byte[] plain) throws GeneralSecurityException {
        anahtarKontrol(key);
        byte[] iv = new byte[B];
        RNG.nextBytes(iv);

        int pad = B - (plain.length % B);
        byte[] padded = Arrays.copyOf(plain, plain.length + pad);
        Arrays.fill(padded, plain.length, padded.length, (byte) pad);

        byte[] out = new byte[B + padded.length];
        System.arraycopy(iv, 0, out, 0, B);
        byte[] prev = iv;
        for (int i = 0; i < padded.length; i += B) {
            byte[] block = new byte[B];
            for (int j = 0; j < B; j++) {
                block[j] = (byte) (padded[i + j] ^ prev[j]);
            }
            byte[] enc = cipher.encryptBlock(key, block);
            System.arraycopy(enc, 0, out, B + i, B);
            prev = enc;
        }
        return out;
    }

    @Override
    public byte[] decrypt(byte[] key, byte[] data) throws GeneralSecurityException {
        anahtarKontrol(key);
        if (data.length < 2 * B || data.length % B != 0) {
            throw new IllegalBlockSizeException("Geçersiz şifreli veri boyu: " + data.length);
        }
        byte[] plain = new byte[data.length - B];
        byte[] prev = Arrays.copyOfRange(data, 0, B);
        for (int i = B; i < data.length; i += B) {
            byte[] block = Arrays.copyOfRange(data, i, i + B);
            byte[] dec = cipher.decryptBlock(key, block);
            for (int j = 0; j < B; j++) {
                plain[i - B + j] = (byte) (dec[j] ^ prev[j]);
            }
            prev = block;
        }
        int pad = plain[plain.length - 1] & 0xff;
        if (pad < 1 || pad > B || pad > plain.length) {
            throw new BadPaddingException("Geçersiz padding");
        }
        for (int i = plain.length - pad; i < plain.length; i++) {
            if ((plain[i] & 0xff) != pad) {
                throw new BadPaddingException("Geçersiz padding");
            }
        }
        return Arrays.copyOf(plain, plain.length - pad);
    }

    private static void anahtarKontrol(byte[] key) throws InvalidKeyException {
        if (key == null || key.length != Aes128BlockCipher.KEY_BYTES) {
            throw new InvalidKeyException("AES-128 anahtarı 16 bayt olmalı");
        }
    }
}