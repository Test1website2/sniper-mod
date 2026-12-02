package com.neonsniper;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Bullets are simulated on the server as fast projectiles (no entity): each tick they advance
 * {@link SniperConfig#BULLET_SPEED} blocks, ray-testing blocks and entities along the way, up to
 * {@link SniperConfig#MAX_RANGE} blocks. Every tick's flight segment is sent to clients to draw the blue tail.
 */
public final class BulletManager {
    private BulletManager() {}

    private static final class Bullet {
        final ServerWorld world;
        final UUID shooter;
        final int shooterId;
        Vec3d pos;
        final Vec3d dir;
        double traveled;
        boolean dead;

        Bullet(ServerWorld world, UUID shooter, int shooterId, Vec3d pos, Vec3d dir) {
            this.world = world;
            this.shooter = shooter;
            this.shooterId = shooterId;
            this.pos = pos;
            this.dir = dir;
        }
    }

    private record EntityHit(LivingEntity entity, Vec3d pos) {}

    private static final List<Bullet> BULLETS = new ArrayList<>();

    public static void spawn(ServerWorld world, ServerPlayerEntity shooter, Vec3d origin, Vec3d dir) {
        BULLETS.add(new Bullet(world, shooter.getUuid(), shooter.getId(), origin, dir.normalize()));
    }

    public static void tick(ServerWorld world) {
        Iterator<Bullet> it = BULLETS.iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            if (b.world != world) continue;
            step(b);
            if (b.dead) it.remove();
        }
    }

    private static void step(Bullet b) {
        ServerWorld world = b.world;
        Vec3d tickStart = b.pos;
        double remaining = SniperConfig.BULLET_SPEED;

        while (!b.dead && remaining > 1.0e-6) {
            double step = Math.min(remaining, 16.0);
            double rangeLeft = SniperConfig.MAX_RANGE - b.traveled;
            boolean endOfRange = step >= rangeLeft;
            if (endOfRange) step = rangeLeft;

            Vec3d from = b.pos;
            Vec3d to = from.add(b.dir.multiply(step));

            // never force-load chunks: the bullet simply stops where the loaded world ends
            if (!chunkLoaded(world, to) || to.y < world.getBottomY() - 16 || to.y > world.getBottomY() + world.getHeight() + 64) {
                b.dead = true;
                break;
            }

            BlockHitResult blockHit = world.raycast(new RaycastContext(from, to,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
            boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
            Vec3d segmentEnd = hitBlock ? blockHit.getPos() : to;

            EntityHit entityHit = findEntity(b, from, segmentEnd);
            if (entityHit != null) {
                b.pos = entityHit.pos();
                onEntityHit(b, entityHit);
                b.dead = true;
                break;
            }
            if (hitBlock) {
                b.pos = segmentEnd;
                onBlockHit(b, blockHit);
                b.dead = true;
                break;
            }

            b.pos = to;
            b.traveled += step;
            remaining -= step;
            if (endOfRange) b.dead = true;
        }

        sendTracer(b, tickStart, b.pos);
    }

    private static boolean chunkLoaded(ServerWorld world, Vec3d p) {
        int cx = MathHelper.floor(p.x) >> 4;
        int cz = MathHelper.floor(p.z) >> 4;
        return world.getChunkManager().getWorldChunk(cx, cz) != null;
    }

    private static EntityHit findEntity(Bullet b, Vec3d from, Vec3d to) {
        Box sweep = new Box(from, to).expand(1.0);
        EntityHit best = null;
        double bestDist = Double.MAX_VALUE;
        List<Entity> candidates = b.world.getOtherEntities(null, sweep, e ->
                e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && !e.getUuid().equals(b.shooter));
        for (Entity e : candidates) {
            Box box = e.getBoundingBox().expand(0.1);
            Vec3d hit = box.contains(from) ? from : box.raycast(from, to).orElse(null);
            if (hit == null) continue;
            double d = from.squaredDistanceTo(hit);
            if (d < bestDist) {
                bestDist = d;
                best = new EntityHit((LivingEntity) e, hit);
            }
        }
        return best;
    }

    private static void onEntityHit(Bullet b, EntityHit hit) {
        LivingEntity target = hit.entity();
        boolean head = hit.pos().y >= target.getEyeY() - 0.3;
        float damage = head ? SniperConfig.HEAD_DAMAGE : SniperConfig.BODY_DAMAGE;

        PlayerEntity shooter = b.world.getPlayerByUuid(b.shooter);
        DamageSource source = shooter != null
                ? b.world.getDamageSources().playerAttack(shooter)
                : b.world.getDamageSources().generic();
        target.damage(b.world, source, damage);

        b.world.spawnParticles(ParticleTypes.CRIT, hit.pos().x, hit.pos().y, hit.pos().z, 8, 0.15, 0.15, 0.15, 0.2);
        b.world.spawnParticles(new DustParticleEffect(0x39B6FF, 1.0f), hit.pos().x, hit.pos().y, hit.pos().z,
                6, 0.15, 0.15, 0.15, 0.0);
        if (shooter instanceof ServerPlayerEntity sp) {
            // classic "ding" hit marker for the shooter
            sp.networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.PROJECTILE_HIT_PLAYER, 0.0f));
        }
    }

    private static void onBlockHit(Bullet b, BlockHitResult hit) {
        Vec3d p = hit.getPos();
        BlockState state = b.world.getBlockState(hit.getBlockPos());
        b.world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, state), p.x, p.y, p.z, 8, 0.1, 0.1, 0.1, 0.05);
        b.world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 6, 0.1, 0.1, 0.1, 0.25);
        b.world.playSound(null, p.x, p.y, p.z, state.getSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.5f, 1.7f);
    }

    private static void sendTracer(Bullet b, Vec3d from, Vec3d to) {
        if (from.squaredDistanceTo(to) < 0.01) return;
        Vec3d mid = from.add(to).multiply(0.5);
        Payloads.Tracer payload = new Payloads.Tracer(b.shooterId, from.x, from.y, from.z, to.x, to.y, to.z);
        for (ServerPlayerEntity p : b.world.getPlayers()) {
            if (p.squaredDistanceTo(mid) > 1200.0 * 1200.0) continue;
            ProneManager.sendIfPossible(p, payload);
        }
    }
}
