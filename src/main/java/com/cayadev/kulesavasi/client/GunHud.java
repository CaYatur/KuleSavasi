package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.gun.ArmorPlateItem;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.gun.ThrowableItem;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.item.ModParticles;
import com.cayadev.kulesavasi.net.CombatEventPayload;
import com.cayadev.kulesavasi.net.GlowPayload;
import com.cayadev.kulesavasi.net.GunPayload;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * CoD / CS2 Seviyesi FPS Savaş HUD'u:
 * - 4 Kademeli CoD Hitmarker (Gövde beyaz, Kalkan kırılma mavi, Kafa altın-kırmızı, Öldürme kalın kırmızı X)
 * - Sağ Üst Killfeed ([Öldüren] [Silah 🎯] [Ölen]) + Çoklu Öldürme Bannerı
 * - Yönlü Hasar Göstergesi (CoD kırmızı yay)
 * - CS2 Flaş Bombası Beyazlatma
 * - Modern Silah HUD'u (yalnız silah/bomba/zırh plakası tutarken görünür!)
 * - 4x/8x Keskin Nişancı Dürbün Kaplaması + Dinamik CS Nişangâhı
 */
public final class GunHud {
    private record KillEntry(String killer, String victim, String weaponKey, boolean headshot, int killerRgb, int victimRgb, int ticksLeft) {
        KillEntry ticked() {
            return new KillEntry(killer, victim, weaponKey, headshot, killerRgb, victimRgb, ticksLeft - 1);
        }
    }

    private record DamageArc(double attackerX, double attackerZ, int ticksLeft, int maxTicks) {
        DamageArc ticked() {
            return new DamageArc(attackerX, attackerZ, ticksLeft - 1, maxTicks);
        }
    }

    private static GunPayload state = GunPayload.OFF;
    private static final Set<Integer> GLOW = new HashSet<>();

    // 4-Tier Hitmarker
    private static int hitTier = CombatEventPayload.HIT_BODY;
    private static int hitTicks = 0;

    // Killfeed + Multi-kill
    private static final Deque<KillEntry> KILLFEED = new ArrayDeque<>();
    private static int multiKillCount = 0;
    private static int multiKillTicks = 0;

    // Yönlü Hasar Yayı
    private static final List<DamageArc> DAMAGE_ARCS = new ArrayList<>();

    // CS2 Flaş Bombası
    private static float flashIntensity = 0F;
    private static int flashTicks = 0;
    private static int flashMaxTicks = 1;

    private GunHud() {
    }

    static boolean isReloading() {
        return state.reload() >= 0;
    }

    static float reloadProgress() {
        return state.reload() < 0 ? 0F : Math.clamp(state.reload() / 100.0F, 0F, 1F);
    }

    static void update(GunPayload next) {
        state = next;
    }

    static void glow(GlowPayload payload) {
        GLOW.clear();
        GLOW.addAll(payload.ids());
    }

    static void handleCombatEvent(CombatEventPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        switch (payload.kind()) {
            case CombatEventPayload.KIND_HITMARKER -> {
                hitTier = payload.intA();
                hitTicks = hitTier == CombatEventPayload.HIT_KILL ? 16 : 11;
            }
            case CombatEventPayload.KIND_DAMAGE_DIR -> {
                DAMAGE_ARCS.add(new DamageArc(payload.floatA(), payload.floatB(), 26, 26));
                if (DAMAGE_ARCS.size() > 6) {
                    DAMAGE_ARCS.remove(0);
                }
            }
            case CombatEventPayload.KIND_KILLFEED -> {
                KILLFEED.addFirst(new KillEntry(payload.strA(), payload.strB(), payload.strC(),
                        payload.intA() != 0, payload.intB(), payload.intC(), 110));
                while (KILLFEED.size() > 5) {
                    KILLFEED.removeLast();
                }
                int mk = (int) payload.floatA();
                if (mk >= 2 && mc.player != null && mc.player.getScoreboardName().equals(payload.strA())) {
                    multiKillCount = mk;
                    multiKillTicks = 55;
                }
            }
            case CombatEventPayload.KIND_FLASH -> {
                float intensity = payload.floatA();
                int ticks = Math.max(15, payload.intA());
                if (intensity >= flashIntensity * 0.8F || flashTicks <= 0) {
                    flashIntensity = Math.clamp(intensity, 0F, 1F);
                    flashTicks = ticks;
                    flashMaxTicks = ticks;
                }
            }
            case CombatEventPayload.KIND_SHOT_FX -> spawnShotFx(payload);
            case CombatEventPayload.KIND_BULLET_HOLE -> BulletHoleDecals.add(payload);
            default -> {
            }
        }
    }

    private static void spawnShotFx(CombatEventPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 start = new Vec3(p.floatA(), p.floatB(), p.floatC());
        Vec3 end = new Vec3(p.floatD(), p.floatE(), p.floatF());
        Vec3 diff = end.subtract(start);
        double len = diff.length();
        // İzli mermi (BulletTracerParticle)
        if (len > 1.5) {
            Vec3 dir = diff.normalize();
            int count = Math.min(10, Math.max(3, (int) (len / 7.0)));
            for (int i = 1; i <= count; i++) {
                double t = (i / (double) (count + 1)) * len;
                level.addParticle(ModParticles.BULLET_TRACER.get(),
                        start.x + dir.x * t, start.y + dir.y * t, start.z + dir.z * t,
                        dir.x * 1.4, dir.y * 1.4, dir.z * 1.4);
            }
        }
        // Fiziksel fırlayan pirinç kovan (ShellCasingParticle)
        Entity shooter = level.getEntity(p.intA());
        if (shooter != null) {
            Vec3 look = shooter.getLookAngle();
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
            double sx = start.x - look.x * 0.45 + right.x * 0.16;
            double sy = start.y + 0.04;
            double sz = start.z - look.z * 0.45 + right.z * 0.16;
            double vx = right.x * (0.14 + level.getRandom().nextDouble() * 0.08) - look.x * 0.04;
            double vy = 0.14 + level.getRandom().nextDouble() * 0.07;
            double vz = right.z * (0.14 + level.getRandom().nextDouble() * 0.08) - look.z * 0.04;
            level.addParticle(ModParticles.SHELL_CASING.get(), sx, sy, sz, vx, vy, vz);
        }
    }

    static void clearBattleOverlays() {
        KILLFEED.clear();
        DAMAGE_ARCS.clear();
        multiKillTicks = 0;
        flashTicks = 0;
        flashIntensity = 0F;
    }

    static void clear() {
        state = GunPayload.OFF;
        GLOW.clear();
        hitTicks = 0;
        KILLFEED.clear();
        DAMAGE_ARCS.clear();
        multiKillTicks = 0;
        flashTicks = 0;
        flashIntensity = 0F;
        GunAnimator.clear();
    }

    public static boolean glows(Entity entity) {
        return GLOW.contains(entity.getId());
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        LocalPlayer lp = Minecraft.getInstance().player;
        if (lp == null || lp.isDeadOrDying() || lp.isSpectator()) {
            flashTicks = 0;
            flashIntensity = 0F;
            DAMAGE_ARCS.clear();
        }
        if (hitTicks > 0) {
            hitTicks--;
        }
        if (multiKillTicks > 0) {
            multiKillTicks--;
        }
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (!KILLFEED.isEmpty()) {
            List<KillEntry> next = new ArrayList<>();
            for (KillEntry e : KILLFEED) {
                KillEntry t = e.ticked();
                if (t.ticksLeft() > 0) {
                    next.add(t);
                }
            }
            KILLFEED.clear();
            KILLFEED.addAll(next);
        }
        if (!DAMAGE_ARCS.isEmpty()) {
            Iterator<DamageArc> it = DAMAGE_ARCS.iterator();
            List<DamageArc> next = new ArrayList<>();
            while (it.hasNext()) {
                DamageArc a = it.next().ticked();
                if (a.ticksLeft() > 0) {
                    next.add(a);
                }
            }
            DAMAGE_ARCS.clear();
            DAMAGE_ARCS.addAll(next);
        }
    }

    @SubscribeEvent
    public static void onCrosshair(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && GunItem.of(player.getMainHandItem()) != null) {
            event.setCanceled(true);
        }
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        int mx = w / 2;
        int my = h / 2;
        Font font = mc.font;
        float pt = delta.getGameTimeDeltaPartialTick(false);

        ItemStack heldStack = player.getMainHandItem();
        Gun held = GunItem.of(heldStack);
        GunState st = held == null ? null : GunItem.state(heldStack);
        float ads = GunAnimator.ads(pt);

        // 1. 4x/8x Keskin Nişancı Dürbün Kaplaması
        if (held != null && st != null && st.optic().scopeOverlay() && ads > 0.85F) {
            renderSniperScope(g, w, h, mx, my);
        } else if (held != null && ads < 0.45F && !isReloading()) {
            // 2. Dinamik CS Nişangâhı (ADS'de gizlenir)
            renderDynamicCrosshair(g, mx, my, held, st, pt, 1.0F - ads / 0.45F);
        }

        // 3. Yönlü Hasar Göstergesi (CoD kırmızı yay)
        renderDamageArcs(g, player, mx, my);

        // 4. 4 Kademeli CoD Hitmarker
        if (hitTicks > 0) {
            renderHitmarker(g, mx, my);
        }

        // 5. Sağ Üst Killfeed + Çoklu Öldürme Bannerı
        renderKillfeed(g, font, w);
        if (multiKillTicks > 0) {
            String key = multiKillCount == 2 ? "kulesavasi.multikill.double"
                    : multiKillCount == 3 ? "kulesavasi.multikill.triple" : "kulesavasi.multikill.unstoppable";
            Component banner = Component.translatable(key);
            int alpha = Math.min(255, multiKillTicks * 12);
            g.centeredText(font, banner, mx, h / 4, (alpha << 24) | 0xFFD84A);
        }

        // 6. Modern Silah / Bomba / Zırh Plakası HUD'u (yalnız elde tutarken!)
        boolean holdingGear = held != null || heldStack.getItem() instanceof ThrowableItem || heldStack.getItem() instanceof ArmorPlateItem;
        if (holdingGear || (state.on() && state.shield() < 100)) {
            renderBottomRightHud(g, font, w, h, player, heldStack, held, st);
        }

        // 7. CS2 Flaş Bombası Beyazlatması (en üstte!)
        if (flashTicks > 0 && flashIntensity > 0.02F) {
            float ratio = (float) flashTicks / Math.max(1, flashMaxTicks);
            float alphaF = flashIntensity * Math.min(1.0F, ratio * 1.45F);
            int alpha = Math.clamp((int) (alphaF * 255), 0, 255);
            g.fill(0, 0, w, h, (alpha << 24) | 0xFFFFFF);
        }
    }

    private static void renderDynamicCrosshair(GuiGraphicsExtractor g, int mx, int my, Gun gun, GunState st, float pt, float alphaF) {
        int a = Math.clamp((int) (alphaF * 225), 0, 255);
        int col = (a << 24) | (st != null && st.hasLaser() ? 0xFF4444 : 0xF0FFF0);
        int sh = ((a / 2) << 24) | 0x000000;
        float spread = GunAnimator.dynamicSpread(pt);
        int gap = Math.max(3, Math.min(28, (int) (3 + spread * 14)));
        int len = gun.weaponClass() == Gun.WeaponClass.SHOTGUN ? 4 : 6;
        // Sol, Sağ, Üst, Alt kollar + merkez nokta
        g.fill(mx - gap - len - 1, my - 1, mx - gap + 1, my + 2, sh);
        g.fill(mx - gap - len, my, mx - gap, my + 1, col);
        g.fill(mx + gap, my - 1, mx + gap + len + 2, my + 2, sh);
        g.fill(mx + gap + 1, my, mx + gap + len + 1, my + 1, col);
        g.fill(mx - 1, my - gap - len - 1, mx + 2, my - gap + 1, sh);
        g.fill(mx, my - gap - len, mx + 1, my - gap, col);
        g.fill(mx - 1, my + gap, mx + 2, my + gap + len + 2, sh);
        g.fill(mx, my + gap + 1, mx + 1, my + gap + len + 1, col);
        g.fill(mx, my, mx + 1, my + 1, col);
    }

    private static void renderHitmarker(GuiGraphicsExtractor g, int mx, int my) {
        int color = switch (hitTier) {
            case CombatEventPayload.HIT_SHIELD_BREAK -> 0xFF38D4FF;
            case CombatEventPayload.HIT_HEADSHOT -> 0xFFFFB82E;
            case CombatEventPayload.HIT_KILL -> 0xFFFF2B2B;
            default -> 0xFFFFFFFF;
        };
        int thick = hitTier == CombatEventPayload.HIT_KILL ? 2 : 1;
        int start = 4;
        int end = hitTier == CombatEventPayload.HIT_KILL ? 12 : 9;
        for (int i = start; i <= end; i++) {
            g.fill(mx - i, my - i, mx - i + thick, my - i + thick, color);
            g.fill(mx + i, my - i, mx + i + thick, my - i + thick, color);
            g.fill(mx - i, my + i, mx - i + thick, my + i + thick, color);
            g.fill(mx + i, my + i, mx + i + thick, my + i + thick, color);
        }
    }

    private static void renderDamageArcs(GuiGraphicsExtractor g, LocalPlayer player, int mx, int my) {
        for (DamageArc arc : DAMAGE_ARCS) {
            double dx = arc.attackerX() - player.getX();
            double dz = arc.attackerZ() - player.getZ();
            double worldYaw = Math.toDegrees(Math.atan2(-dx, dz));
            double relDeg = Mth.wrapDegrees(worldYaw - player.getYRot());
            double rad = Math.toRadians(relDeg);
            float alphaF = (float) arc.ticksLeft() / Math.max(1, arc.maxTicks());
            int a = Math.clamp((int) (alphaF * 220), 0, 220);
            int col = (a << 24) | 0xFF2828;
            int radius = 44;
            for (int step = -3; step <= 3; step++) {
                double sr = rad + Math.toRadians(step * 4.5);
                int px = mx + (int) (Math.sin(sr) * radius);
                int py = my - (int) (Math.cos(sr) * radius);
                g.fill(px - 2, py - 2, px + 3, py + 3, col);
            }
        }
    }

    private static void renderKillfeed(GuiGraphicsExtractor g, Font font, int w) {
        int y = 8;
        for (KillEntry e : KILLFEED) {
            String weaponLabel = Component.translatable("item.kulesavasi.gun_" + e.weaponKey()).getString();
            if (weaponLabel.startsWith("item.kulesavasi.")) {
                weaponLabel = Component.translatable("item.kulesavasi." + e.weaponKey()).getString();
            }
            String mid = " [" + weaponLabel + (e.headshot() ? " 🎯" : "") + "] ";
            int kw = font.width(e.killer());
            int mw = font.width(mid);
            int vw = font.width(e.victim());
            int totalW = kw + mw + vw + 12;
            int x = w - totalW - 8;
            int alpha = Math.min(255, e.ticksLeft() * 10);
            int bgA = Math.min(175, alpha * 2 / 3);
            g.fill(x, y, x + totalW, y + 13, (bgA << 24) | 0x0C1018);
            g.text(font, e.killer(), x + 6, y + 3, (alpha << 24) | (e.killerRgb() & 0xFFFFFF), true);
            g.text(font, mid, x + 6 + kw, y + 3, (alpha << 24) | (e.headshot() ? 0xFFCC33 : 0xD0D8E0), false);
            g.text(font, e.victim(), x + 6 + kw + mw, y + 3, (alpha << 24) | (e.victimRgb() & 0xFFFFFF), true);
            y += 15;
        }
    }

    private static void renderBottomRightHud(GuiGraphicsExtractor g, Font font, int w, int h, LocalPlayer player,
                                             ItemStack heldStack, Gun held, GunState st) {
        int boxW = 166;
        int boxH = held != null ? 54 : 30;
        int x = w - boxW - 10;
        int y = h - boxH - 10;

        g.fill(x, y, x + boxW, y + boxH, 0xB80B1018);
        g.fill(x, y, x + boxW, y + 2, 0xFF38C4FF);

        // Kalkan çubuğu (savaşta)
        if (state.on()) {
            int sBarY = y - 10;
            g.fill(x, sBarY, x + boxW, sBarY + 7, 0xB80B1018);
            int fillW = (int) (boxW * Math.clamp(state.shield() / 100.0F, 0F, 1F));
            int sCol = state.down() > 0 ? 0xFFFF4040 : state.shield() > 35 ? 0xFF38D4FF : 0xFFFFA838;
            g.fill(x, sBarY, x + fillW, sBarY + 7, sCol);
        }

        if (held != null && st != null) {
            // Silah adı + Ateş Modu rozeti
            String name = heldStack.getHoverName().getString();
            String mode = Component.translatable("kulesavasi.firemode." + st.fireMode().key()).getString();
            g.text(font, name, x + 7, y + 6, 0xFFFFFFFF, true);
            int mw = font.width(mode) + 6;
            g.fill(x + boxW - mw - 6, y + 5, x + boxW - 6, y + 15, 0xFF1F2D42);
            g.text(font, mode, x + boxW - mw - 3, y + 6, 0xFF5CE0FF, false);

            // Mermi sayacı: loaded+1 / reserve
            String magText = st.chambered() ? (st.loaded() + "+1") : String.valueOf(st.loaded());
            int reserve = held.isLauncher()
                    ? player.getInventory().countItem(ModItems.RPG_ROCKET.get())
                    : player.getInventory().countItem(ModItems.CLIP.get());
            String reserveText = reserve < 0 || player.getInventory().countItem(ModItems.INFINITE_AMMO.get()) > 0 ? "∞" : String.valueOf(reserve);
            String ammoStr = magText + " / " + st.effectiveClip(held) + "   [" + reserveText + "]";
            int ammoCol = st.totalRounds() == 0 ? 0xFFFF4444 : st.loaded() <= st.effectiveClip(held) / 4 ? 0xFFFFB838 : 0xFFFFFFFF;
            g.text(font, ammoStr, x + 7, y + 20, ammoCol, true);

            // Doldurma ilerleme çubuğu
            if (isReloading()) {
                int barY = y + 32;
                g.fill(x + 7, barY, x + boxW - 7, barY + 4, 0xFF202834);
                g.fill(x + 7, barY, x + 7 + (int) ((boxW - 14) * reloadProgress()), barY + 4, 0xFFFFC845);
            } else {
                // Aktif eklentiler + kısayollar
                String hints = Component.translatable("kulesavasi.hud.gun_keys").getString();
                g.text(font, hints, x + 7, y + 38, 0xFF8EA0B8, false);
            }
        } else {
            g.text(font, heldStack.getHoverName(), x + 7, y + 6, 0xFFFFFFFF, true);
            g.text(font, Component.translatable("kulesavasi.hud.item_count", heldStack.getCount()), x + 7, y + 18, 0xFF9AC8FF, false);
        }
    }

    private static void renderSniperScope(GuiGraphicsExtractor g, int w, int h, int mx, int my) {
        LocalPlayer p = Minecraft.getInstance().player;
        float sway = p != null ? Mth.sin((p.tickCount) * 0.09F) * 1.5F : 0F;
        my = my + (int) sway;
        int r = Math.min(w, h) * 42 / 100;
        int dark = 0xF206080C;
        g.fill(0, 0, w, my - r, dark);
        g.fill(0, my + r, w, h, dark);
        g.fill(0, my - r, mx - r, my + r, dark);
        g.fill(mx + r, my - r, w, my + r, dark);
        // Keskin mil-dot artı nişangâh
        g.fill(mx - r, my, mx + r, my + 1, 0xD0101010);
        g.fill(mx, my - r, mx + 1, my + r, 0xD0101010);
        g.fill(mx - 1, my - 1, mx + 2, my + 2, 0xFFFF2424);
        for (int step = 20; step < r - 10; step += 20) {
            g.fill(mx - step, my - 3, mx - step + 1, my + 4, 0xC0101010);
            g.fill(mx + step, my - 3, mx + step + 1, my + 4, 0xC0101010);
            g.fill(mx - 3, my + step, mx + 4, my + step + 1, 0xC0101010);
        }
    }
}
