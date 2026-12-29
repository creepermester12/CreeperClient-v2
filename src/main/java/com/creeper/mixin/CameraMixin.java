package com.creeper.mixin;

import com.creeper.Freecam;
import com.creeper.Module;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void freecam(World area, Entity focused, boolean third, boolean inverse, float tickProgress, CallbackInfo ci) {
        if (!Module.FREECAM.enabled) return;
        setRotation(Freecam.yaw, Freecam.pitch);
        setPos(Freecam.prev.lerp(Freecam.pos, tickProgress));
        thirdPerson = true;
    }
}
