package org.patryk3211.powergrid.circuits.compat;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/** stand-in for upstream SparkParticleData.explodeParticles (spark particles are another group's) */
public final class Sparks {
    private Sparks() {}
    public static void explodeParticles(World world, double x, double y, double z, EnumFacing dir, int count) {
        for (int i = 0; i < count; i++) {
            double vx = (world.rand.nextDouble() - .5) * .2, vy = world.rand.nextDouble() * .2, vz = (world.rand.nextDouble() - .5) * .2;
            world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, x, y, z, vx, vy, vz);
        }
    }
}
