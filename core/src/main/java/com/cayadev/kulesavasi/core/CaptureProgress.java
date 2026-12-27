package com.cayadev.kulesavasi.core;

import java.util.Set;

/**
 * Çekişmeli (tug-of-war) ele geçirme ilerlemesi.
 *
 * <ul>
 *   <li>Kimse tutmuyorsa ilerleme geri düşmez (sıfırlanmaz).</li>
 *   <li>Rakip takım önce mevcut ilerlemeyi 0'a indirir, sonra kendi rengiyle doldurur.</li>
 *   <li>İki veya daha fazla takım aynı anda tutuyorsa ilerleme tamamen durur ve {@code contested = true} olur.</li>
 * </ul>
 */
public final class CaptureProgress {
    private TeamColor holder;
    private int ticks;
    private boolean contested;

    public TeamColor holder() {
        return holder;
    }

    public int ticks() {
        return ticks;
    }

    public boolean contested() {
        return contested;
    }

    public int percent(int goal) {
        return goal <= 0 ? 0 : Math.clamp((int) Math.round(ticks * 100.0 / goal), 0, 100);
    }

    public void reset() {
        holder = null;
        ticks = 0;
        contested = false;
    }

    /**
     * Bir tick ilerletir. Hedefe ulaşan takım varsa onu döndürür ve ilerlemeyi sıfırlar; yoksa null.
     *
     * @param present      şu an tutan/içerideki takımlar
     * @param goal         tamamlanma için gereken tick sayısı
     * @param currentOwner halihazırda noktanın sahibi (sandık/hedef için null)
     */
    public TeamColor step(Set<TeamColor> present, int goal, TeamColor currentOwner) {
        if (present.size() >= 2) {
            contested = true;
            return null;
        }
        contested = false;
        if (present.isEmpty()) {
            return null;
        }
        TeamColor only = present.iterator().next();
        if (holder == null || ticks <= 0) {
            if (only == currentOwner) {
                holder = null;
                ticks = 0;
                return null;
            }
            holder = only;
            ticks = 1;
        } else if (holder == only) {
            ticks++;
        } else {
            ticks--;
            if (ticks <= 0) {
                ticks = 0;
                holder = only == currentOwner ? null : only;
            }
            return null;
        }
        if (holder != null && ticks >= Math.max(1, goal)) {
            TeamColor winner = holder;
            reset();
            return winner;
        }
        return null;
    }
}
