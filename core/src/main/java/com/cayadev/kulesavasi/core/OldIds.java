package com.cayadev.kulesavasi.core;

import java.util.Map;

/**
 * 0.10.2'den önceki eşya kimlikleri. Eski bir dünya, yedek, yasak listesi veya komut bunları yazarsa yenisi anlaşılır.
 * Oyuncuya hiçbir yerde gösterilmez.
 */
public final class OldIds {
    /** Eski yol -> yeni yol, {@code kulesavasi:} olmadan. */
    public static final Map<String, String> ITEMS = Map.of(
            "gun_deagle", "gun_baron",
            "gun_mp5", "gun_hm9",
            "gun_vector", "gun_vx45",
            "gun_ak47", "gun_kz47",
            "gun_mk14", "gun_dm14",
            "gun_m249", "gun_lt60",
            "gun_rpg7", "gun_rk7",
            "rpg_rocket", "rk7_rocket");

    private OldIds() {
    }

    /** Silahın üstünde kayıtlı eski nişangâh adı. */
    public static String optic(String text) {
        return "acog_2x".equalsIgnoreCase(text) ? "scope_2x" : text;
    }

    /** Durum dosyasındaki yasak listeleri eski kimliği yazıyorsa yasak sürsün. */
    static String inState(String json) {
        for (Map.Entry<String, String> id : ITEMS.entrySet()) {
            json = json.replace("\"kulesavasi:" + id.getKey() + "\"", "\"kulesavasi:" + id.getValue() + "\"");
        }
        return json;
    }
}
