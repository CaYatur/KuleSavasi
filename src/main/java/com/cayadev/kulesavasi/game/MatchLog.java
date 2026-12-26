package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.TeamColor;
import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Maç kaydı: ölümler, engellenen işlemler, kullanılan komutlar, oylamalar. Her satır hemen dosyaya eklenir. */
public final class MatchLog {
    public enum Kind {
        DEATH, DOWN, RESCUE, VIOLATION, COMMAND, VOTE, PHASE, BACKUP, TRAP, OBJECTIVE
    }

    /**
     * @param team  yalnız bu takımın maç sürerken görebildiği satır; herkese açıksa null
     * @param key   dil dosyasındaki metin
     * @param later maç bitince eklenen ayrıntı (ölüm yeri gibi)
     */
    public record Entry(long clock, int round, Kind kind, TeamColor team, String key, List<String> args, String later) {
        /** Maç saati: saat, dakika, saniye. */
        public String time() {
            long seconds = clock / 20;
            return String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        }
    }

    private static final Gson GSON = new Gson();

    private final Path folder;
    private String match = "";
    private final List<Entry> entries = new ArrayList<>();
    private Entry lastViolation;

    MatchLog(Path folder) {
        this.folder = folder;
    }

    /** Açık maçın kaydını yükler. */
    void open(Match current) {
        entries.clear();
        lastViolation = null;
        match = current == null ? "" : current.id();
        Path file = folder.resolve(match + ".jsonl");
        if (match.isEmpty() || !Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (!line.isBlank()) {
                    entries.add(GSON.fromJson(line, Entry.class));
                }
            }
        } catch (IOException | RuntimeException e) {
            // Son satır çökmede yarım kalmış olabilir; okunan kadarı yeter.
            KuleSavasi.LOGGER.warn("Maç kaydının bir kısmı okunamadı: {}", file, e);
        }
    }

    public void add(Match current, Kind kind, TeamColor team, String key, String later, Object... args) {
        List<String> texts = new ArrayList<>();
        for (Object arg : args) {
            texts.add(String.valueOf(arg));
        }
        Entry entry = new Entry(current.clock(), current.round(), kind, team, key, texts, later);
        if (kind == Kind.VIOLATION) {
            // Basılı tutulan tuş kaydı doldurmasın.
            if (lastViolation != null && lastViolation.key().equals(key) && lastViolation.args().getFirst().equals(texts.getFirst())
                    && entry.clock() - lastViolation.clock() < 200) {
                return;
            }
            lastViolation = entry;
        }
        entries.add(entry);
        if (match.isEmpty()) {
            return;
        }
        try {
            Files.createDirectories(folder);
            Files.writeString(folder.resolve(match + ".jsonl"), GSON.toJson(entry) + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("Maç kaydına yazılamadı", e);
        }
    }

    /** Maç sürerken takım yalnız kendi satırlarını ve herkese açık olanları görür. */
    public List<Entry> visible(TeamColor viewer, boolean all) {
        Predicate<Entry> seen = entry -> all || entry.team() == null || entry.team() == viewer;
        return entries.stream().filter(seen).toList();
    }

    public List<Entry> entries() {
        return entries;
    }
}
