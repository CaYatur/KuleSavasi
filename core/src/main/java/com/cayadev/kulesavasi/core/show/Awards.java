package com.cayadev.kulesavasi.core.show;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rauntta sayılanlardan öne çıkanları ve en değerli oyuncuyu (MVP) seçer. Hiçbir sayı uydurulmaz: burada yalnız
 * {@link PlayerState#roundStat} okunur.
 */
public final class Awards {
    /** Ekranda gösterilen en çok ödül. */
    public static final int MAX_AWARDS = 6;

    /** Ödülün hangi sayılardan toplandığı; önemlisi önce. */
    public enum Award {
        KILLER(Stat.KILLS),
        DAMAGE(Stat.DAMAGE),
        SAVIOR(Stat.REVIVES, Stat.RESCUES),
        JAILER(Stat.CAPTURES),
        TRAPPER(Stat.TRAPS),
        BANNER(Stat.BANNERS),
        BREAKER(Stat.SHIELDS),
        SABOTEUR(Stat.SABOTAGES),
        COLLECTOR(Stat.TAGS),
        BLASTER(Stat.TNT);

        private final Stat[] stats;

        Award(Stat... stats) {
            this.stats = stats;
        }

        public String key() {
            return "kulesavasi.award." + name().toLowerCase(java.util.Locale.ROOT);
        }

        int of(PlayerState player) {
            int sum = 0;
            for (Stat stat : stats) {
                sum += player.roundStat(stat);
            }
            return sum;
        }

        /** Ekranda görünen sayı. */
        public int shown(int raw) {
            return stats[0].shown(raw);
        }
    }

    public record Person(UUID id, String name, TeamColor team) {
        static Person of(PlayerState player) {
            return new Person(player.id(), player.name(), player.team());
        }
    }

    /** Bir ödül: aynı sayıya ulaşanların hepsi birlikte alır. */
    public record Entry(Award award, int value, List<Person> holders) {
    }

    /** MVP puanına giren tek kalem. */
    public record Reason(Stat stat, int value) {
    }

    /**
     * @param tied    eşit kalanlar; normalde bir kişi
     * @param chosen  müziği çalacak olan (eşitlikte aralarından seçilen)
     * @param reasons puanın en çok hangi işlerden geldiği, büyükten küçüğe en çok üç kalem
     */
    public record Mvp(List<Person> tied, Person chosen, int score, List<Reason> reasons) {
    }

    /** Bir işin MVP puanı. Hasar can puanı başına 1, öldürme 100 puandır; sayı gerçek emeği tartsın diye ölüm puan düşürmez. */
    private static final Map<Stat, Integer> WEIGHTS = new EnumMap<>(Map.ofEntries(
            Map.entry(Stat.KILLS, 100),
            Map.entry(Stat.RESCUES, 60),
            Map.entry(Stat.CAPTURES, 60),
            Map.entry(Stat.BANNERS, 60),
            Map.entry(Stat.REVIVES, 40),
            Map.entry(Stat.TRAPS, 40),
            Map.entry(Stat.SABOTAGES, 30),
            Map.entry(Stat.SHIELDS, 25),
            Map.entry(Stat.TAGS, 15),
            Map.entry(Stat.DAMAGE, 1)));

    private Awards() {
    }

    static int points(PlayerState player, Stat stat) {
        return WEIGHTS.getOrDefault(stat, 0) * stat.shown(player.roundStat(stat));
    }

    public static int score(PlayerState player) {
        int sum = 0;
        for (Stat stat : WEIGHTS.keySet()) {
            sum += points(player, stat);
        }
        return sum;
    }

    /** Sırasıyla puan, öldürme, hasar, kaldırma ve en az ölüm. */
    private static final Comparator<PlayerState> BEST = Comparator.<PlayerState>comparingInt(Awards::score)
            .thenComparingInt(player -> player.roundStat(Stat.KILLS))
            .thenComparingInt(player -> player.roundStat(Stat.DAMAGE))
            .thenComparingInt(player -> player.roundStat(Stat.REVIVES) + player.roundStat(Stat.RESCUES))
            .thenComparingInt(player -> -player.roundStat(Stat.DEATHS));

    /**
     * @param among sahneye çıkanlar
     * @param pick  bütün ölçülerde eşit kalanlar arasından seçim; 0 ve üstü herhangi bir sayı
     * @return kimse yoksa veya kimse bir şey yapmadıysa null
     */
    public static Mvp mvp(List<PlayerState> among, int pick) {
        PlayerState best = among.stream().max(BEST).orElse(null);
        if (best == null || score(best) <= 0) {
            return null;
        }
        List<Person> tied = among.stream().filter(player -> BEST.compare(player, best) == 0).map(Person::of).toList();
        Person chosen = tied.get(Math.floorMod(pick, tied.size()));
        PlayerState winner = among.stream().filter(player -> player.id().equals(chosen.id())).findFirst().orElseThrow();
        List<Reason> reasons = WEIGHTS.keySet().stream().filter(stat -> points(winner, stat) > 0)
                .sorted(Comparator.comparingInt((Stat stat) -> -points(winner, stat))).limit(3)
                .map(stat -> new Reason(stat, stat.shown(winner.roundStat(stat)))).toList();
        return new Mvp(tied, chosen, score(winner), reasons);
    }

    /** Bütün takımlardan öne çıkanlar. Kimsenin yapmadığı iş listeye girmez. */
    public static List<Entry> awards(Match match) {
        List<Entry> found = new ArrayList<>();
        for (Award award : Award.values()) {
            int best = 0;
            for (PlayerState player : match.players()) {
                best = Math.max(best, award.of(player));
            }
            int top = best;
            if (found.size() < MAX_AWARDS && award.shown(top) > 0) {
                found.add(new Entry(award, award.shown(top), match.players().stream().filter(player -> award.of(player) == top).map(Person::of).toList()));
            }
        }
        return found;
    }

    /** Sahnedeki oyuncunun adının altında yazan en iyi işi; yoksa null. */
    public static Reason proud(PlayerState player) {
        return WEIGHTS.keySet().stream().filter(stat -> points(player, stat) > 0)
                .max(Comparator.comparingInt(stat -> points(player, stat)))
                .map(stat -> new Reason(stat, stat.shown(player.roundStat(stat)))).orElse(null);
    }

    /**
     * Sahneye çıkacaklar: kazanan takımın çevrimiçi üyeleri. Kazanan yoksa rauntta en çok iş yapanlar.
     *
     * @param most sahnenin aldığı en çok kişi
     */
    public static List<PlayerState> stars(Match match, int most) {
        List<PlayerState> all = new ArrayList<>();
        for (PlayerState player : match.players()) {
            if (player.online() && (match.winner() == null || player.team() == match.winner())) {
                all.add(player);
            }
        }
        all.sort(BEST.reversed());
        return List.copyOf(all.subList(0, Math.min(most, all.size())));
    }
}
