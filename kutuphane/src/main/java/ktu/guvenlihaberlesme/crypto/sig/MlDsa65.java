package ktu.guvenlihaberlesme.crypto.sig;

import java.security.SignatureException;
import org.bouncycastle.crypto.CryptoException;
import org.bouncycastle.crypto.params.MLDSAParameters;
import org.bouncycastle.crypto.params.MLDSAPrivateKeyParameters;
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters;
import org.bouncycastle.crypto.signers.MLDSASigner;

/** ML-DSA-65 (Dilithium, FIPS 204) imzalama ve doğrulama; Bouncy Castle üzerinden. */
final class MlDsa65 {

    static final MLDSAParameters PARAMETERS = MLDSAParameters.ml_dsa_65;

    /** FIPS 204'e göre ML-DSA-65 boyları. */
    static final int SEED_BYTES = 32;
    static final int PUBLIC_KEY_BYTES = 1952;
    static final int SIGNATURE_BYTES = 3309;

    private MlDsa65() {
    }

    static byte[] sign(MLDSAPrivateKeyParameters privateKey, byte[] message) throws SignatureException {
        MLDSASigner signer = new MLDSASigner();
        signer.init(true, privateKey);
        signer.update(message, 0, message.length);
        try {
            return signer.generateSignature();
        } catch (CryptoException e) {
            throw new SignatureException("ML-DSA-65 imzası üretilemedi", e);
        }
    }

    static boolean verify(MLDSAPublicKeyParameters publicKey, byte[] message, byte[] signature) {
        if (signature.length != SIGNATURE_BYTES) {
            return false;
        }
        MLDSASigner verifier = new MLDSASigner();
        verifier.init(false, publicKey);
        verifier.update(message, 0, message.length);
        return verifier.verifySignature(signature);
    }
}
