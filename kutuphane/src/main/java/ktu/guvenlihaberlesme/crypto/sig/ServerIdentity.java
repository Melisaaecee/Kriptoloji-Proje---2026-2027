package ktu.guvenlihaberlesme.crypto.sig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.InvalidKeyException;
import java.security.SecureRandom;
import java.security.SignatureException;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.MLDSAKeyPairGenerator;
import org.bouncycastle.crypto.params.MLDSAKeyGenerationParameters;
import org.bouncycastle.crypto.params.MLDSAPrivateKeyParameters;
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters;

/**
 * Sunucunun uzun ömürlü ML-DSA-65 (Dilithium) kimliği.
 *
 * <p>Bir kez üretilip diske yazılır ve her oturumda aynısı kullanılır. Gizli anahtar dosyası
 * yalnızca 32 baytlık tohumdur (FIPS 204'te anahtar çifti bu tohumdan türetilir) ve sunucu
 * bilgisayarından çıkmaz. Açık anahtar dosyası istemci bilgisayarlarına kopyalanır.
 */
public final class ServerIdentity {

    private final MLDSAPrivateKeyParameters privateKey;
    private final TrustedServerKey publicKey;

    private ServerIdentity(MLDSAPrivateKeyParameters privateKey) {
        this.privateKey = privateKey;
        this.publicKey = new TrustedServerKey(privateKey.getPublicKeyParameters());
    }

    public static ServerIdentity generate() {
        MLDSAKeyPairGenerator generator = new MLDSAKeyPairGenerator();
        generator.init(new MLDSAKeyGenerationParameters(new SecureRandom(), MlDsa65.PARAMETERS));
        AsymmetricCipherKeyPair pair = generator.generateKeyPair();
        return new ServerIdentity((MLDSAPrivateKeyParameters) pair.getPrivate());
    }

    /** Gizli anahtar dosyasındaki tohumdan kimliği yeniden kurar. */
    public static ServerIdentity load(Path privateKeyFile) throws IOException, InvalidKeyException {
        byte[] seed = Files.readAllBytes(privateKeyFile);
        if (seed.length != MlDsa65.SEED_BYTES) {
            throw new InvalidKeyException("ML-DSA-65 gizli anahtar dosyası " + MlDsa65.SEED_BYTES
                    + " bayt olmalı, gelen: " + seed.length);
        }
        return new ServerIdentity(new MLDSAPrivateKeyParameters(MlDsa65.PARAMETERS, seed));
    }

    /**
     * Gizli anahtar dosyası varsa onu okur; yoksa yeni kimlik üretir ve iki dosyayı da yazar.
     * Açık anahtar dosyası her seferinde gizli anahtardan yeniden yazılır, böylece ikisi hep uyumlu kalır.
     */
    public static ServerIdentity loadOrCreate(Path privateKeyFile, Path publicKeyFile)
            throws IOException, InvalidKeyException {
        if (!Files.exists(privateKeyFile)) {
            ServerIdentity created = generate();
            created.save(privateKeyFile, publicKeyFile);
            return created;
        }
        ServerIdentity loaded = load(privateKeyFile);
        write(publicKeyFile, loaded.publicKey.encoded());
        return loaded;
    }

    public void save(Path privateKeyFile, Path publicKeyFile) throws IOException {
        write(privateKeyFile, privateKey.getSeed());
        write(publicKeyFile, publicKey.encoded());
    }

    public byte[] sign(byte[] message) throws SignatureException {
        return MlDsa65.sign(privateKey, message);
    }

    public TrustedServerKey publicKey() {
        return publicKey;
    }

    private static void write(Path file, byte[] content) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(file, content);
    }
}
