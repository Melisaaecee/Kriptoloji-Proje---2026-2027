package ktu.guvenlihaberlesme.crypto.kex;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.SignatureException;
import java.util.Arrays;
import javax.crypto.SecretKey;
import ktu.guvenlihaberlesme.crypto.sig.ServerIdentity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AuthenticatedKeyExchangeTest {

    private static ServerIdentity server;
    private static ServerIdentity attacker;

    @BeforeAll
    static void identities() {
        server = ServerIdentity.generate();
        attacker = ServerIdentity.generate();
    }

    @ParameterizedTest
    @EnumSource(KexMethod.class)
    void signedExchangeReachesSameKey(KexMethod method) throws Exception {
        KeyExchange serverKex = AuthenticatedKeyExchange.forServer(method.create(), server);
        KeyExchange clientKex = AuthenticatedKeyExchange.forClient(method.create(), server.publicKey());

        KeyExchange.ServerSide side = serverKex.startServer();
        KeyExchange.ClientResult client = clientKex.respond(side.publicMessage());
        SecretKey serverKey = side.complete(client.replyMessage());

        assertArrayEquals(client.aesKey().getEncoded(), serverKey.getEncoded());
        assertEquals(method.create().name() + " + ML-DSA-65", serverKex.name());
    }

    /** İmza çıkarılınca kalan kısım, yöntemin imzasız akışta kabul ettiği mesajın kendisidir. */
    @ParameterizedTest
    @EnumSource(KexMethod.class)
    void signatureIsAppendedToUnchangedMethodMessage(KexMethod method) throws Exception {
        KeyExchange.ServerSide side = AuthenticatedKeyExchange.forServer(method.create(), server).startServer();
        byte[] signed = side.publicMessage();
        byte[] unsigned = Arrays.copyOf(signed, signed.length - 3309);

        KeyExchange.ClientResult viaPlain = method.create().respond(unsigned);
        assertArrayEquals(viaPlain.aesKey().getEncoded(), side.complete(viaPlain.replyMessage()).getEncoded());
    }

    @Test
    void mlKemSignedMessageSizes() throws Exception {
        KeyExchange kex = AuthenticatedKeyExchange.forBothSides(KexMethod.ML_KEM_768.create(), server);
        KeyExchange.ServerSide side = kex.startServer();
        assertEquals(1184 + 3309, side.publicMessage().length);
        assertEquals(1088, kex.respond(side.publicMessage()).replyMessage().length);
    }

    @ParameterizedTest
    @EnumSource(KexMethod.class)
    void tamperedPublicValueIsRejected(KexMethod method) throws Exception {
        KeyExchange kex = AuthenticatedKeyExchange.forBothSides(method.create(), server);
        byte[] message = kex.startServer().publicMessage();
        message[message.length - 3309 - 1] ^= 1;   // yöntem mesajının son baytı
        assertThrows(SignatureException.class, () -> kex.respond(message));
    }

    @Test
    void tamperedSignatureIsRejected() throws Exception {
        KeyExchange kex = AuthenticatedKeyExchange.forBothSides(KexMethod.ML_KEM_768.create(), server);
        byte[] message = kex.startServer().publicMessage();
        message[message.length - 1] ^= 1;
        assertThrows(SignatureException.class, () -> kex.respond(message));
    }

    /** Ortadaki adam kendi ML-KEM anahtarını kendi ML-DSA anahtarıyla imzalar; istemci sunucunun anahtarına güvenir. */
    @Test
    void manInTheMiddleWithOwnIdentityIsRejected() throws Exception {
        KeyExchange mitm = AuthenticatedKeyExchange.forServer(KexMethod.ML_KEM_768.create(), attacker);
        KeyExchange client = AuthenticatedKeyExchange.forClient(KexMethod.ML_KEM_768.create(), server.publicKey());
        byte[] forged = mitm.startServer().publicMessage();
        assertThrows(SignatureException.class, () -> client.respond(forged));
    }

    /** Saldırgan imzayı tamamen silip düz ML-KEM mesajı gönderirse de reddedilir. */
    @Test
    void unsignedMessageIsRejected() throws Exception {
        KeyExchange client = AuthenticatedKeyExchange.forClient(KexMethod.ML_KEM_768.create(), server.publicKey());
        byte[] plain = KexMethod.ML_KEM_768.create().startServer().publicMessage();
        assertThrows(SignatureException.class, () -> client.respond(plain));
        assertThrows(SignatureException.class, () -> client.respond(new byte[10]));
    }

    /** Bir yöntem için imzalanmış mesaj, başka bir yöntem adıyla kabul edilmez. */
    @Test
    void signatureIsBoundToMethodName() throws Exception {
        KeyExchange kex = KexMethod.ML_KEM_768.create();
        KeyExchange renamed = new KeyExchange() {
            @Override
            public String name() {
                return "BASKA-YONTEM";
            }

            @Override
            public ServerSide startServer() throws java.security.GeneralSecurityException {
                return kex.startServer();
            }

            @Override
            public ClientResult respond(byte[] serverMessage) throws java.security.GeneralSecurityException {
                return kex.respond(serverMessage);
            }
        };
        byte[] signed = AuthenticatedKeyExchange.forServer(kex, server).startServer().publicMessage();
        KeyExchange client = AuthenticatedKeyExchange.forClient(renamed, server.publicKey());
        assertThrows(SignatureException.class, () -> client.respond(signed));
    }

    @Test
    void wrongSideIsAProgrammingError() {
        KeyExchange serverOnly = AuthenticatedKeyExchange.forServer(KexMethod.ML_KEM_768.create(), server);
        KeyExchange clientOnly = AuthenticatedKeyExchange.forClient(KexMethod.ML_KEM_768.create(), server.publicKey());
        assertThrows(IllegalStateException.class, () -> serverOnly.respond(new byte[5000]));
        assertThrows(IllegalStateException.class, clientOnly::startServer);
    }
}
