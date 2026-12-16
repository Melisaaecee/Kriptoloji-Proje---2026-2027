package ktu.guvenlihaberlesme.server.routing;

/** Bir istemciye bildirilen, karşı istemcinin durumu (PEER_STATUS mesajı). */
public enum PeerDurumu {
    /** Karşı yuvada kimse yok ya da el sıkışması sürüyor. */
    WAITING,
    /** Karşı istemci hazır: HELLO ve (güvenliyse) anahtar değişimi tamam. */
    READY,
    /** Hazır olan karşı istemci ayrıldı. */
    DISCONNECTED
}