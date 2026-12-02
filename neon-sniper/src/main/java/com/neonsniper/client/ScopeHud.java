package com.neonsniper.client;

import com.neonsniper.SniperConfig;
import com.neonsniper.SniperRifleItem;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Scope picture, duplex mil-dot reticle, range/zoom read-out, ammo counter and the far-away glint flare. */
public final class ScopeHud {
    private ScopeHud() {}

    private static final int CYAN = 0x19E6FF;
    private static final int BLACK = 0x000000;

    public static void render(DrawContext g, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        boolean holding = mc.player.getMainHandStack().getItem() instanceof SniperRifleItem;
        if (holding && ClientState.overlayActive()) drawScope(g, mc);
        if (holding) drawAmmo(g, mc);
        drawGlints(g, mc);
    }

    // ------------------------------------------------------------------ scope
    private static void drawScope(DrawContext g, MinecraftClient mc) {
        int w = g.getScaledWindowWidth();
        int h = g.getScaledWindowHeight();
        float fade = Math.min(1f, (ClientState.scopeTicks - SniperConfig.SCOPE_RAISE_TICKS) / 3f);
        int a = (int) (255 * fade) << 24;
        int black = a | BLACK;
        int ring = a | CYAN;

        int cx = w / 2, cy = h / 2;
        int R = (int) (h * 0.46f);

        // everything outside the lens is black
        g.fill(0, 0, w, cy - R, black);
        g.fill(0, cy + R, w, h, black);
        double ri = R - 3;
        for (int y = cy - R; y < cy + R; y++) {
            double dy = y + 0.5 - cy;
            double half = Math.sqrt(Math.max(0, (double) R * R - dy * dy));
            int x1 = (int) Math.floor(cx - half);
            int x2 = (int) Math.ceil(cx + half);
            if (x1 > 0) g.fill(0, y, x1, y + 1, black);
            if (x2 < w) g.fill(x2, y, w, y + 1, black);
            // neon lens ring
            if (Math.abs(dy) < ri) {
                double hi = Math.sqrt(ri * ri - dy * dy);
                int i1 = (int) Math.floor(cx - hi);
                int i2 = (int) Math.ceil(cx + hi);
                g.fill(x1, y, i1, y + 1, ring);
                g.fill(i2, y, x2, y + 1, ring);
            } else {
                g.fill(x1, y, x2, y + 1, ring);
            }
        }

        drawReticle(g, cx, cy, R, a);

        // read-outs
        TextRenderer tr = mc.textRenderer;
        String zoom = "x" + trimZoom(ClientState.zoom());
        g.drawText(tr, zoom, cx - tr.getWidth(zoom) / 2, cy + (int) (R * 0.80), 0xFF000000 | CYAN, true);

        String rng = "RNG ---";
        HitResult hit = mc.player.raycast(SniperConfig.MAX_RANGE, 1.0f, false);
        if (hit.getType() != HitResult.Type.MISS) {
            rng = "RNG " + (int) hit.getPos().distanceTo(mc.player.getEyePos()) + " m";
        }
        g.drawText(tr, rng, cx - tr.getWidth(rng) / 2, cy - (int) (R * 0.80), 0xFF000000 | CYAN, true);
    }

    /** Duplex reticle: thick outer posts, fine centre cross, mil-dots every 0.09R, illuminated centre dot. */
    private static void drawReticle(DrawContext g, int cx, int cy, int R, int a) {
        int post = Math.max(1, R / 90);
        int inner = (int) (R * 0.30);
        int gap = Math.max(2, (int) (R * 0.025));
        int outer = R - 4;
        int black = a | BLACK;
        int cyan = a | CYAN;

        // thick posts (left, right, top, bottom)
        g.fill(cx - outer, cy - post, cx - inner, cy + post + 1, black);
        g.fill(cx + inner, cy - post, cx + outer, cy + post + 1, black);
        g.fill(cx - post, cy - outer, cx + post + 1, cy - inner, black);
        g.fill(cx - post, cy + inner, cx + post + 1, cy + outer, black);

        // fine cross
        g.fill(cx - inner, cy, cx - gap, cy + 1, black);
        g.fill(cx + gap, cy, cx + inner, cy + 1, black);
        g.fill(cx, cy - inner, cx + 1, cy - gap, black);
        g.fill(cx, cy + gap, cx + 1, cy + inner, black);

        // mil-dots
        int md = Math.max(4, (int) (R * 0.09));
        for (int k = 1; k <= 3; k++) {
            int d = k * md;
            if (d >= inner) break;
            g.fill(cx - d - 1, cy - 1, cx - d + 2, cy + 2, black);
            g.fill(cx + d - 1, cy - 1, cx + d + 2, cy + 2, black);
            g.fill(cx - 1, cy - d - 1, cx + 2, cy - d + 2, black);
            g.fill(cx - 1, cy + d - 1, cx + 2, cy + d + 2, black);
        }

        // illuminated centre dot
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, cyan);
    }

    private static String trimZoom(double z) {
        return z == Math.floor(z) ? Integer.toString((int) z) : String.format("%.1f", z);
    }

    // ------------------------------------------------------------------ ammo
    private static void drawAmmo(DrawContext g, MinecraftClient mc) {
        int w = g.getScaledWindowWidth();
        int h = g.getScaledWindowHeight();
        TextRenderer tr = mc.textRenderer;
        int ammo = SniperRifleItem.getAmmo(mc.player.getMainHandStack());

        String text = "NS-700  " + ammo + " / " + SniperConfig.MAG_SIZE + "  \u221E";
        g.drawText(tr, text, w - tr.getWidth(text) - 12, h - 34, 0xFF000000 | CYAN, true);

        // magazine pips
        int px = w - 12 - SniperConfig.MAG_SIZE * 8;
        for (int i = 0; i < SniperConfig.MAG_SIZE; i++) {
            int color = i < ammo ? (0xFF000000 | CYAN) : 0x66808080;
            g.fill(px + i * 8, h - 22, px + i * 8 + 5, h - 14, color);
        }

        if (ClientState.reloadLeft > 0) {
            float p = 1f - (float) ClientState.reloadLeft / SniperConfig.RELOAD_TICKS;
            int bw = 80, bx = w / 2 - bw / 2, by = h / 2 + 24;
            g.fill(bx - 1, by - 1, bx + bw + 1, by + 5, 0xAA000000);
            g.fill(bx, by, bx + (int) (bw * p), by + 4, 0xFF000000 | CYAN);
            String label = "RELOADING";
            g.drawText(tr, label, w / 2 - tr.getWidth(label) / 2, by - 12, 0xFFFFFFFF, true);
        }
    }

    // ------------------------------------------------------------------ glint flare
    private static void drawGlints(DrawContext g, MinecraftClient mc) {
        if (ClientState.GLINTS.isEmpty()) return;
        Entity cam = mc.getCameraEntity();
        if (cam == null) return;

        int w = g.getScaledWindowWidth();
        int h = g.getScaledWindowHeight();
        Vec3d eye = cam.getEyePos();
        Vec3d fwd = Vec3d.fromPolar(cam.getPitch(), cam.getYaw());
        Vec3d up = Vec3d.fromPolar(cam.getPitch() - 90f, cam.getYaw());
        Vec3d right = fwd.crossProduct(up);
        double fov = Math.toRadians(ClientState.lastFov > 1f ? ClientState.lastFov : 70f);
        double tanHalf = Math.tan(fov / 2.0);
        double aspect = (double) w / h;

        for (ClientState.Glint glint : ClientState.GLINTS) {
            Vec3d d = new Vec3d(glint.x, glint.y, glint.z).subtract(eye);
            double depth = d.dotProduct(fwd);
            if (depth <= 0.5) continue;
            double sx = d.dotProduct(right) / depth;
            double sy = d.dotProduct(up) / depth;
            int px = (int) (w / 2.0 + sx / (tanHalf * aspect) * (w / 2.0));
            int py = (int) (h / 2.0 - sy / tanHalf * (h / 2.0));
            if (px < -40 || px > w + 40 || py < -40 || py > h + 40) continue;

            float life = glint.life / 10f;
            float k = glint.intensity * life;
            int len = (int) (6 + 26 * k);
            int core = ((int) (255 * Math.min(1f, k + 0.2f)) << 24) | 0xE8FDFF;
            int halo = ((int) (140 * k) << 24) | CYAN;

            g.fill(px - len, py, px + len + 1, py + 1, halo);           // horizontal flare
            g.fill(px, py - len, px + 1, py + len + 1, halo);           // vertical flare
            int s = (int) (2 + 4 * k);
            g.fill(px - s, py - s, px + s + 1, py + s + 1, halo);
            g.fill(px - 1, py - 1, px + 2, py + 2, core);
            g.fill(px - len / 2, py - 1, px + len / 2 + 1, py + 2, core);
        }
    }
}
