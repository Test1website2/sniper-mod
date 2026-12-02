package com.neonsniper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.hit.HitResult;

/** Server-side rifle logic: magazine, reload, scope state, shooting, animation ids and the far-away glint. */
public final class SniperServer {
    private SniperServer() {}

    private static final class State {
        boolean scoped;
        int scopeProgress;          // 0..SCOPE_RAISE_TICKS, drives the raise animation
        int reload;                 // ticks remaining, 0 = not reloading
        int cooldown;
        int fireAnim;
        int glintCooldown = 15;
        int lastAnim = -1;
        ItemStack animStack;        // the stack whose animation id we last touched
        double lastX, lastZ;
        boolean moving;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, ServerWorld> WORLDS = new HashMap<>();

    public static void clear() {
        STATES.clear();
        WORLDS.clear();
    }

    public static void forget(UUID id) {
        State st = STATES.remove(id);
        if (st != null) resetAnim(st);
        WORLDS.remove(id);
    }

    private static State state(ServerPlayerEntity p) {
        return STATES.computeIfAbsent(p.getUuid(), k -> new State());
    }

    // ===================================================================== per tick
    public static void tickWorld(ServerWorld world) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            WORLDS.put(p.getUuid(), world);
            tickPlayer(world, p);
        }
        BulletManager.tick(world);
    }

    private static void tickPlayer(ServerWorld world, ServerPlayerEntity p) {
        State st = STATES.get(p.getUuid());
        ItemStack held = p.getMainHandStack();
        boolean holding = held.getItem() instanceof SniperRifleItem;

        if (!holding) {
            if (st != null) {
                resetAnim(st);
                if (st.scoped || st.reload > 0) {
                    st.scoped = false;
                    st.reload = 0;
                    sync(p, st);
                }
                st.scopeProgress = 0;
                st.fireAnim = 0;
            }
            return;
        }

        if (st == null) {
            st = new State();
            STATES.put(p.getUuid(), st);
        }
        if (st.animStack != held) {                 // swapped to another rifle stack
            resetAnim(st);
            st.animStack = held;
            st.lastAnim = -1;
            st.reload = 0;
            st.fireAnim = 0;
        }

        double dx = p.getX() - st.lastX, dz = p.getZ() - st.lastZ;
        st.moving = dx * dx + dz * dz > 0.0009;
        st.lastX = p.getX();
        st.lastZ = p.getZ();

        boolean sprint = p.isSprinting();
        if (st.scoped && (st.reload > 0 || sprint)) {
            st.scoped = false;
            sync(p, st);
        }

        // ---- reload timeline
        if (st.reload > 0) {
            int elapsed = SniperConfig.RELOAD_TICKS - st.reload;
            reloadSounds(p, elapsed);
            st.reload--;
            if (st.reload == 0) {
                SniperRifleItem.setAmmo(held, SniperConfig.MAG_SIZE);
                sync(p, st);
            }
        }

        // ---- scope raise progress
        if (st.scoped && st.scopeProgress < SniperConfig.SCOPE_RAISE_TICKS) st.scopeProgress++;
        else if (!st.scoped && st.scopeProgress > 0) st.scopeProgress--;

        // ---- glint for far-away players
        if (st.scoped && st.scopeProgress >= SniperConfig.SCOPE_RAISE_TICKS) {
            if (--st.glintCooldown <= 0) {
                st.glintCooldown = 25 + p.getRandom().nextInt(25);
                emitGlint(world, p);
            }
        } else {
            st.glintCooldown = Math.min(st.glintCooldown, 15);
        }

        // ---- animation id for the item model
        int anim = computeAnim(p, st, sprint);
        if (anim != st.lastAnim) {
            SniperRifleItem.setAnim(held, anim);
            st.lastAnim = anim;
        }

        if (st.cooldown > 0) st.cooldown--;
        if (st.fireAnim > 0) st.fireAnim--;
    }

    private static int computeAnim(ServerPlayerEntity p, State st, boolean sprint) {
        if (st.reload > 0) {
            int frame = (SniperConfig.RELOAD_TICKS - st.reload) / 2;
            return SniperConfig.ANIM_RELOAD_BASE + MathHelper.clamp(frame, 0, 27);
        }
        if (st.scoped && st.scopeProgress >= SniperConfig.SCOPE_RAISE_TICKS) return SniperConfig.ANIM_SCOPED;
        if (st.fireAnim > 0) {
            int frame = SniperConfig.FIRE_ANIM_TICKS - st.fireAnim;
            return SniperConfig.ANIM_FIRE_BASE + MathHelper.clamp(frame, 0, SniperConfig.FIRE_ANIM_TICKS - 1);
        }
        if (st.scopeProgress > 0) return SniperConfig.ANIM_RAISE_BASE + st.scopeProgress;
        if (sprint) return SniperConfig.ANIM_SPRINT_BASE + ((p.age / 4) & 3);
        return SniperConfig.ANIM_IDLE;
    }

    private static void resetAnim(State st) {
        if (st.animStack != null && st.animStack.getItem() instanceof SniperRifleItem) {
            SniperRifleItem.setAnim(st.animStack, SniperConfig.ANIM_IDLE);
        }
        st.animStack = null;
        st.lastAnim = -1;
    }

    private static void reloadSounds(ServerPlayerEntity p, int elapsed) {
        switch (elapsed) {
            case 0 -> sound(p, SoundEvents.BLOCK_LEVER_CLICK, 0.5f, 1.6f);
            case 8 -> sound(p, SoundEvents.BLOCK_PISTON_CONTRACT, 0.35f, 2.0f);
            case 32 -> sound(p, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 0.6f, 1.7f);
            case 46 -> sound(p, SoundEvents.ITEM_CROSSBOW_LOADING_MIDDLE, 0.7f, 1.4f);
            case 51 -> sound(p, SoundEvents.ITEM_CROSSBOW_LOADING_END, 0.7f, 1.4f);
            default -> { }
        }
    }

    // ===================================================================== requests from clients
    public static void onScope(ServerPlayerEntity p, boolean want) {
        if (!(p.getMainHandStack().getItem() instanceof SniperRifleItem)) return;
        State st = state(p);
        if (want && (st.reload > 0 || p.isSprinting())) {
            sync(p, st);                            // tell the client it is not allowed to scope right now
            return;
        }
        st.scoped = want;
    }

    public static void onReload(ServerPlayerEntity p) {
        ItemStack stack = p.getMainHandStack();
        if (!(stack.getItem() instanceof SniperRifleItem)) return;
        State st = state(p);
        if (st.reload > 0 || SniperRifleItem.getAmmo(stack) >= SniperConfig.MAG_SIZE) return;
        startReload(p, st);
    }

    private static void startReload(ServerPlayerEntity p, State st) {
        st.reload = SniperConfig.RELOAD_TICKS;
        st.scoped = false;
        st.fireAnim = 0;
        sync(p, st);
    }

    public static void onFire(ServerPlayerEntity p, float yaw, float pitch) {
        ItemStack stack = p.getMainHandStack();
        if (!(stack.getItem() instanceof SniperRifleItem)) return;
        ServerWorld world = WORLDS.get(p.getUuid());
        if (world == null) return;

        State st = state(p);
        if (st.reload > 0 || st.cooldown > 0) return;

        int ammo = SniperRifleItem.getAmmo(stack);
        if (ammo <= 0) {                            // magazine empty -> reload (unlimited reserve ammo)
            startReload(p, st);
            return;
        }

        // The client sends its exact crosshair direction; reject absurd values.
        if (Math.abs(MathHelper.wrapDegrees(yaw - p.getYaw())) > 30f || Math.abs(pitch - p.getPitch()) > 30f) {
            yaw = p.getYaw();
            pitch = p.getPitch();
        }
        pitch = MathHelper.clamp(pitch, -90f, 90f);

        float spread = spreadDegrees(p, st);
        if (spread > 0f) {
            yaw += (float) (p.getRandom().nextGaussian() * spread * 0.5);
            pitch += (float) (p.getRandom().nextGaussian() * spread * 0.5);
        }
        Vec3d dir = Vec3d.fromPolar(pitch, yaw);

        SniperRifleItem.setAmmo(stack, ammo - 1);
        st.cooldown = SniperConfig.FIRE_COOLDOWN;
        st.fireAnim = SniperConfig.FIRE_ANIM_TICKS;

        BulletManager.spawn(world, p, p.getEyePos(), dir);

        // suppressed: quiet, low "thup" instead of a gunshot
        world.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_ARROW_SHOOT,
                SoundCategory.PLAYERS, 0.4f, 1.9f);
        world.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_PISTON_CONTRACT,
                SoundCategory.PLAYERS, 0.12f, 2.0f);
    }

    /** 0 when scoped and standing still = perfectly accurate. */
    private static float spreadDegrees(ServerPlayerEntity p, State st) {
        boolean scopedIn = st.scoped && st.scopeProgress >= SniperConfig.SCOPE_RAISE_TICKS;
        float s = scopedIn ? 0.0f : 2.6f;
        if (st.moving) s += scopedIn ? 0.5f : 1.6f;
        if (!p.isOnGround()) s += 2.0f;
        if (ProneManager.isProne(p)) s *= 0.45f;
        else if (p.isSneaking()) s *= 0.75f;
        return s;
    }

    // ===================================================================== glint
    private static void emitGlint(ServerWorld world, ServerPlayerEntity shooter) {
        Vec3d look = shooter.getRotationVector();
        Vec3d lens = shooter.getEyePos().add(look.multiply(0.9));
        for (ServerPlayerEntity viewer : world.getPlayers()) {
            if (viewer == shooter) continue;
            double dist = viewer.getEyePos().distanceTo(lens);
            if (dist < SniperConfig.GLINT_MIN_DISTANCE || dist > SniperConfig.GLINT_MAX_DISTANCE) continue;
            Vec3d toViewer = viewer.getEyePos().subtract(lens).normalize();
            if (look.dotProduct(toViewer) < 0.55) continue;        // lens must face the viewer
            HitResult hit = world.raycast(new RaycastContext(lens, viewer.getEyePos(),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
            if (hit.getType() != HitResult.Type.MISS) continue;    // line of sight required
            float intensity = (float) MathHelper.clamp(0.45 + dist / 250.0, 0.45, 1.0);
            ProneManager.sendIfPossible(viewer, new Payloads.Glint(lens.x, lens.y, lens.z, intensity));
        }
    }

    // ===================================================================== helpers
    private static void sync(ServerPlayerEntity p, State st) {
        ProneManager.sendIfPossible(p, new Payloads.State(st.scoped, st.reload));
    }

    private static void sound(ServerPlayerEntity p, SoundEvent event, float volume, float pitch) {
        ServerWorld world = WORLDS.get(p.getUuid());
        if (world != null) {
            world.playSound(null, p.getX(), p.getY(), p.getZ(), event, SoundCategory.PLAYERS, volume, pitch);
        }
    }
}
