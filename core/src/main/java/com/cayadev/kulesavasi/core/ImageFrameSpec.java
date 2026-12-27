package com.cayadev.kulesavasi.core;

import java.net.URI;
import java.util.Locale;

/**
 * Oyun içi yeniden boyutlandırılabilir Resim Panosu doğrulama, ölçü sınırlama ve en-boy oranı hesabı.
 */
public final class ImageFrameSpec {
    public static final int MIN_BLOCKS = 1;
    public static final int MAX_BLOCKS = 32;
    public static final int MAX_PIXELS = 1024;
    public static final int MAX_BYTES = 2 * 1024 * 1024; // 2 MB
    public static final int CHUNK_BYTES = 24 * 1024;     // 24 KB ağ parçası

    public enum FitMode {
        STRETCH,
        FIT,
        CROP;

        public FitMode next() {
            FitMode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static FitMode parse(String text) {
            if (text == null) {
                return FIT;
            }
            for (FitMode mode : values()) {
                if (mode.key().equalsIgnoreCase(text)) {
                    return mode;
                }
            }
            return FIT;
        }
    }

    private ImageFrameSpec() {
    }

    public static int clampBlocks(int value) {
        return Math.clamp(value, MIN_BLOCKS, MAX_BLOCKS);
    }

    /** İzin verilen http/https bağlantısı mı? Localhost ve özel ağ (SSRF) adreslerini engeller. */
    public static boolean isAllowedUrl(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > 2048) {
            return false;
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            return false;
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            return false;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return false;
        }
        return !isPrivateOrLocalHost(host);
    }

    /** Localhost, loopback, link-local ve RFC1918 özel IP'leri reddeder. */
    public static boolean isPrivateOrLocalHost(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
        }
        if (h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".internal")
                || h.equals("::1") || h.equals("0:0:0:0:0:0:0:1") || h.startsWith("fc") || h.startsWith("fd") || h.startsWith("fe80:")) {
            return true;
        }
        String[] parts = h.split("\\.");
        if (parts.length == 4) {
            try {
                int a = Integer.parseInt(parts[0]);
                int b = Integer.parseInt(parts[1]);
                int c = Integer.parseInt(parts[2]);
                int d = Integer.parseInt(parts[3]);
                if (a < 0 || a > 255 || b < 0 || b > 255 || c < 0 || c > 255 || d < 0 || d > 255) {
                    return true;
                }
                if (a == 0 || a == 10 || a == 127) {
                    return true;
                }
                if (a == 169 && b == 254) {
                    return true;
                }
                if (a == 172 && b >= 16 && b <= 31) {
                    return true;
                }
                if (a == 192 && b == 168) {
                    return true;
                }
                if (a == 100 && b >= 64 && b <= 127) {
                    return true;
                }
            } catch (NumberFormatException ignored) {
                // Alan adı
            }
        }
        return false;
    }

    /** PNG bayt boyutunun sınır içinde olduğunu doğrular. */
    public static boolean isValidSize(int byteLength) {
        return byteLength > 0 && byteLength <= MAX_BYTES;
    }

    /** Hedef en fazla MAX_PIXELS x MAX_PIXELS olacak şekilde en-boy oranını koruyan piksel boyutu. */
    public static int[] scaledDimensions(int srcW, int srcH) {
        if (srcW <= 0 || srcH <= 0) {
            return new int[] {1, 1};
        }
        if (srcW <= MAX_PIXELS && srcH <= MAX_PIXELS) {
            return new int[] {srcW, srcH};
        }
        double scale = Math.min((double) MAX_PIXELS / srcW, (double) MAX_PIXELS / srcH);
        return new int[] {Math.max(1, (int) Math.round(srcW * scale)), Math.max(1, (int) Math.round(srcH * scale))};
    }

    /**
     * Çizim dikdörtgeni ve UV kırpma hesabı:
     * {@code [x0, y0, x1, y1, u0, v0, u1, v1]} — (x,y) [0..1] pano alanı, (u,v) [0..1] doku koordinatı.
     */
    public static float[] layout(int frameW, int frameH, int imgW, int imgH, FitMode mode) {
        if (imgW <= 0 || imgH <= 0 || frameW <= 0 || frameH <= 0 || mode == FitMode.STRETCH) {
            return new float[] {0F, 0F, 1F, 1F, 0F, 0F, 1F, 1F};
        }
        double frameAspect = (double) frameW / frameH;
        double imgAspect = (double) imgW / imgH;
        if (mode == FitMode.FIT) {
            if (imgAspect > frameAspect) {
                float h = (float) (frameAspect / imgAspect);
                float pad = (1F - h) * 0.5F;
                return new float[] {0F, pad, 1F, 1F - pad, 0F, 0F, 1F, 1F};
            } else {
                float w = (float) (imgAspect / frameAspect);
                float pad = (1F - w) * 0.5F;
                return new float[] {pad, 0F, 1F - pad, 1F, 0F, 0F, 1F, 1F};
            }
        }
        // CROP
        if (imgAspect > frameAspect) {
            float uSpan = (float) (frameAspect / imgAspect);
            float pad = (1F - uSpan) * 0.5F;
            return new float[] {0F, 0F, 1F, 1F, pad, 0F, 1F - pad, 1F};
        } else {
            float vSpan = (float) (imgAspect / frameAspect);
            float pad = (1F - vSpan) * 0.5F;
            return new float[] {0F, 0F, 1F, 1F, 0F, pad, 1F, 1F - pad};
        }
    }
}
