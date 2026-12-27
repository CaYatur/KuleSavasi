package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.SmokeCloud;
import com.cayadev.kulesavasi.net.SmokePayload;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Oyuncu Sis TNT bulutunun içine girdiğinde yumuşak ve gerçekçi beyaz-gri sis uygular (Körlük olmadan). */
public final class SmokeFog {
    private static List<SmokeCloud> clouds = List.of();
    private static float smoothed = 0F;

    private SmokeFog() {
    }

    static void update(SmokePayload payload) {
        clouds = payload.clouds();
    }

    static void clear() {
        clouds = List.of();
        smoothed = 0F;
    }

    private static float density(Vec3 cam) {
        float peak = 0F;
        for (SmokeCloud cloud : clouds) {
            float d = cloud.densityAt(cam.x, cam.y, cam.z);
            if (d > peak) {
                peak = d;
            }
        }
        smoothed += (peak - smoothed) * 0.22F;
        if (smoothed < 0.005F && peak == 0F) {
            smoothed = 0F;
        }
        return smoothed;
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (clouds.isEmpty() && smoothed <= 0F) {
            return;
        }
        float d = density(event.getCamera().position());
        if (d <= 0.01F) {
            return;
        }
        // Yumuşak CS2 beyaz-gri sis tonu.
        event.setRed(event.getRed() + (0.89F - event.getRed()) * d);
        event.setGreen(event.getGreen() + (0.91F - event.getGreen()) * d);
        event.setBlue(event.getBlue() + (0.94F - event.getBlue()) * d);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (clouds.isEmpty() && smoothed <= 0F) {
            return;
        }
        float d = density(event.getCamera().position());
        if (d <= 0.01F) {
            return;
        }
        float targetNear = Math.max(0.15F, 2.2F * (1.0F - d * 0.85F));
        float targetFar = Math.max(2.6F, 24.0F * (1.0F - d * 0.88F));
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), targetNear));
        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), targetFar));
    }
}
