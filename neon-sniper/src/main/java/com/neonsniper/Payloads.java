package com.neonsniper;

import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Payloads {
    private Payloads() {}

    private static <T extends CustomPayload> CustomPayload.Id<T> id(String path) {
        return new CustomPayload.Id<>(Identifier.of(NeonSniperMod.MOD_ID, path));
    }

    // ------------------------------------------------------------ client -> server
    public record Fire(float yaw, float pitch) implements CustomPayload {
        public static final Id<Fire> ID = id("fire");
        public static final PacketCodec<RegistryByteBuf, Fire> CODEC = PacketCodec.of(
                (v, buf) -> { buf.writeFloat(v.yaw); buf.writeFloat(v.pitch); },
                buf -> new Fire(buf.readFloat(), buf.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Reload() implements CustomPayload {
        public static final Id<Reload> ID = id("reload");
        public static final PacketCodec<RegistryByteBuf, Reload> CODEC = PacketCodec.unit(new Reload());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Scope(boolean scoped) implements CustomPayload {
        public static final Id<Scope> ID = id("scope");
        public static final PacketCodec<RegistryByteBuf, Scope> CODEC = PacketCodec.of(
                (v, buf) -> buf.writeBoolean(v.scoped),
                buf -> new Scope(buf.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Prone(boolean prone) implements CustomPayload {
        public static final Id<Prone> ID = id("prone");
        public static final PacketCodec<RegistryByteBuf, Prone> CODEC = PacketCodec.of(
                (v, buf) -> buf.writeBoolean(v.prone),
                buf -> new Prone(buf.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    // ------------------------------------------------------------ server -> client
    /** Authoritative scope + reload state for the receiving player. */
    public record State(boolean scoped, int reloadTicks) implements CustomPayload {
        public static final Id<State> ID = id("state");
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.of(
                (v, buf) -> { buf.writeBoolean(v.scoped); buf.writeVarInt(v.reloadTicks); },
                buf -> new State(buf.readBoolean(), buf.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** One tick's worth of bullet flight, drawn client-side as the blue tail. */
    public record Tracer(int shooterId, double sx, double sy, double sz, double ex, double ey, double ez)
            implements CustomPayload {
        public static final Id<Tracer> ID = id("tracer");
        public static final PacketCodec<RegistryByteBuf, Tracer> CODEC = PacketCodec.of(
                (v, buf) -> {
                    buf.writeVarInt(v.shooterId);
                    buf.writeDouble(v.sx); buf.writeDouble(v.sy); buf.writeDouble(v.sz);
                    buf.writeDouble(v.ex); buf.writeDouble(v.ey); buf.writeDouble(v.ez);
                },
                buf -> new Tracer(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readDouble(), buf.readDouble(), buf.readDouble()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ProneSync(UUID player, boolean prone) implements CustomPayload {
        public static final Id<ProneSync> ID = id("prone_sync");
        public static final PacketCodec<RegistryByteBuf, ProneSync> CODEC = PacketCodec.of(
                (v, buf) -> { buf.writeUuid(v.player); buf.writeBoolean(v.prone); },
                buf -> new ProneSync(buf.readUuid(), buf.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Sun-glint off a distant sniper's lens. */
    public record Glint(double x, double y, double z, float intensity) implements CustomPayload {
        public static final Id<Glint> ID = id("glint");
        public static final PacketCodec<RegistryByteBuf, Glint> CODEC = PacketCodec.of(
                (v, buf) -> { buf.writeDouble(v.x); buf.writeDouble(v.y); buf.writeDouble(v.z); buf.writeFloat(v.intensity); },
                buf -> new Glint(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Must run on both sides (common initializer). */
    public static void registerTypes() {
        PayloadTypeRegistry.playC2S().register(Fire.ID, Fire.CODEC);
        PayloadTypeRegistry.playC2S().register(Reload.ID, Reload.CODEC);
        PayloadTypeRegistry.playC2S().register(Scope.ID, Scope.CODEC);
        PayloadTypeRegistry.playC2S().register(Prone.ID, Prone.CODEC);
        PayloadTypeRegistry.playS2C().register(State.ID, State.CODEC);
        PayloadTypeRegistry.playS2C().register(Tracer.ID, Tracer.CODEC);
        PayloadTypeRegistry.playS2C().register(ProneSync.ID, ProneSync.CODEC);
        PayloadTypeRegistry.playS2C().register(Glint.ID, Glint.CODEC);
    }
}
