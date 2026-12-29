package com.creeper.mixin;

import com.creeper.PvpModules;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void creeper$beforeAttackEntity(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (PvpModules.onBreachSwapAttack(player, target)) {
            ci.cancel();
        }
    }

    @Inject(method = "attackEntity", at = @At("TAIL"))
    private void creeper$afterAttackEntity(PlayerEntity player, Entity target, CallbackInfo ci) {
        PvpModules.onVanillaAttackIssued(player, target);
    }
}
