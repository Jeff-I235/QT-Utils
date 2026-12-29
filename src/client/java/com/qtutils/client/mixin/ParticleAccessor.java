package com.qtutils.client.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//Where a particle is, and where it was a tick ago
@Mixin(Particle.class)
public interface ParticleAccessor {

    @Accessor("xo")
    double qtutils$getXo();

    @Accessor("yo")
    double qtutils$getYo();

    @Accessor("zo")
    double qtutils$getZo();

    @Accessor("x")
    double qtutils$getX();

    @Accessor("y")
    double qtutils$getY();

    @Accessor("z")
    double qtutils$getZ();
}
