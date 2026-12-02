package com.neonsniper.client;

import java.util.ArrayList;
import java.util.List;

import com.neonsniper.SniperConfig;

/** Purely client-side scope / recoil / glint state. */
public final class ClientState {
    private ClientState() {}

    public static boolean scoped;
    public static int scopeTicks;
    public static int zoomIndex = SniperConfig.DEFAULT_ZOOM_INDEX;
    public static int reloadLeft;
    public static int cooldown;
    public static float recoilPitch;
    public static float recoilYaw;
    public static volatile float lastFov = 70f;

    public static final class Glint {
        public final double x, y, z;
        public final float intensity;
        public int life = 10;
        Glint(double x, double y, double z, float intensity) {
            this.x = x; this.y = y; this.z = z; this.intensity = intensity;
        }
    }

    public static final List<Glint> GLINTS = new ArrayList<>();

    public static void addGlint(double x, double y, double z, float intensity) {
        GLINTS.add(new Glint(x, y, z, intensity));
    }

    /** True once the rifle has been raised and the scope picture is showing. */
    public static boolean overlayActive() {
        return scoped && scopeTicks > SniperConfig.SCOPE_RAISE_TICKS;
    }

    public static double zoom() {
        return SniperConfig.ZOOM_LEVELS[Math.max(0, Math.min(SniperConfig.ZOOM_LEVELS.length - 1, zoomIndex))];
    }

    public static void resetAll() {
        scoped = false;
        scopeTicks = 0;
        reloadLeft = 0;
        cooldown = 0;
        recoilPitch = 0;
        recoilYaw = 0;
        GLINTS.clear();
    }
}
