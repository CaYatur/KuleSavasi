package com.cayadev.kulesavasi.core.trap;

/** Tuzak çekirdeğine verilen özel ad: temizlenir, kısaltılır; boşsa ad yok sayılır. */
public final class TrapName {
    public static final int MAX_LENGTH = 32;

    private TrapName() {
    }

    /**
     * Adı temizler: baştaki ve sondaki boşluklar atılır, biçim kodları (§) ve denetim karakterleri silinir,
     * iç boşluklar teke iner, en çok {@link #MAX_LENGTH} karakter kalır. Sonuç boşsa null döner.
     */
    public static String clean(String raw) {
        if (raw == null) {
            return null;
        }
        StringBuilder out = new StringBuilder();
        boolean space = false;
        boolean skipNext = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (skipNext) {
                skipNext = false;
                continue;
            }
            if (c == '\u00a7') {
                skipNext = true;
                continue;
            }
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                space = out.length() > 0;
                continue;
            }
            if (Character.isISOControl(c) || c == '\u200b' || c == '\ufeff') {
                continue;
            }
            if (space) {
                out.append(' ');
                space = false;
            }
            out.append(c);
        }
        String text = out.toString().trim();
        if (text.length() > MAX_LENGTH) {
            text = text.substring(0, MAX_LENGTH).trim();
            if (!text.isEmpty() && Character.isHighSurrogate(text.charAt(text.length() - 1))) {
                text = text.substring(0, text.length() - 1);
            }
        }
        return text.isEmpty() ? null : text;
    }

    /** Komutta verilen ad adı silmek mi istiyor: boş, "temizle", "sil" ya da "clear". */
    public static boolean clears(String raw) {
        if (raw == null) {
            return true;
        }
        String text = raw.trim();
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            text = text.substring(1, text.length() - 1).trim();
        }
        return text.isEmpty() || text.equalsIgnoreCase("temizle") || text.equalsIgnoreCase("sil") || text.equalsIgnoreCase("clear");
    }

    /** Tırnak içine alınmış adı tırnaksız döndürür. */
    public static String unquote(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }
}
