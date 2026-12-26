package com.cayadev.kulesavasi.core.trap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Tuzak çekirdeklerinin mantığı: tetik, bağlar, dolum, bekleme ve azalan etki. Etkilerin kendisini ve
 * kimin nereye bastığını bilmez, onları {@link World} üstünden sorar.
 */
public final class Circuit {
    /** Bağlı çekirdekler en çok bu kadar halka ilerler. */
    public static final int MAX_CHAIN = 8;
    /** Bir tick'te çalışan çekirdek sayısı; fazlası sonraki tick'e kalır. */
    public static final int PER_TICK = 24;
    public static final int SLOTS = 3;
    public static final int MAX_WIRES = 4;
    /** VE ve DEĞİL parçalarının geriye baktığı süre. */
    public static final int WINDOW = 200;
    private static final int REPEAT_GAP = 40;

    /** İşaretin geldiği yer. */
    public enum Source {
        OWN, WIRE, REDSTONE_ON, REDSTONE_OFF, REMOTE
    }

    /** Bir çekirdeğin takılı parçaları ve o anki durumu. */
    public static final class Node {
        public Part trigger;
        public int triggerValue;
        public final Part[] effects = new Part[SLOTS];
        public final int[] effectValues = new int[SLOTS];
        public final Part[] links = new Part[SLOTS];
        public final int[] linkValues = new int[SLOTS];
        /** Çalışınca işaret gönderdiği çekirdeklerin yerleri. */
        public final List<Long> wires = new ArrayList<>();

        /** Kalan dolum; eksi ise sınırsız. */
        public int charges;
        public int cooldown;
        public int count;
        public boolean on;
        public int turn;
        long ownAt = Long.MIN_VALUE / 2;
        long wireAt = Long.MIN_VALUE / 2;
        UUID ownVictim;
        UUID wireVictim;
        final Map<UUID, Integer> caught = new HashMap<>();

        public boolean has(Part part) {
            return link(part) >= 0;
        }

        /** Takılı bağın sayısı; takılı değilse -1. */
        public int link(Part part) {
            for (int i = 0; i < SLOTS; i++) {
                if (links[i] == part) {
                    return linkValues[i];
                }
            }
            return -1;
        }

        public boolean empty() {
            return trigger == null && effects[0] == null && effects[1] == null && effects[2] == null
                    && links[0] == null && links[1] == null && links[2] == null;
        }

        public void refill(int amount) {
            charges = amount;
            cooldown = 0;
            count = 0;
            on = false;
            turn = 0;
            caught.clear();
        }

        /** Bu oyuncuya uygulanacak güç: ilk kez tam, ikinci kez yarım, sonra sıfır. */
        public double strength(UUID victim) {
            int times = victim == null ? 0 : caught.getOrDefault(victim, 0);
            return times == 0 ? 1 : times == 1 ? 0.5 : 0;
        }

        /** Canlanan oyuncu için sayım baştan başlar. */
        public void forget(UUID victim) {
            caught.remove(victim);
        }
    }

    public interface World {
        /** Yerdeki çekirdek; yoksa null. */
        Node node(long pos);

        void effect(long pos, Node node, int slot, UUID victim, double strength);

        /** @param ticks gücün süresi; 0 kapatır, eksi ise kapatılana kadar sürer */
        void redstone(long pos, int ticks);

        void changed(long pos);
    }

    private record Job(long at, long pos, UUID victim, double strength, int depth, boolean effectsOnly, boolean trial) {
    }

    private final World world;
    private final Random random;
    private final List<Job> jobs = new ArrayList<>();
    private int recharge = 400;
    private long now;

    public Circuit(World world, long seed) {
        this.world = world;
        this.random = new Random(seed);
    }

    /** İki çalışma arasındaki bekleme. */
    public void setRecharge(int ticks) {
        recharge = ticks;
    }

    public long now() {
        return now;
    }

    public void clear() {
        jobs.clear();
    }

    /**
     * Çekirdeğe işaret gelir.
     *
     * @param trial deneme kipi: dolum harcamaz, beklemez, azalan etki saymaz
     * @return çekirdek çalıştıysa true
     */
    public boolean signal(long pos, Source source, UUID victim, int depth, boolean trial) {
        Node node = world.node(pos);
        if (node == null || depth > MAX_CHAIN) {
            return false;
        }
        boolean gate = node.has(Part.AND);
        boolean inverted = node.has(Part.NOT);
        switch (source) {
            case OWN -> {
                node.ownAt = now;
                node.ownVictim = victim;
                if (gate && now - node.wireAt > WINDOW || !gate && inverted && now - node.wireAt <= WINDOW) {
                    return false;
                }
            }
            case WIRE -> {
                node.wireAt = now;
                node.wireVictim = victim;
                if (inverted) {
                    return false;
                }
                if (gate) {
                    if (node.trigger != null && now - node.ownAt > WINDOW) {
                        return false;
                    }
                } else if (node.trigger != null && !node.has(Part.OR)) {
                    // Kendi tetiği olan çekirdek bağları ancak VE ya da VEYA takılıysa dinler.
                    return false;
                }
            }
            case REDSTONE_ON, REDSTONE_OFF -> {
                if (!node.has(Part.REDSTONE_IN) || (source == Source.REDSTONE_OFF) != inverted) {
                    return false;
                }
            }
            case REMOTE -> {
                if (node.trigger != Part.REMOTE) {
                    return false;
                }
            }
        }
        if (victim == null) {
            victim = node.ownVictim != null && now - node.ownAt <= WINDOW ? node.ownVictim : now - node.wireAt <= WINDOW ? node.wireVictim : null;
        }
        double strength = trial ? 1 : node.strength(victim);
        if (strength == 0) {
            return false;
        }
        int every = node.link(Part.COUNTER);
        if (every > 0 && ++node.count % every != 0) {
            world.changed(pos);
            return false;
        }
        if (!trial) {
            if (node.cooldown > 0 || node.charges == 0) {
                return false;
            }
            node.cooldown = recharge;
            if (node.charges > 0) {
                node.charges--;
            }
            if (victim != null) {
                node.caught.merge(victim, 1, Integer::sum);
            }
        }
        if (node.has(Part.MEMORY)) {
            node.on = !node.on;
            world.changed(pos);
            if (!node.on) {
                world.redstone(pos, 0);
                return false;
            }
        }
        int delay = node.link(Part.DELAY);
        jobs.add(new Job(now + (delay > 0 ? Part.DELAY.ticks(delay) : 0), pos, victim, strength, depth, false, trial));
        int repeats = node.link(Part.REPEAT);
        for (int i = 1; i <= repeats; i++) {
            jobs.add(new Job(now + (delay > 0 ? Part.DELAY.ticks(delay) : 0) + (long) i * REPEAT_GAP, pos, victim, strength, depth, true, trial));
        }
        world.changed(pos);
        return true;
    }

    /** Vakti gelen işleri yapar. Bir işten doğan yeni işler aynı tick'te, sınır dolana kadar sürer. */
    public void tick(Iterable<Node> nodes) {
        now++;
        for (Node node : nodes) {
            if (node.cooldown > 0) {
                node.cooldown--;
            }
        }
        int done = 0;
        while (done < PER_TICK) {
            Job next = null;
            for (Job job : jobs) {
                if (job.at() <= now && (next == null || job.at() < next.at())) {
                    next = job;
                }
            }
            if (next == null) {
                return;
            }
            jobs.remove(next);
            done++;
            run(next);
        }
    }

    public boolean busy() {
        return !jobs.isEmpty();
    }

    private void run(Job job) {
        Node node = world.node(job.pos());
        if (node == null) {
            return;
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            if (node.effects[slot] != null) {
                world.effect(job.pos(), node, slot, job.victim(), job.strength());
            }
        }
        if (job.effectsOnly()) {
            return;
        }
        int power = node.link(Part.REDSTONE_OUT);
        if (power > 0) {
            world.redstone(job.pos(), node.has(Part.MEMORY) ? -1 : Part.REDSTONE_OUT.ticks(power));
        }
        List<Long> targets = List.copyOf(node.wires);
        if (targets.isEmpty()) {
            return;
        }
        if (node.has(Part.SEQUENCE)) {
            targets = List.of(targets.get(Math.floorMod(node.turn++, targets.size())));
        } else if (node.has(Part.RANDOM)) {
            targets = List.of(targets.get(random.nextInt(targets.size())));
        }
        for (long target : targets) {
            signal(target, Source.WIRE, job.victim(), job.depth() + 1, job.trial());
        }
    }
}
