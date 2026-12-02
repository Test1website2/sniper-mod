package com.neonsniper.mixin.client;

import com.neonsniper.client.ClientState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;

/** Slows mouse look while scoped so high zoom stays controllable and precise. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private double neonsniper$scaleYaw(double delta) {
        return neonsniper$scale(delta);
    }

    @ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private double neonsniper$scalePitch(double delta) {
        return neonsniper$scale(delta);
    }

    private double neonsniper$scale(double delta) {
        if (ClientState.overlayActive() && (Object) this == MinecraftClient.getInstance().player) {
            return delta / Math.pow(ClientState.zoom(), 0.85);
        }
        return delta;
    }
}
