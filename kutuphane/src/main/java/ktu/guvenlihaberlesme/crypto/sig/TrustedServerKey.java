package ktu.guvenlihaberlesme.crypto.sig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters;

/**
 * İstemcinin güvendiği sunucu açık anahtarı (ML-DSA-65).
 *
 * <p>Anahtar ağdan değil, önceden kopyalanan {@code .pub} dosyasından okunur. Ağdan gelseydi ortadaki
 * adam kendi anahtarını gönderebilirdi. Dosyanın doğru olduğu, iki bilgisayarda
 * {@link #fingerprint()} karşılaştırılarak kontrol edilir.
 */
public final class TrustedServerKey {

    /** ML-DSA-65 imzası her zaman bu boydadır (FIPS 204). */
    public static final int SIGNATURE_BYTES = MlDsa65.SIGNATURE_BYTES;

    private final MLDSAPublicKeyParameters key;
    private final byte[] encoded;

    TrustedServerKey(MLDSAPublicKeyParameters key) {
        this.key = key;
        this.encoded = key.getEncoded();
    }

    /** Ham ML-DSA-65 açık anahtarından (1952 bayt) oluşturur. */
    public static TrustedServerKey fromBytes(byte[] encoded) throws InvalidKeyException {
        if (encoded.length != MlDsa65.PUBLIC_KEY_BYTES) {
            throw new InvalidKeyException("ML-DSA-65 açık anahtarı " + MlDsa65.PUBLIC_KEY_BYTES
                    + " bayt olmalı, gelen: " + encoded.length);
        }
        return new TrustedServerKey(new MLDSAPublicKeyParameters(MlDsa65.PARAMETERS, encoded));
    }

    /** Sunucunun ürettiği {@code .pub} dosyasını okur. */
    public static TrustedServerKey load(Path publicKeyFile) throws IOException, InvalidKeyException {
        return fromBytes(Files.readAllBytes(publicKeyFile));
    }

    public boolean verify(byte[] message, byte[] signature) {
        return MlDsa65.verify(key, message, signature);
    }

    public byte[] encoded() {
        return encoded.clone();
    }

    /** Açık anahtarın SHA-256 özetinin ilk 16 baytı, iki nokta ile gruplanmış (ör. {@code 3f:a1:...}). */
    public String fingerprint() {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(encoded);
            return HexFormat.ofDelimiter(":").formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 her JDK'de bulunur", e);
        }
    }
}
