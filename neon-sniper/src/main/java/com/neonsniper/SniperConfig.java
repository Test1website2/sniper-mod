package com.neonsniper;

/** All gameplay tuning in one place. */
public final class SniperConfig {
    private SniperConfig() {}

    public static final int MAG_SIZE = 5;
    public static final int RELOAD_TICKS = 56;       // 2.8 s
    public static final int FIRE_COOLDOWN = 22;      // bolt-action pace
    public static final int FIRE_ANIM_TICKS = 16;

    public static final double BULLET_SPEED = 56.0;  // blocks per tick (1120 blocks/s)
    public static final double MAX_RANGE = 700.0;    // blocks
    public static final float BODY_DAMAGE = 16.0f;
    public static final float HEAD_DAMAGE = 40.0f;

    public static final double[] ZOOM_LEVELS = {2, 3, 4, 6, 8, 10, 12, 16, 20, 24, 32};
    public static final int DEFAULT_ZOOM_INDEX = 4;
    public static final int SCOPE_RAISE_TICKS = 5;

    public static final float RECOIL_PITCH = 0.9f;   // degrees, deliberately gentle
    public static final float RECOIL_YAW = 0.25f;

    public static final double GLINT_MIN_DISTANCE = 24.0;
    public static final double GLINT_MAX_DISTANCE = 450.0;

    // animation ids stored in custom_model_data[0] (must match tools/generate_assets.py)
    public static final int ANIM_IDLE = 0;
    public static final int ANIM_FIRE_BASE = 1;      // 1..16
    public static final int ANIM_RELOAD_BASE = 20;   // 20..47
    public static final int ANIM_SPRINT_BASE = 60;   // 60..63
    public static final int ANIM_RAISE_BASE = 79;    // 80..84 = base + progress(1..5)
    public static final int ANIM_SCOPED = 85;
}
