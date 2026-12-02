package com.neonsniper.mixin;

import com.neonsniper.ProneManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;

/** Forces the crawling (swimming) pose on land while the player is prone. Runs on client and server. */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "updatePose", at = @At("TAIL"))
    private void neonsniper$prone(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (!ProneManager.isProne(self)) return;
        if (self.isFallFlying() || self.isSleeping() || self.hasVehicle() || self.isSpectator()
                || self.getAbilities().flying || self.isClimbing()) {
            return;
        }
        self.setPose(EntityPose.SWIMMING);
    }
}
