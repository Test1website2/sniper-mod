package com.neonsniper;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Which players are currently prone. The same set is consulted by the pose mixin on both logical sides:
 * the server is authoritative and broadcasts changes so every client renders the same pose.
 */
public final class ProneManager {
    private ProneManager() {}

    private static final Set<UUID> PRONE = ConcurrentHashMap.newKeySet();

    public static boolean isProne(Entity entity) {
        return entity instanceof PlayerEntity && PRONE.contains(entity.getUuid());
    }

    public static void set(UUID id, boolean prone) {
        if (prone) PRONE.add(id); else PRONE.remove(id);
    }

    public static void clear() {
        PRONE.clear();
    }

    // ---------------------------------------------------------------- server side
    public static void serverSet(MinecraftServer server, ServerPlayerEntity player, boolean prone) {
        set(player.getUuid(), prone);
        if (server == null) return;
        Payloads.ProneSync payload = new Payloads.ProneSync(player.getUuid(), prone);
        for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
            sendIfPossible(other, payload);
        }
    }

    public static void sendAllTo(ServerPlayerEntity joined) {
        for (UUID id : PRONE) {
            sendIfPossible(joined, new Payloads.ProneSync(id, true));
        }
    }

    public static void sendIfPossible(ServerPlayerEntity player, net.minecraft.network.packet.CustomPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.getId())) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
