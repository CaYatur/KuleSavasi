package com.cayadev.kulesavasi.core;

import java.util.Set;
import java.util.UUID;

/** Şeride inen ikmal sandığı. Basılı tutarak çekişmeli (tug-of-war) açılır. Sahtesini bir takım koydurur. */
public final class Crate {
    public int x;
    public int y;
    public int z;
    /** İnmesine kalan süre; indiyse 0. */
    public int left;
    /** Sahteyse koyduran takım. */
    public TeamColor fake;
    public UUID opener;
    public int work;
    /** Çekişmeli ele geçirme durumu: ilerlemeyi tutan takım, doluluk (tick) ve çekişme bayrağı. */
    public TeamColor holder;
    public boolean contested;

    /** Sandık ilerlemesini bir tick günceller; tamamlanan takım varsa onu döndürür. */
    public TeamColor step(Set<TeamColor> holding, int goal) {
        if (holding.size() >= 2) {
            contested = true;
            return null;
        }
        contested = false;
        if (holding.isEmpty()) {
            return null;
        }
        TeamColor only = holding.iterator().next();
        if (holder == null || work <= 0) {
            holder = only;
            work = 1;
        } else if (holder == only) {
            work++;
        } else {
            work--;
            if (work <= 0) {
                work = 0;
                holder = only;
            }
            return null;
        }
        if (work >= Math.max(1, goal)) {
            return holder;
        }
        return null;
    }

    public int percent(int goal) {
        return goal <= 0 ? 0 : Math.clamp((int) Math.round(work * 100.0 / goal), 0, 100);
    }
}
