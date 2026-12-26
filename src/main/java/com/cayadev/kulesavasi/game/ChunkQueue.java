package com.cayadev.kulesavasi.game;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Büyük işler dünyanın henüz üretilmemiş parçasını beklerken sunucuyu durdurmasın: parça arka planda istenir, hazır olunca işlenir. */
final class ChunkQueue {
    /** İstenen parça bu kadar tick kullanılmazsa unutulur ve yeniden istenir. */
    private static final int AGAIN = 200;
    /** Arka plan bir türlü yetişmezse yerinde üretilir, iş yarıda kalmaz. */
    private static final int PATIENCE = 1200;

    private final ServerLevel level;
    private final LongSet asked = new LongOpenHashSet();
    private int ticks;

    ChunkQueue(ServerLevel level) {
        this.level = level;
    }

    void tick() {
        if (++ticks % AGAIN == 0) {
            asked.clear();
        }
    }

    void ask(int cx, int cz) {
        if (asked.add(ChunkPos.pack(cx, cz))) {
            level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos(cx, cz), 0);
        }
    }

    boolean ready(int cx, int cz) {
        if (ticks > PATIENCE || level.getChunkSource().getChunkNow(cx, cz) != null) {
            return true;
        }
        ask(cx, cz);
        return false;
    }
}
