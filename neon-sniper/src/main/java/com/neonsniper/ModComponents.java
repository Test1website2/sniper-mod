package com.neonsniper;

import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModComponents {
    private ModComponents() {}

    /** Rounds left in the magazine. */
    public static final ComponentType<Integer> AMMO = Registry.register(
            Registries.DATA_COMPONENT_TYPE,
            Identifier.of(NeonSniperMod.MOD_ID, "ammo"),
            ComponentType.<Integer>builder().codec(Codec.INT).packetCodec(PacketCodecs.VAR_INT).build());

    public static void init() {}
}
