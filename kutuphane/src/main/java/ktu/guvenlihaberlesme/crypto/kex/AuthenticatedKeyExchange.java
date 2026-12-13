package ktu.guvenlihaberlesme.crypto.kex;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SignatureException;
import java.util.Arrays;
import java.util.Objects;
import javax.crypto.SecretKey;
import ktu.guvenlihaberlesme.crypto.sig.ServerIdentity;
import ktu.guvenlihaberlesme.crypto.sig.TrustedServerKey;

/**
 * Dört yöntemden herhangi birinin sunucu mesajını ML-DSA-65 (Dilithium) ile imzalar.
 *
 * <p>İmzasız anahtar değişiminde ağdaki bir saldırgan sunucunun açık anahtarını kendi anahtarıyla
 * değiştirebilir (ortadaki adam). Burada sunucu ilk mesajını uzun ömürlü kimliğiyle imzalar; istemci
 * imzayı önceden kopyalanmış açık anahtarla doğrular, tutmazsa anahtar değişimini durdurur.
 * ML-KEM-768 ile birlikte kullanıldığında hem anahtar paylaşımı hem kimlik doğrulama kuantum
 * bilgisayara dayanıklı olur.
 *
 * <p>Akış ve mesaj sayısı değişmez; sunucunun mesajı {@code [yöntem mesajı][3309 bayt imza]} olur.
 * İmzalanan veri: sabit etiket, yöntem adı ve yöntem mesajı. Yöntem adı imzaya girdiği için bir
 * yöntemin imzalı mesajı başka bir yöntem için kullanılamaz.
 *
 * <p>Yalnızca sunucu kimliğini kanıtlar (TLS'teki gibi); istemci kimliği doğrulanmaz.
 */
public final class AuthenticatedKeyExchange implements KeyExchange {

    private static final byte[] LABEL = "KTU-GH/imzali-anahtar-degisimi/v1".getBytes(StandardCharsets.US_ASCII);
    static final int SIGNATURE_BYTES = TrustedServerKey.SIGNATURE_BYTES;

    private final KeyExchange inner;
    private final ServerIdentity identity;
    private final TrustedServerKey trustedKey;

    AuthenticatedKeyExchange(KeyExchange inner, ServerIdentity identity, TrustedServerKey trustedKey) {
        this.inner = Objects.requireNonNull(inner);
        this.identity = identity;
        this.trustedKey = trustedKey;
    }

    /** Sunucu tarafı: {@code startServer()} mesajını {@code identity} ile imzalar. */
    public static KeyExchange forServer(KeyExchange inner, ServerIdentity identity) {
        return new AuthenticatedKeyExchange(inner, Objects.requireNonNull(identity), null);
    }

    /** İstemci tarafı: {@code respond()} önce imzayı {@code serverKey} ile doğrular. */
    public static KeyExchange forClient(KeyExchange inner, TrustedServerKey serverKey) {
        return new AuthenticatedKeyExchange(inner, null, Objects.requireNonNull(serverKey));
    }

    /** Tek süreçte iki tarafı birden çalıştırmak için (ölçüm, test, demo). */
    public static KeyExchange forBothSides(KeyExchange inner, ServerIdentity identity) {
        return new AuthenticatedKeyExchange(inner, identity, identity.publicKey());
    }

    @Override
    public String name() {
        return inner.name() + " + ML-DSA-65";
    }

    @Override
    public ServerSide startServer() throws GeneralSecurityException {
        if (identity == null) {
            throw new IllegalStateException("Sunucu tarafı için forServer(..) ile oluşturulmalı");
        }
        ServerSide side = inner.startServer();
        byte[] message = side.publicMessage();
        byte[] signature = identity.sign(signedData(message));
        byte[] signed = Arrays.copyOf(message, message.length + signature.length);
        System.arraycopy(signature, 0, signed, message.length, signature.length);
        return new ServerSide() {
            @Override
            public byte[] publicMessage() {
                return signed.clone();
            }

            @Override
            public SecretKey complete(byte[] clientMessage) throws GeneralSecurityException {
                return side.complete(clientMessage);
            }
        };
    }

    @Override
    public ClientResult respond(byte[] serverMessage) throws GeneralSecurityException {
        if (trustedKey == null) {
            throw new IllegalStateException("İstemci tarafı için forClient(..) ile oluşturulmalı");
        }
        if (serverMessage.length <= SIGNATURE_BYTES) {
            throw new SignatureException("Sunucu mesajında ML-DSA-65 imzası yok (" + serverMessage.length + " bayt)");
        }
        int split = serverMessage.length - SIGNATURE_BYTES;
        byte[] message = Arrays.copyOf(serverMessage, split);
        byte[] signature = Arrays.copyOfRange(serverMessage, split, serverMessage.length);
        if (!trustedKey.verify(signedData(message), signature)) {
            throw new SignatureException("Sunucu imzası doğrulanamadı: mesaj değişmiş ya da başka bir "
                    + "anahtarla imzalanmış (ortadaki adam saldırısı olabilir)");
        }
        return inner.respond(message);
    }

    private byte[] signedData(byte[] message) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(LABEL.length + 32 + message.length);
        out.writeBytes(LABEL);
        out.write(0);
        out.writeBytes(inner.name().getBytes(StandardCharsets.UTF_8));
        out.write(0);
        out.writeBytes(message);
        return out.toByteArray();
    }
}
