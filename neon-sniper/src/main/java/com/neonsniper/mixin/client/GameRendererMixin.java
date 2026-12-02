package com.neonsniper.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.neonsniper.client.ClientState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.render.GameRenderer;

/** Real optical zoom: narrows the field of view by the scope magnification. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float neonsniper$zoom(float original) {
        float fov = original;
        if (ClientState.overlayActive()) {
            double half = Math.tan(Math.toRadians(original) / 2.0);
            fov = (float) Math.toDegrees(2.0 * Math.atan(half / ClientState.zoom()));
        }
        ClientState.lastFov = fov;
        return fov;
    }
}
