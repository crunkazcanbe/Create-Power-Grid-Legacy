package org.patryk3211.powergrid.compat;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.patryk3211.powergrid.collections.PGRegistry;

/** Blazing Acid (upstream ModdedFluids: mixed from redstone + blaze powder + water, used to etch circuits / fill batteries). */
public final class ModdedFluids {
    private ModdedFluids() {}
    public static Fluid ACID;
    public static BlockFluidClassic ACID_BLOCK;

    public static void register() {
        ACID = new Fluid("powergrid_acid", new ResourceLocation("powergrid", "block/acid_still"), new ResourceLocation("powergrid", "block/acid_flow"))
                .setUnlocalizedName("powergrid.acid").setDensity(1100).setViscosity(1200).setLuminosity(4);
        if (!FluidRegistry.registerFluid(ACID)) ACID = FluidRegistry.getFluid("powergrid_acid");
        FluidRegistry.addBucketForFluid(ACID);
        ACID_BLOCK = new BlockFluidClassic(ACID, Material.WATER) {
            @Override
            public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
                if (!world.isRemote && entity instanceof EntityLivingBase && world.getTotalWorldTime() % 10 == 0)
                    entity.attackEntityFrom(new DamageSource("acid"), 1.5f);
            }
        };
        PGRegistry.block("acid", ACID_BLOCK, false);
        ACID_BLOCK.setCreativeTab(null);
    }
}
