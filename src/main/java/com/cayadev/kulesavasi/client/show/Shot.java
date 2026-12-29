package com.cayadev.kulesavasi.client.show;

/**
 * Kameranın bir andaki hâli.
 *
 * @param yaw   Minecraft'taki gibi: 0 güneye (+z) bakar
 * @param pitch artı değer aşağı bakar
 * @param fov   dikey görüş açısı, derece
 */
public record Shot(double x, double y, double z, double yaw, double pitch, double roll, double fov) {
    /** Verilen yerden verilen noktaya bakar. */
    static Shot look(double x, double y, double z, double tx, double ty, double tz, double fov) {
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        return new Shot(x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, flat)), 0, fov);
    }

    /** İki çekim arasında yumuşak geçiş; {@code part} 0 ile 1 arası. */
    static Shot between(Shot a, Shot b, double part) {
        double turn = ((b.yaw - a.yaw) % 360 + 540) % 360 - 180;
        return new Shot(mix(a.x, b.x, part), mix(a.y, b.y, part), mix(a.z, b.z, part), a.yaw + turn * part, mix(a.pitch, b.pitch, part),
                mix(a.roll, b.roll, part), mix(a.fov, b.fov, part));
    }

    Shot shaken(double dyaw, double dpitch, double droll) {
        return new Shot(x, y, z, yaw + dyaw, pitch + dpitch, roll + droll, fov);
    }

    static double mix(double a, double b, double part) {
        return a + (b - a) * part;
    }

    /** 0'dan 1'e yumuşak geçiş. */
    static double smooth(double from, double to, double value) {
        double part = Math.clamp((value - from) / (to - from), 0, 1);
        return part * part * (3 - 2 * part);
    }

    /** Dünyadaki yerin ekrandaki yeri ve göze uzaklığı; arkada kalıyorsa null. */
    double[] project(double px, double py, double pz, double width, double height) {
        double[] r = right();
        double[] u = up();
        double[] f = forward();
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double depth = dx * f[0] + dy * f[1] + dz * f[2];
        if (depth < .3) {
            return null;
        }
        double zoom = height / 2 / Math.tan(Math.toRadians(fov / 2)) / depth;
        return new double[] {width / 2 + (dx * r[0] + dy * r[1] + dz * r[2]) * zoom, height / 2 - (dx * u[0] + dy * u[1] + dz * u[2]) * zoom, depth};
    }

    // Kameranın eksenleri, ışık lekeleri ve dumanlar hep göze dönsün diye

    double[] right() {
        double a = Math.toRadians(yaw);
        return new double[] {-Math.cos(a), 0, -Math.sin(a)};
    }

    double[] forward() {
        double a = Math.toRadians(yaw);
        double b = Math.toRadians(pitch);
        return new double[] {-Math.sin(a) * Math.cos(b), -Math.sin(b), Math.cos(a) * Math.cos(b)};
    }

    double[] up() {
        double[] r = right();
        double[] f = forward();
        return new double[] {r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0]};
    }
}
