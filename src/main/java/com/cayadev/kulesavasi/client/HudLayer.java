package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.net.HudPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Sol üstteki küçük pano: aşama, takımlar, yaşayanlar ve haklar. */
final class HudLayer {
    private static final int BACK = 0x90101418;

    private HudLayer() {
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (!com.cayadev.kulesavasi.KuleConfig.SHOW_WAR_HUD.get()) {
            return;
        }
        HudPayload hud = KuleClient.hud();
        if (!hud.active() || hud.phase() == Phase.LOBBY && hud.building() < 0) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        List<Component> lines = new ArrayList<>();
        MutableComponent title = Component.translatable("kulesavasi.phase." + hud.phase().name().toLowerCase(Locale.ROOT));
        if (hud.round() > 1) {
            title.append(" ").append(Component.translatable("kulesavasi.hud.round", hud.round()));
        }
        if (hud.seconds() > 0) {
            title.append(" " + hud.seconds());
        }
        lines.add(title.withStyle(ChatFormatting.BOLD));
        if (hud.building() >= 0) {
            lines.add(Component.translatable("kulesavasi.hud.building", hud.building()));
        }
        for (HudPayload.TeamLine team : hud.teams()) {
            lines.add(teamLine(hud, team));
        }
        if (hud.canRespawn()) {
            lines.add(Component.translatable("kulesavasi.hud.respawn").withStyle(ChatFormatting.YELLOW));
        } else if (hud.phase() == Phase.BUILD && hud.inMatch() && !hud.ready()) {
            lines.add(Component.translatable("kulesavasi.hud.menu").withStyle(ChatFormatting.GRAY));
        }
        lines.addAll(KuleClient.lines());
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }
        graphics.fill(4, 4, 12 + width, 8 + lines.size() * 11, BACK);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), 8, 7 + i * 11, 0xFFFFFFFF, true);
        }
    }

    private static Component teamLine(HudPayload hud, HudPayload.TeamLine team) {
        MutableComponent line = Component.literal(team.color() == hud.own() ? "> " : "").append(Component.literal(team.name()).withColor(team.color().rgb()));
        return line.append(" ").append(switch (hud.phase()) {
            case LOBBY -> Component.literal(String.valueOf(team.members()));
            case BUILD, COUNTDOWN, OPENING -> Component.translatable(team.ready() ? "kulesavasi.hud.ready" : "kulesavasi.hud.not_ready");
            case BATTLE, ENDED -> team.eliminated() ? Component.translatable("kulesavasi.hud.out")
                    : Component.translatable("kulesavasi.hud.alive", team.alive(), team.members(), team.lives());
        });
    }
}
