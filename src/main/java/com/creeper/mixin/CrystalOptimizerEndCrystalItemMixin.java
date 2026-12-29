package com.creeper.mixin;

import com.creeper.CrystalOptimizer;
import net.minecraft.entity.Entity;
import net.minecraft.item.EndCrystalItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(EndCrystalItem.class)
public class CrystalOptimizerEndCrystalItemMixin {
    @ModifyVariable(method = "useOnBlock", at = @At("STORE"), ordinal = 0)
    private List<Entity> creeper$removeHiddenCrystals(List<Entity> obstructing) {
        return obstructing.stream().filter(entity -> !CrystalOptimizer.isHidden(entity)).toList();
    }
}
