
package ktu.guvenlihaberlesme.server;

import java.util.function.Consumer;

/**
 * Sunucu tarafındaki log mesajlarını merkezi olarak yönetir.
 * Mesajları hem terminale hem de kayıtlı dinleyiciye iletir.
 */
public final class SunucuLoglayici {

    private volatile Consumer<String> dinleyici = mesaj -> {};

    /**
     * Log mesajlarını alacak dinleyiciyi belirler.
     */
    public void dinleyiciAta(Consumer<String> dinleyici) {
        this.dinleyici = dinleyici != null
                ? dinleyici
                : mesaj -> {};
    }

    /**
     * Log mesajını terminale ve dinleyiciye gönderir.
     */
    public void yaz(String mesaj) {
        System.out.println(mesaj);

        try {
            dinleyici.accept(mesaj);
        } catch (RuntimeException e) {
            System.err.println(
                    "[LOG DİNLEYİCİ HATASI] " + e.getMessage());
        }
    }
}
