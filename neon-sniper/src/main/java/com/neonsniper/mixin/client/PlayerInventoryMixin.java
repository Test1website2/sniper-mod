package com.neonsniper.mixin.client;

import com.neonsniper.client.ClientState;
import com.neonsniper.client.NeonSniperClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.entity.player.PlayerInventory;

/** Mouse wheel changes scope zoom (instead of the hotbar slot) while scoped in. */
@Mixin(PlayerInventory.class)
public abstract class PlayerInventoryMixin {
    @Inject(method = "scrollInHotbar", at = @At("HEAD"), cancellable = true, require = 0)
    private void neonsniper$scrollZoom(double scrollAmount, CallbackInfo ci) {
        if (ClientState.scoped) {
            NeonSniperClient.adjustZoom(scrollAmount > 0 ? 1 : -1);
            ci.cancel();
        }
    }
}
