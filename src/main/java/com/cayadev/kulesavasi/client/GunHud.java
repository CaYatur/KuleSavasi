package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.net.GunPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Kalkan çubuğu, mermi, doldurma, isabet işareti, geri tepme ve dürbün. */
public final class GunHud {
    private static GunPayload state = GunPayload.OFF;
    private static List<Integer> glowing = List.of();
    private static long hitAt;
    private static Gun held;

    private GunHud() {
    }

    static void update(GunPayload next) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (next.on() && state.on() && next.hits() > state.hits()) {
            hitAt = System.currentTimeMillis();
        }
        Gun gun = player == null ? null : GunItem.of(player.getMainHandItem());
        if (gun != null && gun == held && next.loaded() >= 0 && next.loaded() == state.loaded() - 1) {
            player.setXRot(player.getXRot() - switch (gun) {
                case PISTOL -> 0.8F;
                case RIFLE -> 1.1F;
                case SHOTGUN -> 3.5F;
                case SNIPER -> 4;
            });
        }
        held = gun;
        state = next;
    }

    static void glow(List<Integer> ids) {
        glowing = ids;
    }

    static void clear() {
        state = GunPayload.OFF;
        glowing = List.of();
        held = null;
    }

    public static boolean glows(Entity entity) {
        return !glowing.isEmpty() && glowing.contains(entity.getId());
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft game = Minecraft.getInstance();
        if (!state.on() || game.player == null || game.player.isSpectator()) {
            return;
        }
        int middle = graphics.guiWidth() / 2;
        int bottom = graphics.guiHeight();
        // Kalkan: zırh ve can sıralarının üstünde.
        int x = middle - 91;
        int y = bottom - 58;
        graphics.fill(x, y, x + 83, y + 6, 0xC0101418);
        if (state.down() > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + 81 * (20 - Math.min(20, state.down())) / 20, y + 5, 0xFF7A3030);
            graphics.text(game.font, String.valueOf(state.down()), x + 86, y - 1, 0xFFFF7070, true);
        } else {
            graphics.fill(x + 1, y + 1, x + 1 + 81 * state.shield() / 100, y + 5, state.shield() > 30 ? 0xFF4AB8E8 : 0xFFE8A040);
        }
        if (state.loaded() >= 0) {
            Component ammo = Component.literal(state.loaded() + "/" + state.clip() + "  +" + state.clips());
            graphics.text(game.font, ammo, middle + 100, bottom - 18, state.loaded() == 0 ? 0xFFFF6060 : 0xFFFFFFFF, true);
            Component special = state.wait() > 0 ? Component.literal(state.wait() + " s") : Component.translatable("kulesavasi.gun.ready", KuleClient.SPECIAL.getTranslatedKeyMessage());
            graphics.text(game.font, special, middle + 100, bottom - 30, state.wait() > 0 ? 0xFF909090 : 0xFF70E0A0, true);
        }
        int centre = graphics.guiHeight() / 2;
        if (state.reload() >= 0) {
            graphics.fill(middle - 21, centre + 12, middle + 21, centre + 16, 0xC0101418);
            graphics.fill(middle - 20, centre + 13, middle - 20 + 40 * state.reload() / 100, centre + 15, 0xFFFFFFFF);
        }
        if (System.currentTimeMillis() - hitAt < 180) {
            for (int i = 3; i < 7; i++) {
                for (int side = 0; side < 4; side++) {
                    int px = middle + (side % 2 == 0 ? i : -i);
                    int py = centre + (side < 2 ? i : -i);
                    graphics.fill(px, py, px + 1, py + 1, 0xFFFFFFFF);
                }
            }
        }
    }

    /** Eğilince nişan alınır; nişancıda dürbün gibi yaklaşır. */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        Gun gun = GunItem.of(event.getPlayer().getMainHandItem());
        if (state.on() && gun != null && event.getPlayer().isShiftKeyDown()) {
            event.setNewFovModifier(event.getNewFovModifier() * (gun == Gun.SNIPER ? 0.25F : 0.75F));
        }
    }
}
