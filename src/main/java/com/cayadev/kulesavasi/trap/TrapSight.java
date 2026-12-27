package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.core.trap.TrapStatus;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.net.TrapStatusPayload;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Oyuncu kendi takımının bir tuzak çekirdeğine bakınca durumunu istemciye yollar. Bakış sunucuda, gerçek
 * bloklar üstünde hesaplanır; kaplanmış çekirdekler de bulunur. Rakibin çekirdeği için hiçbir şey gönderilmez.
 */
public final class TrapSight {
    private static final double RANGE = 8.0;
    private static final Map<ServerPlayer, TrapStatusPayload> LAST = new WeakHashMap<>();

    private TrapSight() {
    }

    public static void tick(GameService game) {
        Match match = game.match();
        if (game.server().getTickCount() % 4 != 0) {
            return;
        }
        for (ServerPlayer player : game.server().getPlayerList().getPlayers()) {
            TrapStatusPayload next = look(game, match, player);
            TrapStatusPayload last = LAST.get(player);
            if (next.equals(last) || (last == null && !next.active())) {
                continue;
            }
            LAST.put(player, next);
            ModPayloads.sendTrapStatus(player, next);
        }
    }

    private static TrapStatusPayload look(GameService game, Match match, ServerPlayer player) {
        if (match == null || !WorldGuard.isArena(player.level()) || player.level() != game.arena()) {
            return TrapStatusPayload.OFF;
        }
        PlayerState self = match.player(player.getUUID());
        if (self == null) {
            return TrapStatusPayload.OFF;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(RANGE));
        BlockHitResult hit = game.arena().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return TrapStatusPayload.OFF;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = game.arena().getBlockState(pos);
        if (TrapCoreBlock.isTop(state)) {
            pos = pos.below();
            state = game.arena().getBlockState(pos);
        }
        if (!state.is(ModBlocks.TRAP_CORE.get()) || !(game.arena().getBlockEntity(pos) instanceof TrapCoreBlockEntity core)) {
            return TrapStatusPayload.OFF;
        }
        if (game.traps().teamOf(core) != self.team()) {
            return TrapStatusPayload.OFF;
        }
        boolean explosive = TrapPages.usesExplosive(core);
        TrapStatus.State status = TrapPages.state(game, core);
        int max = Math.max(core.node.charges, match.rules().trapCharges);
        return new TrapStatusPayload(true, core.customName == null ? "" : core.customName, summary(core), status.ordinal(),
                TrapStatus.seconds(core.node.cooldown), core.node.charges, max, explosive, core.chargeCount);
    }

    /** Özet, istemcide çevrilsin diye parça anahtarları olarak: "tetik|etki|etki". */
    private static String summary(TrapCoreBlockEntity core) {
        StringBuilder out = new StringBuilder();
        if (core.node.trigger != null) {
            out.append(core.node.trigger.key());
        }
        for (Part part : core.node.effects) {
            if (part != null) {
                if (out.length() > 0) {
                    out.append('|');
                }
                out.append(part.key());
            }
        }
        return out.toString();
    }
}
