package com.catadmirer.infuse.mixin;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Gives access to the otherwise private pierce level of an arrow (used by Strength). */
@Mixin(AbstractArrow.class)
public interface AbstractArrowInvoker {
    @Invoker("setPierceLevel")
    void infuse$setPierceLevel(byte level);
}
