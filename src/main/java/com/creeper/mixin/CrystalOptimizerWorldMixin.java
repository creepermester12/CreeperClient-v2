package com.creeper.mixin;

import com.creeper.CrystalOptimizer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

@Mixin(ClientWorld.class)
public abstract class CrystalOptimizerWorldMixin {
    @Inject(method = "getEntities", at = @At("RETURN"), cancellable = true)
    private void creeper$hideKeptCrystalsFromRendering(CallbackInfoReturnable<Iterable<Entity>> cir) {
        cir.setReturnValue(CrystalOptimizer.hide(cir.getReturnValue()));
    }

    @Inject(method = "handlePlayerActionResponse", at = @At("HEAD"))
    private void creeper$acknowledgeCrystalAttack(int sequence, CallbackInfo ci) {
        CrystalOptimizer.acknowledge(sequence);
    }
}

@Mixin(World.class)
abstract class CrystalOptimizerLookupMixin {
    @ModifyVariable(method = "getEntitiesByType", at = @At("HEAD"), argsOnly = true)
    private <T extends Entity> Predicate<? super T> creeper$hideKeptCrystals(
            Predicate<? super T> predicate) {
        return entity -> !CrystalOptimizer.isHidden(entity) && predicate.test(entity);
    }

    @ModifyVariable(method = "getOtherEntities", at = @At("HEAD"), argsOnly = true)
    private Predicate<? super Entity> creeper$hideKeptCrystalsFromOtherEntities(
            Predicate<? super Entity> predicate) {
        return entity -> !CrystalOptimizer.isHidden(entity) && predicate.test(entity);
    }
}
