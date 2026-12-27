package com.cayadev.kulesavasi.core;

/**
 * Arena ölçüleri. Varsayılanlar plandaki 2v2 ölçüleridir.
 *
 * @param teams         arenadaki bölme sayısı (2 ile 8 arası)
 * @param length        takım alanının orta duvara dik uzunluğu
 * @param width         takım alanının orta duvar boyunca genişliği
 * @param strip         alan ile orta duvar arasındaki boş şerit
 * @param buffer        alanın çevresinde rakibin blok koyamadığı blok sayısı
 * @param outerWall     dış duvarın yüksekliği, aynı zamanda yapı tavanı
 * @param middleWall    orta duvarın yüksekliği
 * @param flightCeiling yapımda uçuş tavanı
 * @param underground   yer altı derinliği
 * @param groundY       zemin yüksekliği
 */
public record ArenaSettings(int teams, int length, int width, int strip, int buffer, int outerWall,
                            int middleWall, int flightCeiling, int underground, int groundY) {
    /** Arena dünyasının zemini bu yükseklikte üretilir. */
    public static final int GROUND_Y = 40;
    /** Arena dünyasındaki en derin kazılabilir katman sayısı. */
    public static final int MAX_UNDERGROUND = 100;
    /** 5-8 takımda kare takım alanının kenarı. */
    public static final int MANY = 48;
    /** Dünyanın en üst bloğu. */
    public static final int WORLD_TOP = 319;

    public static ArenaSettings defaults(int teams) {
        if (teams > 4) {
            return new ArenaSettings(teams, MANY, MANY, 31, 3, 64, 96, 90, 100, GROUND_Y);
        }
        return new ArenaSettings(teams, 51, 83, 31, 3, 64, 96, 90, 100, GROUND_Y);
    }

    public static ArenaSettings small(int teams) {
        return defaults(teams).sized(0);
    }

    public static ArenaSettings large(int teams) {
        return defaults(teams).sized(2);
    }

    /** Hazır boylar: 0 küçük, 1 orta, 2 büyük. 5 ve daha çok takımda alanlar karedir ve parça sınırına oturur. */
    public ArenaSettings sized(int size) {
        if (teams > 4) {
            return switch (size) {
                case 0 -> withArea(32, 32);
                case 2 -> withArea(64, 64);
                default -> withArea(MANY, MANY);
            };
        }
        return switch (size) {
            case 0 -> withArea(35, 51);
            case 2 -> withArea(83, 147);
            default -> withArea(51, 83);
        };
    }

    public ArenaSettings withArea(int newLength, int newWidth) {
        return new ArenaSettings(teams, newLength, newWidth, strip, buffer, outerWall, middleWall, flightCeiling, underground, groundY);
    }

    public ArenaSettings withHeights(int newOuter, int newMiddle, int newCeiling, int newUnderground) {
        return new ArenaSettings(teams, length, width, strip, buffer, newOuter, newMiddle, newCeiling, newUnderground, groundY);
    }

    /** Geçersizse nedenin anahtarını, geçerliyse boş döndürür. */
    public String problem() {
        if (teams < 2 || teams > 8) {
            return "teams";
        }
        if (length < 9 || length > 256 || width < 9 || width > 256) {
            return "area";
        }
        if (buffer < 0 || strip <= buffer || strip > 64) {
            return "strip";
        }
        if (outerWall < 8 || middleWall < 8 || flightCeiling < 8 || flightCeiling >= middleWall) {
            return "height";
        }
        if (groundY + Math.max(outerWall, middleWall) + 24 > WORLD_TOP) {
            return "height";
        }
        if (underground < 5 || underground > MAX_UNDERGROUND) {
            return "underground";
        }
        return "";
    }
}
