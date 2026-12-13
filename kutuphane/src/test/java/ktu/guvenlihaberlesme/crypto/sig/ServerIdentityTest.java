package ktu.guvenlihaberlesme.crypto.sig;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.InvalidKeyException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerIdentityTest {

    private static final byte[] MESSAGE = "anahtar degisimi".getBytes(StandardCharsets.UTF_8);

    @Test
    void sizesMatchFips204() throws Exception {
        ServerIdentity identity = ServerIdentity.generate();
        assertEquals(1952, identity.publicKey().encoded().length);
        assertEquals(3309, identity.sign(MESSAGE).length);
    }

    @Test
    void signatureVerifiesOnlyForSameMessageAndKey() throws Exception {
        ServerIdentity identity = ServerIdentity.generate();
        byte[] signature = identity.sign(MESSAGE);

        assertTrue(identity.publicKey().verify(MESSAGE, signature));
        assertFalse(identity.publicKey().verify("baska mesaj".getBytes(StandardCharsets.UTF_8), signature));
        assertFalse(ServerIdentity.generate().publicKey().verify(MESSAGE, signature));
        assertFalse(identity.publicKey().verify(MESSAGE, new byte[10]));
    }

    @Test
    void savedIdentityLoadsBackWithSameKey(@TempDir Path dir) throws Exception {
        Path priv = dir.resolve("sunucu-mldsa.key");
        Path pub = dir.resolve("sunucu-mldsa.pub");
        ServerIdentity original = ServerIdentity.generate();
        original.save(priv, pub);

        assertEquals(32, Files.size(priv));
        ServerIdentity loaded = ServerIdentity.load(priv);
        TrustedServerKey trusted = TrustedServerKey.load(pub);

        assertArrayEquals(original.publicKey().encoded(), loaded.publicKey().encoded());
        assertTrue(trusted.verify(MESSAGE, loaded.sign(MESSAGE)));
        assertEquals(original.publicKey().fingerprint(), trusted.fingerprint());
    }

    @Test
    void loadOrCreateCreatesOnceThenReuses(@TempDir Path dir) throws Exception {
        Path priv = dir.resolve("kimlik/sunucu-mldsa.key");
        Path pub = dir.resolve("kimlik/sunucu-mldsa.pub");

        ServerIdentity first = ServerIdentity.loadOrCreate(priv, pub);
        ServerIdentity second = ServerIdentity.loadOrCreate(priv, pub);

        assertArrayEquals(first.publicKey().encoded(), second.publicKey().encoded());
        assertArrayEquals(first.publicKey().encoded(), Files.readAllBytes(pub));
        assertNotEquals(first.publicKey().fingerprint(), ServerIdentity.generate().publicKey().fingerprint());
    }

    @Test
    void fingerprintLooksLikeGroupedHex() {
        String fp = ServerIdentity.generate().publicKey().fingerprint();
        assertTrue(fp.matches("([0-9a-f]{2}:){15}[0-9a-f]{2}"), fp);
    }

    @Test
    void wrongSizedKeyFilesAreRejected(@TempDir Path dir) throws Exception {
        Path bad = dir.resolve("bozuk");
        Files.write(bad, new byte[31]);
        assertThrows(InvalidKeyException.class, () -> ServerIdentity.load(bad));
        assertThrows(InvalidKeyException.class, () -> TrustedServerKey.load(bad));
    }
}
