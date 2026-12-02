package com.neonsniper;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;

public class NeonSniperMod implements ModInitializer {
    public static final String MOD_ID = "neonsniper";

    private static MinecraftServer server;

    @Override
    public void onInitialize() {
        ModComponents.init();
        ModItems.init();
        Payloads.registerTypes();

        // ---- client -> server requests
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Fire.ID,
                (payload, ctx) -> SniperServer.onFire(ctx.player(), payload.yaw(), payload.pitch()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Reload.ID,
                (payload, ctx) -> SniperServer.onReload(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Scope.ID,
                (payload, ctx) -> SniperServer.onScope(ctx.player(), payload.scoped()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Prone.ID,
                (payload, ctx) -> ProneManager.serverSet(server, ctx.player(), payload.prone()));

        // ---- server lifecycle
        ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            server = null;
            SniperServer.clear();
            ProneManager.clear();
        });
        ServerTickEvents.END_WORLD_TICK.register(SniperServer::tickWorld);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> ProneManager.sendAllTo(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, s) -> {
            SniperServer.forget(handler.player.getUuid());
            ProneManager.serverSet(s, handler.player, false);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity sp && ProneManager.isProne(sp)) {
                ProneManager.serverSet(server, sp, false);
            }
        });

        // ---- the rifle is not a melee weapon / block breaker
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) ->
                holdingSniper(player) ? ActionResult.FAIL : ActionResult.PASS);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                holdingSniper(player) ? ActionResult.FAIL : ActionResult.PASS);
    }

    public static boolean holdingSniper(PlayerEntity player) {
        return player.getMainHandStack().getItem() instanceof SniperRifleItem;
    }
}
