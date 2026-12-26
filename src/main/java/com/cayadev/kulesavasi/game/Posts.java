package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.block.BannerStandBlock;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.block.Post;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Üsteki görev bloklarının yeri: konunca yazılır, kalkınca silinir, eksikse sistem koyar. */
public final class Posts {
    private Posts() {
    }

    /** Arenadaki her blok değişikliğinden sonra çağrılır; yedekten dönen bloklar da buradan geçer. */
    public static void changed(Level level, BlockPos pos, BlockState old, BlockState next) {
        if (!(old.getBlock() instanceof Post) && !(next.getBlock() instanceof Post)) {
            return;
        }
        Match match = GameService.get() == null ? null : GameService.get().match();
        if (match == null) {
            return;
        }
        Zone zone = match.zoneAt(pos.getX(), pos.getY(), pos.getZ());
        TeamState team = zone.type() == ZoneType.TEAM_AREA ? match.team(zone.owner()) : null;
        if (team == null) {
            return;
        }
        if (next.getBlock() instanceof Post post) {
            team.setPost(post.kind(), new int[] {pos.getX(), pos.getY(), pos.getZ()});
        } else if (old.getBlock() instanceof Post post && at(team, post.kind(), pos)) {
            team.setPost(post.kind(), null);
        }
    }

    private static boolean at(TeamState team, PostKind kind, BlockPos pos) {
        int[] post = team.post(kind);
        return post != null && post[0] == pos.getX() && post[1] == pos.getY() && post[2] == pos.getZ();
    }

    public static BlockPos pos(TeamState team, PostKind kind) {
        int[] post = team.post(kind);
        return post == null ? null : new BlockPos(post[0], post[1], post[2]);
    }

    /** Takımın bu türden başka bir bloğu duruyor mu. */
    public static boolean taken(Level level, TeamState team, PostKind kind, BlockPos except) {
        BlockPos pos = pos(team, kind);
        return pos != null && !pos.equals(except) && level.getBlockState(pos).getBlock() instanceof Post post && post.kind() == kind;
    }

    /** Eksik görev bloklarını verilen yerin yakınına koyar. */
    static void ensure(GameService game, Match match, TeamState team, BlockPos around) {
        for (PostKind kind : PostKind.values()) {
            if (taken(game.arena(), team, kind, null)) {
                continue;
            }
            BlockPos spot = spot(game.arena(), match, team, around);
            if (spot != null) {
                Context.asSystem(() -> game.arena().setBlockAndUpdate(spot, state(kind, team)));
            }
        }
        syncBanner(game, match, team);
    }

    private static BlockState state(PostKind kind, TeamState team) {
        BlockState state = ModBlocks.of(kind).defaultBlockState();
        return kind == PostKind.BANNER ? state.setValue(BannerStandBlock.TEAM, team.color().ordinal()) : state;
    }

    private static BlockPos spot(ServerLevel level, Match match, TeamState team, BlockPos around) {
        for (int r = 2; r <= 12; r++) {
            for (int y : new int[] {0, 1, -1, 2, -2, 3, -3}) {
                for (int dx = -r; dx <= r; dx += 2) {
                    for (int dz = -r; dz <= r; dz += 2) {
                        BlockPos pos = around.offset(dx, y, dz);
                        if (Math.max(Math.abs(dx), Math.abs(dz)) >= r - 1 && match.layout().area(team.slot()).contains(pos.getX(), pos.getY(), pos.getZ())
                                && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                                && level.getBlockState(pos.below()).isSolidRender()) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Sancak yerindeyse dikili, değilse boş görünür; rengi alanın sahibinindir. */
    static void syncBanner(GameService game, Match match, TeamState team) {
        BlockPos pos = pos(team, PostKind.BANNER);
        if (pos == null || !(game.arena().getBlockState(pos).getBlock() instanceof BannerStandBlock)) {
            return;
        }
        Relic banner = match.banner(team.color());
        boolean filled = banner == null || banner.state() == Relic.State.HOME;
        BlockState wanted = state(PostKind.BANNER, team).setValue(BannerStandBlock.FILLED, filled);
        if (game.arena().getBlockState(pos) != wanted) {
            Context.asSystem(() -> game.arena().setBlockAndUpdate(pos, wanted));
        }
    }

    private static TeamState zoneTeam(Match match, BlockPos pos) {
        Zone zone = match.zoneAt(pos.getX(), pos.getY(), pos.getZ());
        return zone.owner() == null ? null : match.team(zone.owner());
    }

    /** Tezgâh yalnız savaşta ve durdurma yokken çalışır. */
    public static double benchSpeed(Level level, BlockPos pos) {
        GameService game = GameService.get();
        Match match = game == null || !WorldGuard.isArena(level) ? null : game.match();
        return match == null || match.phase() != Phase.BATTLE || match.paused() ? 0
                : zoneTeam(match, pos) != null && zoneTeam(match, pos).has(com.cayadev.kulesavasi.core.shop.Path.ENDURE, 1) ? 2 : 1;
    }
}
