package com.cayadev.kulesavasi.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;

/** Yasaklar: gruplar ve tek tek ayrılan eşyalar. Yeni eklenen gruplar eski kayıtlarda başlangıç ayarıyla gelir. */
public final class BanList {
    private Map<BanGroup, Boolean> groups = new EnumMap<>(BanGroup.class);
    /** Gruptan bağımsız kararlar: true yasak, false serbest. */
    private Map<String, Boolean> items = new TreeMap<>();

    public BanList copy() {
        BanList copy = new BanList();
        copy.groups.putAll(groups);
        copy.items.putAll(items);
        return copy;
    }

    public boolean banned(BanGroup group) {
        Boolean value = groups.get(group);
        return value == null ? group.bannedAtFirst() : value;
    }

    public void set(BanGroup group, boolean banned) {
        groups.put(group, banned);
    }

    public Map<String, Boolean> items() {
        return items;
    }

    /** @param banned null ise eşya yeniden grubunun ayarına döner */
    public void set(String item, Boolean banned) {
        if (banned == null) {
            items.remove(item);
        } else {
            items.put(item, banned);
        }
    }

    public boolean banned(String item) {
        Boolean single = items.get(item);
        if (single != null) {
            return single;
        }
        for (BanGroup group : BanGroup.values()) {
            if (banned(group) && group.contains(item)) {
                return true;
            }
        }
        return false;
    }
}
