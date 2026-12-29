package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.Actor;
import java.util.ArrayDeque;

/**
 * Şu an blokları kimin değiştirdiği. Oyun bir işe başlarken buraya yazar, bitince siler; blok kapısı
 * ({@link WorldGuard}) en üstteki yazana göre karar verir. Yalnız sunucu iş parçacığında kullanılır.
 */
public final class Context {
    private static final ArrayDeque<Actor> STACK = new ArrayDeque<>();

    private Context() {
    }

    public static void push(Actor actor) {
        STACK.push(actor);
    }

    public static void pop() {
        STACK.poll();
    }

    public static Actor current() {
        Actor actor = STACK.peek();
        return actor == null ? Actor.UNKNOWN : actor;
    }

    /** Her tick başında çağrılır; hata yüzünden silinmeden kalan yazı bir sonraki tick'e taşınmaz. */
    public static void reset() {
        STACK.clear();
        CommandGuard.reset();
    }

    /** Modun kendi işi; hiçbir kurala takılmaz. */
    public static void asSystem(Runnable work) {
        push(Actor.SYSTEM);
        try {
            work.run();
        } finally {
            pop();
        }
    }
}
