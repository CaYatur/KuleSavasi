package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Region;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;

/** Sınır çizgileri. Yalnız isteyen oyuncuya gönderilir, ötekiler görmez. */
public final class Boundaries {
    private static final int RANGE = 24;

    private final GameService game;
    /** Oyuncu ve gösterimin biteceği tick; süresizse en büyük sayı. */
    private final Map<UUID, Integer> viewers = new HashMap<>();

    Boundaries(GameService game) {
        this.game = game;
    }

    /** Süre sıfırsa süresizdir. */
    public void show(UUID player, int seconds) {
        viewers.put(player, seconds <= 0 ? Integer.MAX_VALUE : game.server().getTickCount() + seconds * 20);
    }

    public boolean hide(UUID player) {
        return viewers.remove(player) != null;
    }

    void tick() {
        int now = game.server().getTickCount();
        if (now % 10 != 0 || viewers.isEmpty()) {
            return;
        }
        viewers.values().removeIf(end -> end < now);
        for (UUID id : viewers.keySet()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            if (player != null) {
                draw(player);
            }
        }
    }

    private void draw(ServerPlayer player) {
        if (WorldGuard.isArena(player.level())) {
            Match match = game.match();
            if (match == null) {
                return;
            }
            ArenaLayout layout = match.layout();
            for (int slot = 0; slot < layout.slots(); slot++) {
                TeamColor owner = layout.owner(slot);
                if (owner != null) {
                    outline(player, layout.area(slot), owner.rgb());
                    outline(player, layout.area(slot).expandSides(match.arena().buffer()), 0xFFFFFF);
                }
            }
            return;
        }
        String world = player.level().dimension().identifier().toString();
        for (Region region : game.state().regions().regions()) {
            if (region.world().equals(world)) {
                outline(player, region.box(), region.owner().rgb());
                outline(player, region.box().expand(KuleConfig.BUFFER.get()), 0xFFFFFF);
            }
        }
    }

    /** Kutunun kenarlarını oyuncunun bulunduğu yükseklikte, yakınındaki kısmıyla çizer. */
    private static void outline(ServerPlayer player, Box box, int color) {
        double y = Math.clamp(player.getY() + 0.2, box.minY(), box.maxY() + 1.0);
        int px = player.getBlockX();
        int pz = player.getBlockZ();
        DustParticleOptions dust = new DustParticleOptions(color, 1);
        for (int x = Math.max(box.minX(), px - RANGE); x <= Math.min(box.maxX() + 1, px + RANGE); x++) {
            dot(player, dust, x, y, box.minZ());
            dot(player, dust, x, y, box.maxZ() + 1);
        }
        for (int z = Math.max(box.minZ(), pz - RANGE); z <= Math.min(box.maxZ() + 1, pz + RANGE); z++) {
            dot(player, dust, box.minX(), y, z);
            dot(player, dust, box.maxX() + 1, y, z);
        }
    }

    private static void dot(ServerPlayer player, DustParticleOptions dust, double x, double y, double z) {
        double dx = x - player.getX();
        double dz = z - player.getZ();
        if (dx * dx + dz * dz <= RANGE * RANGE) {
            for (int i = 0; i < 2; i++) {
                player.level().sendParticles(player, dust, true, false, x, y + i * 1.5, z, 1, 0, 0, 0, 0);
            }
        }
    }
}
