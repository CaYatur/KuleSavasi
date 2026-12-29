package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.gun.Attachment;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.gun.ArmorPlateItem;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.gun.ThrowableItem;
import com.cayadev.kulesavasi.item.ModItems;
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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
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
 * - Kalkan ve mermi panelleri (GunPanel)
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

    private static final Identifier SCOPE_4X = KuleSavasi.id("textures/fx/scope_4x.png");
    private static final Identifier SCOPE_8X = KuleSavasi.id("textures/fx/scope_8x.png");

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

    // Alt paneller
    private static final int HINT_TICKS = 100;
    /** Tuş ipucu her silah için bir kez gösterilir. */
    private static final Set<Gun> hinted = java.util.EnumSet.noneOf(Gun.class);
    /** Panel saati; oyuncu yeniden doğunca sıfırlanmaz. */
    private static int clock;
    private static float lastPoints;
    private static float ghost;
    private static int ghostWait;
    private static float hurt;
    private static Gun shownGun;
    private static int lastReserve;
    private static int gained;
    private static int gainedAt = -1000;
    private static int drawnAt = -1000;

    private GunHud() {
    }

    static boolean isReloading() {
        return state.reload() >= 0;
    }

    static GunPayload state() {
        return state;
    }

    static void update(GunPayload next) {
        GunPayload before = state;
        state = next;
        GunAnimator.serverState(before, next);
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
            case CombatEventPayload.KIND_SHOT_FX -> GunFx.shot(payload);
            case CombatEventPayload.KIND_BULLET_HOLE -> {
                BulletHoleDecals.add(payload);
                GunFx.impact(payload);
            }
            default -> {
            }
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
        hinted.clear();
        hitTicks = 0;
        KILLFEED.clear();
        DAMAGE_ARCS.clear();
        multiKillTicks = 0;
        flashTicks = 0;
        flashIntensity = 0F;
        GunAnimator.clear();
        GunFx.clear();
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
        tickPanels(lp);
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
        float ads = GunAnimator.ads();

        // 1. 4x/8x Keskin Nişancı Dürbün Kaplaması
        boolean first = mc.options.getCameraType().isFirstPerson();
        if (first && held != null && st != null && st.optic().scopeOverlay() && ads > 0.85F) {
            renderScope(g, w, h, st, ads);
        } else if (held != null && ads < 0.45F && !isReloading()) {
            // 2. Dinamik CS Nişangâhı (ADS'de gizlenir)
            renderDynamicCrosshair(g, w, h, player, held, st, 1.0F - ads / 0.45F);
        }

        // 3. Yönlü Hasar Göstergesi (CoD kırmızı yay)
        renderDamageArcs(g, player, mx, my);

        // 4. 4 Kademeli CoD Hitmarker
        if (hitTicks > 0) {
            renderHitmarker(g, w, h, pt);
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

        // 6. Kalkan savaş boyunca sabit yerinde, mermi yalnız silah veya bomba tutarken
        if (!player.isSpectator()) {
            float time = clock + pt;
            if (state.on()) {
                GunPanel.shield(g, font, w, h, state.shield(), ghost, state.down(), hurt, time);
            }
            renderAmmo(g, font, w, h, player, heldStack, held, st, time);
        }

        // 7. CS2 Flaş Bombası Beyazlatması (en üstte!)
        if (flashTicks > 0 && flashIntensity > 0.02F) {
            float ratio = (float) flashTicks / Math.max(1, flashMaxTicks);
            float alphaF = flashIntensity * Math.min(1.0F, ratio * 1.45F);
            int alpha = Math.clamp((int) (alphaF * 255), 0, 255);
            g.fill(0, 0, w, h, (alpha << 24) | 0xFFFFFF);
        }
    }

    /** Ekranın tam ortasına göre dikdörtgen; yarım noktalar kaymaz. */
    private static void bar(GuiGraphicsExtractor g, int w, int h, float x, float y, int bw, int bh, int color) {
        g.pose().pushMatrix();
        g.pose().translate(w / 2F + x, h / 2F + y);
        g.fill(0, 0, bw, bh, color);
        g.pose().popMatrix();
    }

    /** Çizgilerin arası, sunucunun mermiyi dağıtacağı gerçek dairedir. */
    private static void renderDynamicCrosshair(GuiGraphicsExtractor g, int w, int h, LocalPlayer player, Gun gun, GunState st, float alphaF) {
        int a = Math.clamp((int) (alphaF * 225), 0, 255);
        int col = (a << 24) | (st.hasLaser() ? 0xFF4444 : 0xF0FFF0);
        int sh = (a / 2) << 24;
        double fov = Math.toRadians(Minecraft.getInstance().options.fov().get());
        double radius = Math.tan(Math.toRadians(GunAnimator.spread(player, gun, st))) / Math.tan(fov / 2) * h / 2;
        float gap = (float) Math.clamp(radius, 2, h * .3);
        int len = gun.weaponClass() == Gun.WeaponClass.SHOTGUN ? 4 : 6;
        for (int pass = 0; pass < 2; pass++) {
            float o = pass == 0 ? 1 : 0;
            int e = pass == 0 ? 2 : 0;
            int c = pass == 0 ? sh : col;
            bar(g, w, h, -gap - len - o, -.5F - o, len + e, 1 + e, c);
            bar(g, w, h, gap - o, -.5F - o, len + e, 1 + e, c);
            bar(g, w, h, -.5F - o, -gap - len - o, 1 + e, len + e, c);
            bar(g, w, h, -.5F - o, gap - o, 1 + e, len + e, c);
        }
        bar(g, w, h, -.5F, -.5F, 1, 1, col);
    }

    private static void renderHitmarker(GuiGraphicsExtractor g, int w, int h, float pt) {
        boolean kill = hitTier == CombatEventPayload.HIT_KILL;
        int rgb = switch (hitTier) {
            case CombatEventPayload.HIT_SHIELD_BREAK -> 0x38D4FF;
            case CombatEventPayload.HIT_HEADSHOT -> 0xFFB82E;
            case CombatEventPayload.HIT_KILL -> 0xFF2B2B;
            default -> 0xFFFFFF;
        };
        float total = kill ? 16 : 11;
        float life = Math.clamp((hitTicks - pt) / total, 0F, 1F);
        // İsabet anında dışa açılır, sonra toplanıp söner.
        float open = 4 + (kill ? 5 : 3) * life * life;
        int color = (int) (255 * Math.min(1, life * 2.2F)) << 24 | rgb;
        int length = kill ? 8 : 6;
        for (int i = 0; i < length; i++) {
            float d = open + i;
            int t = kill ? 2 : 1;
            bar(g, w, h, -d - .5F, -d - .5F, t, t, color);
            bar(g, w, h, d - .5F, -d - .5F, t, t, color);
            bar(g, w, h, -d - .5F, d - .5F, t, t, color);
            bar(g, w, h, d - .5F, d - .5F, t, t, color);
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

    private static float shownReload(Gun held, GunState st) {
        return held.shellByShell() ? (float) st.loaded() / Math.max(1, st.effectiveClip(held)) : GunAnimator.reloadProgress();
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

    /** Elde silah, bomba veya zırh plakası varsa sağ alttaki panel; eldeki başka bir şeyse veya el boşsa hiçbir şey. */
    private static void renderAmmo(GuiGraphicsExtractor g, Font font, int w, int h, LocalPlayer player, ItemStack stack, Gun held, GunState st, float time) {
        if (held == null) {
            if (stack.getItem() instanceof ThrowableItem || stack.getItem() instanceof ArmorPlateItem) {
                GunPanel.gear(g, font, w, h, stack.getHoverName().getString(), player.getAbilities().instabuild ? -1 : stack.getCount());
            }
            return;
        }
        boolean endless = player.getAbilities().instabuild || state.loaded() >= 0 && state.clips() < 0;
        GunPanel.gun(g, font, w, h, new GunPanel.Ammo(stack.getHoverName().getString(), GunUi.tr("kulesavasi.firemode." + st.fireMode().key()), held, st,
                endless ? -1 : reserve(player, held), isReloading() ? shownReload(held, st) : -1F, gained, time - gainedAt,
                KuleClient.RELOAD.getTranslatedKeyMessage().getString()), time);
        float age = time - drawnAt;
        if (age < HINT_TICKS) {
            GunPanel.hints(g, font, w, h, GunUi.tr("kulesavasi.hud.keys", KuleClient.REFIT.getTranslatedKeyMessage().getString(),
                    KuleClient.FIRE_MODE.getTranslatedKeyMessage().getString()), Math.min(1, (HINT_TICKS - age) / 15F));
        }
    }

    private static int reserve(LocalPlayer player, Gun gun) {
        return player.getInventory().countItem(gun.isLauncher() ? ModItems.RPG_ROCKET.get() : ModItems.CLIP.get());
    }

    /** Panellerin akıcı kısmı: kalkanın eriyen parçası, yeni gelen şarjör ve tuş ipucunun süresi. */
    private static void tickPanels(LocalPlayer player) {
        clock++;
        if (player == null) {
            shownGun = null;
            return;
        }
        float points = state.shield();
        if (points < lastPoints) {
            hurt = 1;
            ghostWait = 8;
        }
        lastPoints = points;
        hurt = Math.max(0, hurt - .12F);
        if (ghostWait > 0) {
            ghostWait--;
        } else {
            ghost = Math.max(points, ghost - 4);
        }
        ghost = state.on() ? Math.max(ghost, points) : points;
        Gun gun = GunItem.of(player.getMainHandItem());
        int count = gun == null ? 0 : reserve(player, gun);
        if (gun != shownGun) {
            if (gun != null && hinted.add(gun)) {
                drawnAt = clock;
            } else {
                drawnAt = -1000;
            }
            gained = 0;
        } else if (gun != null && count > lastReserve) {
            gained = (clock - gainedAt < 20 ? gained : 0) + count - lastReserve;
            gainedAt = clock;
        }
        shownGun = gun;
        lastReserve = count;
    }

    /** Yuvarlak dürbün: kenarı yumuşak gölgeli, artısı tam merkezde. Dokuyu tools/silah/efekt.py üretir. */
    private static void renderScope(GuiGraphicsExtractor g, int w, int h, GunState st, float ads) {
        int size = Math.min(w, h);
        float x = (w - size) / 2F;
        float y = (h - size) / 2F;
        int edgeX = (int) Math.ceil(x) + 1;
        int edgeY = (int) Math.ceil(y) + 1;
        g.fill(0, 0, edgeX, h, 0xFF000000);
        g.fill(w - edgeX, 0, w, h, 0xFF000000);
        if (y > 0) {
            g.fill(0, 0, w, edgeY, 0xFF000000);
            g.fill(0, h - edgeY, w, h, 0xFF000000);
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.blit(RenderPipelines.GUI_TEXTURED, st.optic() == Attachment.Optic.SCOPE_8X ? SCOPE_8X : SCOPE_4X, 0, 0, 0F, 0F, size, size, size, size);
        g.pose().popMatrix();
        // Göz dürbüne yaklaşırken karanlıktan açılır
        int dark = Math.clamp((int) ((1 - (ads - .85F) / .15F) * 255), 0, 255);
        if (dark > 4) {
            g.fill(0, 0, w, h, dark << 24);
        }
    }
}
