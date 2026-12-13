package ktu.guvenlihaberlesme.crypto.aes;

import java.security.GeneralSecurityException;

/** Rastgele uzunlukta mesajı bir anahtarla şifreleyen/çözen katman (CBC, GCM...). */
public interface MesajSifreleyici {

    byte[] encrypt(byte[] key, byte[] plain) throws GeneralSecurityException;

    /** Bozuk, kısa ya da yanlış anahtarla şifrelenmiş veri için GeneralSecurityException fırlatır. */
    byte[] decrypt(byte[] key, byte[] data) throws GeneralSecurityException;
}