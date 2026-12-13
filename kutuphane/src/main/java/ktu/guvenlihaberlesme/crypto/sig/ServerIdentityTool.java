package ktu.guvenlihaberlesme.crypto.sig;

import java.io.IOException;
import java.nio.file.Path;
import java.security.InvalidKeyException;

/**
 * Sunucu bilgisayarında ML-DSA-65 kimliğini üretir (varsa okur) ve parmak izini yazar.
 *
 * <p>Kullanım: {@code ServerIdentityTool [dizin]} (varsayılan: {@code kimlik}). Dizinde
 * {@code sunucu-mldsa.key} (gizli, sunucuda kalır) ve {@code sunucu-mldsa.pub} (istemcilere kopyalanır)
 * oluşur. İstemci tarafında aynı parmak izinin göründüğü kontrol edilir.
 */
public final class ServerIdentityTool {

    public static final String PRIVATE_KEY_FILE = "sunucu-mldsa.key";
    public static final String PUBLIC_KEY_FILE = "sunucu-mldsa.pub";

    private ServerIdentityTool() {
    }

    public static void main(String[] args) throws IOException, InvalidKeyException {
        Path dir = Path.of(args.length > 0 ? args[0] : "kimlik");
        Path priv = dir.resolve(PRIVATE_KEY_FILE);
        Path pub = dir.resolve(PUBLIC_KEY_FILE);
        boolean existed = priv.toFile().exists();

        ServerIdentity identity = ServerIdentity.loadOrCreate(priv, pub);

        System.out.println(existed ? "Var olan kimlik okundu." : "Yeni ML-DSA-65 kimliği üretildi.");
        System.out.println("  gizli anahtar : " + priv.toAbsolutePath() + "  (sunucuda kalır, paylaşılmaz)");
        System.out.println("  açık anahtar  : " + pub.toAbsolutePath() + "  (istemci bilgisayarlarına kopyalanır)");
        System.out.println("  parmak izi    : " + identity.publicKey().fingerprint());
    }
}
