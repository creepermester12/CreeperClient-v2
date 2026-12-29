package com.creeper.mixin;

import com.creeper.Config;
import com.creeper.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.TextVisitFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(TextVisitFactory.class)
public class NameProtectMixin {
    @ModifyVariable(method = "visitFormatted(Ljava/lang/String;ILnet/minecraft/text/Style;Lnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String protect(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Module.NAMEPROTECT.enabled || mc == null || mc.getSession() == null) return text;
        return text.replace(mc.getSession().getUsername(), Config.fakeName);
    }
}
