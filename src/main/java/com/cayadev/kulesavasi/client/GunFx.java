package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.item.ModParticles;
import com.cayadev.kulesavasi.item.ModSounds;
import com.cayadev.kulesavasi.net.CombatEventPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Matrix4f;

/**
 * Atışın dünyadaki izi: ses (yakın, uzak, yankı), kovan, namlu dumanı, uçan mermi izi, çarpma tozu ve sesi,
 * yanından geçen merminin vınlaması. Oyuncunun kendi atışı beklemeden, başkalarınınki sunucudan gelince üretilir.
 */
public final class GunFx {
    private static final Identifier TRACER = KuleSavasi.id("textures/fx/tracer.png");
    private static final Identifier GLOW = KuleSavasi.id("textures/fx/glow.png");
    /** Mermi izinin hızı, blok/saniye. Gerçek mermiden yavaştır ki göz yakalasın. */
    private static final double TRACER_SPEED = 260;
    private static final double SOUND_SPEED = 340;
    private static final int MAX_TRACERS = 96;

    private record Tracer(Vec3 from, Vec3 dir, double length, long born, float width) {
    }

    private record Flash(Vec3 at, long born, float size, int variant) {
    }

    private record Later(SoundEvent sound, Vec3 at, float volume, float pitch, long due) {
    }

    private static final List<Tracer> TRACERS = new ArrayList<>();
    private static final List<Flash> FLASHES = new ArrayList<>();
    private static final List<Later> LATER = new ArrayList<>();
    private static long lastWhiz;

    private GunFx() {
    }

    static void clear() {
        TRACERS.clear();
        FLASHES.clear();
        LATER.clear();
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    // --- Oyuncunun kendi atışı

    static void ownShot(LocalPlayer player, Gun gun, GunState state, boolean tail) {
        RandomSource random = player.getRandom();
        boolean quiet = state.suppressed() && gun.supportsSuppressor();
        local(player, ModSounds.of(gun, quiet), quiet ? .75F : 1F, .97F + random.nextFloat() * .06F);
        if (tail && !quiet) {
            tail(player, gun);
        }
        Vec3 muzzle = muzzle(player, gun);
        Vec3 look = look(player);
        int puffs = quiet ? 1 : gun.weaponClass() == Gun.WeaponClass.SHOTGUN || gun.weaponClass() == Gun.WeaponClass.SNIPER ? 4 : gun.isLauncher() ? 10 : 1;
        for (int i = 0; i < puffs; i++) {
            add(ModParticles.GUN_SMOKE.get(), muzzle.add(look.scale(i * .12)), look.scale(.05 + random.nextDouble() * .08).add(jitter(random, .012)));
        }
        if (gun.isLauncher()) {
            // Arkadan çıkan geri püskürtme
            Vec3 back = player.getEyePosition().subtract(look.scale(.9));
            for (int i = 0; i < 14; i++) {
                add(ModParticles.GUN_SMOKE.get(), back.add(jitter(random, .15)), look.scale(-.35 - random.nextDouble() * .3).add(jitter(random, .06)));
            }
        }
    }

    /** Taramanın son mermisinden veya tek atıştan sonra yayılan yankı: açıkta uzun, kapalı yerde kısa. */
    static void tail(LocalPlayer player, Gun gun) {
        boolean heavy = switch (gun.weaponClass()) {
            case PISTOL, SMG -> false;
            default -> true;
        };
        boolean open = player.level().canSeeSky(player.blockPosition().above());
        local(player, open ? (heavy ? ModSounds.TAIL_HEAVY.get() : ModSounds.TAIL_LIGHT.get()) : ModSounds.TAIL_INDOOR.get(),
                heavy ? .8F : .6F, .95F + player.getRandom().nextFloat() * .1F);
    }

    static void local(LocalPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    static Vec3 look(LocalPlayer player) {
        return Vec3.directionFromRotation(player.getXRot(), player.getYRot());
    }

    private static Vec3 right(LocalPlayer player) {
        return Vec3.directionFromRotation(0, player.getYRot() + 90);
    }

    /** Ekranda görünen namlunun dünyadaki yeri. */
    private static Vec3 muzzle(LocalPlayer player, Gun gun) {
        float ads = GunAnimator.ads();
        Vec3 look = look(player);
        Vec3 right = right(player);
        Vec3 up = right.cross(look);
        double reach = gun.sidearm() ? .55 : gun == Gun.VECTOR || gun == Gun.MP5 ? .72 : .92;
        return player.getEyePosition().add(look.scale(reach)).add(right.scale(.13 * (1 - ads))).add(up.scale(-.13 + .05 * ads));
    }

    /** Kovanı ekrandaki kovan atma deliğinden sağa savurur. */
    static void ejectOwn(LocalPlayer player, Gun gun) {
        if (gun.isLauncher()) {
            return;
        }
        RandomSource random = player.getRandom();
        float ads = GunAnimator.ads();
        Vec3 look = look(player);
        Vec3 right = right(player);
        Vec3 up = right.cross(look);
        Vec3 at = player.getEyePosition().add(look.scale(.42)).add(right.scale(.17 - .12 * ads)).add(up.scale(-.12 + .05 * ads));
        Vec3 speed = right.scale(.13 + random.nextDouble() * .06).add(up.scale(.10 + random.nextDouble() * .06))
                .add(look.scale(-.02 + random.nextDouble() * .04)).add(player.getDeltaMovement().multiply(1, 0, 1));
        add(casing(gun), at, speed);
    }

    private static ParticleOptions casing(Gun gun) {
        return gun == Gun.SHOTGUN ? ModParticles.SHELL_HULL.get() : ModParticles.SHELL_CASING.get();
    }

    // --- Sunucudan gelen atış

    static void shot(CombatEventPayload p) {
        ClientLevel level = mc().level;
        LocalPlayer player = mc().player;
        Gun gun = Gun.parse(p.strA());
        if (level == null || player == null || gun == null) {
            return;
        }
        boolean own = p.intA() == player.getId();
        boolean quiet = p.intB() != 0;
        Vec3 from = new Vec3(p.floatA(), p.floatB(), p.floatC());
        Vec3 to = new Vec3(p.floatD(), p.floatE(), p.floatF());
        Vec3 start = own ? muzzle(player, gun) : from;
        Vec3 way = to.subtract(start);
        double length = way.length();
        if (length > 2 && !gun.isLauncher()) {
            TRACERS.add(new Tracer(start, way.scale(1 / length), length, System.nanoTime(), gun.weaponClass() == Gun.WeaponClass.SNIPER ? .05F : quiet ? .018F : .03F));
            while (TRACERS.size() > MAX_TRACERS) {
                TRACERS.remove(0);
            }
        }
        if (own) {
            return;
        }

        Vec3 ear = player.getEyePosition();
        double distance = ear.distanceTo(from);
        RandomSource random = level.getRandom();
        float pitch = .96F + random.nextFloat() * .08F;
        long delay = (long) (distance / SOUND_SPEED * 1000);
        if (quiet) {
            later(ModSounds.of(gun, true), from, 2.2F, pitch, delay);
        } else {
            if (distance < 72) {
                later(ModSounds.of(gun, false), from, 4.5F, pitch, delay);
            }
            if (distance > 26) {
                // Uzaklaştıkça tiz kaybolur, geriye gümbürtü kalır.
                float rise = (float) Math.min(1, (distance - 26) / 30);
                later(ModSounds.distantOf(gun), from, 12F * (.35F + .65F * rise), pitch, delay);
            }
        }
        if (!quiet && distance < 128) {
            FLASHES.add(new Flash(from, System.nanoTime(), gun.weaponClass() == Gun.WeaponClass.SHOTGUN || gun.weaponClass() == Gun.WeaponClass.SNIPER ? .42F : .28F, random.nextInt(4)));
        }
        if (distance < 40) {
            Vec3 dir = way.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : way.normalize();
            add(ModParticles.GUN_SMOKE.get(), from, dir.scale(.08).add(jitter(random, .01)));
            if (!gun.isLauncher()) {
                Vec3 side = dir.cross(new Vec3(0, 1, 0));
                side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
                add(casing(gun), from.subtract(dir.scale(.45)).add(side.scale(.12)),
                        side.scale(.12 + random.nextDouble() * .07).add(0, .13 + random.nextDouble() * .06, 0));
            }
        }
        whiz(player, from, to, gun, distance);
    }

    /** Yakından geçen mermi: başın yanındaki noktadan bir çatlama ve vınlama. */
    private static void whiz(LocalPlayer player, Vec3 from, Vec3 to, Gun gun, double distance) {
        if (gun.isLauncher() || distance < 6) {
            return;
        }
        Vec3 ear = player.getEyePosition();
        Vec3 way = to.subtract(from);
        double t = ear.subtract(from).dot(way) / Math.max(1e-6, way.lengthSqr());
        if (t < .05 || t > 1) {
            return;
        }
        Vec3 near = from.add(way.scale(t));
        double miss = near.distanceTo(ear);
        long now = System.currentTimeMillis();
        if (miss > 3.2 || now - lastWhiz < 45) {
            return;
        }
        lastWhiz = now;
        player.level().playLocalSound(near.x, near.y, near.z, ModSounds.WHIZ.get(), SoundSource.PLAYERS,
                (float) (1.0 - miss * .2), .88F + player.getRandom().nextFloat() * .28F, false);
    }

    private static void later(SoundEvent sound, Vec3 at, float volume, float pitch, long millis) {
        if (millis < 25) {
            play(sound, at, volume, pitch);
        } else {
            LATER.add(new Later(sound, at, volume, pitch, System.currentTimeMillis() + millis));
        }
    }

    private static void play(SoundEvent sound, Vec3 at, float volume, float pitch) {
        if (mc().level != null) {
            mc().level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
        }
    }

    // --- Çarpma

    enum Surface { STONE, METAL, WOOD, SOFT, GLASS }

    static Surface surface(BlockState state) {
        String name = state.getSoundType().getBreakSound().location().getPath();
        for (String word : new String[] {"glass", "ice", "amethyst"}) {
            if (name.contains(word)) {
                return Surface.GLASS;
            }
        }
        for (String word : new String[] {"metal", "iron", "copper", "anvil", "chain", "lantern", "netherite", "vault", "spawner", "gold"}) {
            if (name.contains(word)) {
                return Surface.METAL;
            }
        }
        for (String word : new String[] {"wood", "bamboo", "stem", "hyphae", "ladder", "scaffolding", "bookshelf"}) {
            if (name.contains(word)) {
                return Surface.WOOD;
            }
        }
        for (String word : new String[] {"grass", "gravel", "sand", "dirt", "mud", "snow", "wool", "moss", "soil", "crop", "leaves", "azalea", "vine", "wart", "nylium", "honey", "slime", "sponge", "root", "fungus"}) {
            if (name.contains(word)) {
                return Surface.SOFT;
            }
        }
        return Surface.STONE;
    }

    static void impact(CombatEventPayload p) {
        ClientLevel level = mc().level;
        LocalPlayer player = mc().player;
        if (level == null || player == null) {
            return;
        }
        Direction face = Direction.values()[Math.clamp(p.intA(), 0, Direction.values().length - 1)];
        BlockPos pos = new BlockPos(p.intC(), (int) Math.floor(p.floatD()), (int) Math.floor(p.floatE()));
        Vec3 at = new Vec3(p.floatA(), p.floatB(), p.floatC());
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }
        double distance = player.getEyePosition().distanceTo(at);
        boolean pellet = p.intB() == CombatEventPayload.MARK_PELLET;
        RandomSource random = level.getRandom();
        Surface surface = surface(state);
        Vec3 out = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        if (distance < 64) {
            int chips = pellet ? 3 : 7;
            BlockParticleOption chip = new BlockParticleOption(ParticleTypes.BLOCK, state);
            for (int i = 0; i < chips; i++) {
                add(chip, at.add(out.scale(.05)), out.scale(.10 + random.nextDouble() * .14).add(jitter(random, .09)).add(0, .05, 0));
            }
            if (surface != Surface.METAL && surface != Surface.GLASS) {
                for (int i = 0; i < (pellet ? 1 : 2); i++) {
                    add(ModParticles.IMPACT_DUST.get(), at.add(out.scale(.06)), out.scale(.06 + random.nextDouble() * .08).add(jitter(random, .02)));
                }
            }
            if (surface == Surface.METAL || surface == Surface.STONE && random.nextInt(3) == 0) {
                for (int i = 0; i < (surface == Surface.METAL ? 6 : 2); i++) {
                    add(ModParticles.IMPACT_SPARK.get(), at.add(out.scale(.04)), out.scale(.12 + random.nextDouble() * .16).add(jitter(random, .14)));
                }
            }
        }
        if (distance < 40 && (!pellet || random.nextInt(3) == 0)) {
            SoundEvent sound = switch (surface) {
                case METAL -> ModSounds.IMPACT_METAL.get();
                case WOOD -> ModSounds.IMPACT_WOOD.get();
                case SOFT -> ModSounds.IMPACT_SOFT.get();
                case GLASS -> ModSounds.IMPACT_GLASS.get();
                case STONE -> ModSounds.IMPACT_STONE.get();
            };
            later(sound, at, 1.6F, .9F + random.nextFloat() * .2F, (long) (distance / SOUND_SPEED * 1000));
            if ((surface == Surface.METAL || surface == Surface.STONE) && random.nextInt(9) == 0) {
                later(ModSounds.RICOCHET.get(), at, 1.4F, .85F + random.nextFloat() * .35F, 30);
            }
        }
    }

    private static Vec3 jitter(RandomSource random, double size) {
        return new Vec3((random.nextDouble() - .5) * 2 * size, (random.nextDouble() - .5) * 2 * size, (random.nextDouble() - .5) * 2 * size);
    }

    private static void add(ParticleOptions particle, Vec3 at, Vec3 speed) {
        if (mc().level != null) {
            mc().level.addParticle(particle, at.x, at.y, at.z, speed.x, speed.y, speed.z);
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (mc().level == null) {
            clear();
            return;
        }
        long now = System.currentTimeMillis();
        for (Iterator<Later> it = LATER.iterator(); it.hasNext(); ) {
            Later sound = it.next();
            if (sound.due - now < 25) {
                it.remove();
                play(sound.sound, sound.at, sound.volume, sound.pitch);
            }
        }
    }

    // --- Dünyada çizim

    @SubscribeEvent
    public static void onSubmit(SubmitCustomGeometryEvent event) {
        LocalPlayer player = mc().player;
        if (player == null) {
            return;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        long now = System.nanoTime();
        List<float[]> streaks = new ArrayList<>();
        for (Iterator<Tracer> it = TRACERS.iterator(); it.hasNext(); ) {
            Tracer t = it.next();
            double head = (now - t.born) / 1e9 * TRACER_SPEED;
            double tail = Math.max(0, head - Math.min(9, 2 + t.length * .3));
            if (tail >= t.length) {
                it.remove();
                continue;
            }
            Vec3 a = t.from.add(t.dir.scale(Math.min(head, t.length))).subtract(cam);
            Vec3 b = t.from.add(t.dir.scale(tail)).subtract(cam);
            if (a.distanceToSqr(b) < .01) {
                continue;
            }
            // Şerit hep göze dönüktür; uzaktayken kaybolmasın diye biraz genişler.
            Vec3 middle = a.add(b).scale(.5);
            Vec3 side = t.dir.cross(middle);
            side = side.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : side.normalize();
            side = side.scale(t.width * (1 + middle.length() * .035));
            streaks.add(new float[] {
                    (float) (b.x - side.x), (float) (b.y - side.y), (float) (b.z - side.z),
                    (float) (a.x - side.x), (float) (a.y - side.y), (float) (a.z - side.z),
                    (float) (a.x + side.x), (float) (a.y + side.y), (float) (a.z + side.z),
                    (float) (b.x + side.x), (float) (b.y + side.y), (float) (b.z + side.z)});
        }
        draw(pose, collector, TRACER, streaks, 0xF0FFFFFF);

        Vec3 look = look(player);
        Vec3 right = right(player);
        Vec3 up = right.cross(look);
        for (Iterator<Flash> it = FLASHES.iterator(); it.hasNext(); ) {
            Flash f = it.next();
            double life = (now - f.born) / 1e9 / .055;
            if (life >= 1) {
                it.remove();
                continue;
            }
            Vec3 at = f.at.subtract(cam);
            int alpha = (int) (255 * (1 - life * .6)) << 24;
            draw(pose, collector, KuleSavasi.id("textures/fx/flash_front_" + f.variant + ".png"), List.of(square(at, right, up, f.size)), alpha | 0xFFFFFF);
            draw(pose, collector, GLOW, List.of(square(at, right, up, f.size * 2.4)), (int) (120 * (1 - life)) << 24 | 0xFFC070);
        }

        if (GunAnimator.laserOn()) {
            // Lazerin duvardaki noktası, kameranın baktığı yerdedir.
            Vec3 eye = player.getEyePosition();
            HitResult hit = player.level().clip(new ClipContext(eye, eye.add(look.scale(64)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 at = hit.getLocation().subtract(look.scale(.03)).subtract(cam);
                double size = .025 + at.length() * .0022;
                draw(pose, collector, GLOW, List.of(square(at, right, up, size), square(at, right, up, size * .45)), 0xFFFF3030);
            }
        }
    }

    private static float[] square(Vec3 at, Vec3 right, Vec3 up, double half) {
        Vec3 r = right.scale(half);
        Vec3 u = up.scale(half);
        return new float[] {
                (float) (at.x - r.x - u.x), (float) (at.y - r.y - u.y), (float) (at.z - r.z - u.z),
                (float) (at.x - r.x + u.x), (float) (at.y - r.y + u.y), (float) (at.z - r.z + u.z),
                (float) (at.x + r.x + u.x), (float) (at.y + r.y + u.y), (float) (at.z + r.z + u.z),
                (float) (at.x + r.x - u.x), (float) (at.y + r.y - u.y), (float) (at.z + r.z - u.z)};
    }

    /** Her dörtgen iki yüzünden de görünür. */
    private static void draw(PoseStack pose, SubmitNodeCollector collector, Identifier texture, List<float[]> quads, int color) {
        if (quads.isEmpty()) {
            return;
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(texture), (p, vc) -> {
            Matrix4f m = p.pose();
            for (float[] q : quads) {
                for (int k = 0; k < 4; k++) {
                    vertex(p, m, vc, q, k, color);
                }
                for (int k = 3; k >= 0; k--) {
                    vertex(p, m, vc, q, k, color);
                }
            }
        });
    }

    private static void vertex(PoseStack.Pose p, Matrix4f m, VertexConsumer vc, float[] q, int k, int color) {
        float u = k < 2 ? 0 : 1;
        float v = k == 0 || k == 3 ? 1 : 0;
        vc.addVertex(m, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0F, 1F, 0F);
    }
}
