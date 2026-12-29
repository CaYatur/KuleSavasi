package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.client.show.MusicScreen;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.net.HudPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Ana menü. Her düğme bir /kule komutu çalıştırır; yetkiyi sunucu denetler. */
final class KuleScreen extends Screen {
    private static final String[] SIZES = {"kucuk", "orta", "buyuk"};
    private static int arenaTeams = 2;
    private static int arenaSize = 1;

    private record Entry(Component label, Runnable action, boolean enabled) {
    }

    private HudPayload shown;
    private int heading;

    KuleScreen() {
        super(Component.translatable("kulesavasi.menu.title"));
    }

    @Override
    protected void init() {
        shown = KuleClient.hud();
        List<Entry[]> rows = rows(shown);
        int width = Math.min(300, this.width - 20);
        int left = (this.width - width) / 2;
        // Kalabalık menü küçük ekrana da sığar.
        int step = Math.clamp((this.height - 42) / Math.max(1, rows.size()), 16, 22);
        int top = Math.max(34, (this.height - rows.size() * step) / 2);
        heading = Math.max(8, top - 24);
        for (Entry[] row : rows) {
            int each = (width - (row.length - 1) * 4) / row.length;
            for (int i = 0; i < row.length; i++) {
                Entry entry = row[i];
                Button button = Button.builder(entry.label(), ignored -> entry.action().run()).bounds(left + i * (each + 4), top, each, Math.min(20, step - 1)).build();
                button.active = entry.enabled();
                addRenderableWidget(button);
            }
            top += step;
        }
    }

    /** Sunucudan yeni bilgi gelince düğmeler yenilenir. */
    @Override
    public void tick() {
        if (!KuleClient.hud().equals(shown)) {
            rebuildWidgets();
        }
    }

    private List<Entry[]> rows(HudPayload hud) {
        List<Entry[]> rows = new ArrayList<>();
        switch (hud.phase()) {
            case LOBBY -> lobby(hud, rows);
            case BUILD, COUNTDOWN -> {
                if (!hud.inMatch() && hud.phase() == Phase.BUILD) {
                    // Parçalı yapım: sonradan gelen takımsız oyuncu yapıma katılabilir.
                    List<Entry> joins = new ArrayList<>();
                    for (HudPayload.TeamLine team : hud.teams()) {
                        Component label = Component.translatable("kulesavasi.menu.join", Component.literal(team.name()).withColor(team.color().rgb()), team.members());
                        joins.add(new Entry(label, () -> command("takim katil " + team.color().key()), true));
                    }
                    int side = joins.size() > 4 ? 2 : 1;
                    for (int i = 0; i < joins.size(); i += side) {
                        rows.add(joins.subList(i, Math.min(joins.size(), i + side)).toArray(Entry[]::new));
                    }
                }
                if (hud.inMatch()) {
                    rows.add(row(hud.ready() ? send("kulesavasi.menu.unready", "hazir iptal", false) : send("kulesavasi.menu.ready", "hazir", true)));
                    rows.add(row(send("kulesavasi.menu.spawn", "dogus", true), send("kulesavasi.menu.chest", "sandik", true)));
                    rows.add(row(page("tuzaklar", true), page("silahlar", true), page("roller", true)));
                    rows.add(borders());
                }
                if (hud.organizer()) {
                    rows.add(row(send("kulesavasi.menu.backup", "yedek al", false), send("kulesavasi.menu.stop", "bitir", true)));
                }
            }
            case OPENING, BATTLE -> {
                if (hud.canRespawn()) {
                    rows.add(row(send("kulesavasi.menu.respawn", "canlan", true)));
                }
                if (hud.inMatch() && hud.phase() == Phase.BATTLE) {
                    rows.add(row(page("savas", true), page("atolye", true), page("tuzaklar", true)));
                    rows.add(row(page("klon", true), send("kulesavasi.menu.page.harita", "harita", false)));
                }
                rows.add(borders());
                if (hud.organizer()) {
                    rows.add(row(send("kulesavasi.menu.stop", "bitir", true)));
                }
            }
            case ENDED -> {
                rows.add(row(page("ozet", true), send("kulesavasi.menu.status", "durum", true)));
                if (hud.organizer()) {
                    rows.add(row(send("kulesavasi.menu.next_round", "yeniraunt", true)));
                    rows.add(row(send("kulesavasi.menu.close", "kapat", true)));
                }
            }
        }
        if (hud.active() && !hud.inMatch() && hud.phase() == Phase.BATTLE) {
            rows.add(row(send("kulesavasi.menu.watch", "izle", true), send("kulesavasi.menu.watch_leave", "izle birak", true)));
        }
        if (hud.active()) {
            rows.add(row(page("oylar", hud.inMatch()), page("kurallar", true), page("kayit", hud.inMatch())));
            rows.add(row(page("ayarlar", true), page("yedekler", hud.organizer()), page("arsiv", true)));
        } else {
            rows.add(row(page("kurallar", true), page("ayarlar", true), page("arsiv", true)));
        }
        boolean hudOn = com.cayadev.kulesavasi.KuleConfig.SHOW_WAR_HUD.get();
        rows.add(row(
                page("yardim", true),
                new Entry(Component.translatable("kulesavasi.menu.music"), () -> minecraft.gui.setScreen(new MusicScreen(this)), true),
                new Entry(Component.translatable(hudOn ? "kulesavasi.menu.hud_on" : "kulesavasi.menu.hud_off"), () -> {
                    KuleClient.toggleWarHud();
                    rebuildWidgets();
                }, true),
                new Entry(Component.translatable("gui.done"), this::onClose, true)
        ));
        return rows;
    }

    private void lobby(HudPayload hud, List<Entry[]> rows) {
        List<Entry> joins = new ArrayList<>();
        for (HudPayload.TeamLine team : hud.teams()) {
            Component label = Component.translatable("kulesavasi.menu.join", Component.literal(team.name()).withColor(team.color().rgb()), team.members());
            joins.add(new Entry(label, () -> command("takim katil " + team.color().key()), team.color() != hud.own()));
        }
        int side = joins.size() > 4 ? 2 : 1;
        for (int i = 0; i < joins.size(); i += side) {
            rows.add(joins.subList(i, Math.min(joins.size(), i + side)).toArray(Entry[]::new));
        }
        if (hud.own() != null) {
            rows.add(row(send("kulesavasi.menu.leave", "takim ayril", false)));
        }
        if (hud.active() && hud.arenaReady()) {
            rows.add(row(send("kulesavasi.menu.visit", "arena git", true), send("kulesavasi.menu.return", "arena don", true)));
        }
        if (hud.organizer()) {
            boolean idle = hud.building() < 0;
            rows.add(row(
                    new Entry(Component.translatable("kulesavasi.menu.arena_teams", arenaTeams), () -> {
                        arenaTeams = arenaTeams == 8 ? 2 : arenaTeams + 1;
                        rebuildWidgets();
                    }, idle),
                    new Entry(Component.translatable("kulesavasi.menu.size." + SIZES[arenaSize]), () -> {
                        arenaSize = (arenaSize + 1) % SIZES.length;
                        rebuildWidgets();
                    }, idle),
                    new Entry(Component.translatable("kulesavasi.menu.arena"), () -> command("arena kur " + arenaTeams + " " + SIZES[arenaSize]), idle)));
            boolean ready = hud.arenaReady() && idle;
            rows.add(row(new Entry(Component.translatable("kulesavasi.menu.start"), () -> close("basla"), ready),
                    new Entry(Component.translatable("kulesavasi.menu.start_alone"), () -> close("basla tek"), ready)));
        }
    }

    private Entry page(String id, boolean enabled) {
        return new Entry(Component.translatable("kulesavasi.menu.page." + id), () -> command("sayfa " + id), enabled);
    }

    private Entry[] borders() {
        return row(send("kulesavasi.menu.show_borders", "bolge goster sonsuz", true), send("kulesavasi.menu.hide_borders", "bolge gizle", true));
    }

    private static Entry[] row(Entry... entries) {
        return entries;
    }

    private Entry send(String label, String command, boolean closes) {
        return new Entry(Component.translatable(label), () -> {
            if (closes) {
                close(command);
            } else {
                command(command);
            }
        }, true);
    }

    private void close(String command) {
        command(command);
        onClose();
    }

    private void command(String command) {
        if (minecraft.player != null) {
            minecraft.player.connection.sendCommand("kule " + command);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, heading, 0xFFFFFFFF);
        Component state = shown.active() ? Component.translatable("kulesavasi.phase." + shown.phase().name().toLowerCase(Locale.ROOT))
                : Component.translatable("kulesavasi.menu.no_arena");
        if (shown.building() >= 0) {
            state = Component.translatable("kulesavasi.hud.building", shown.building());
        }
        graphics.centeredText(font, state, width / 2, heading + 12, 0xFFB8C0CC);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
