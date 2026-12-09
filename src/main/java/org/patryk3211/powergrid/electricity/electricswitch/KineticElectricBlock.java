package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import nl.melonstudios.create.util.interfaces.IRotate;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;

/** An electric block that takes Create rotation (upstream ElectricKineticBlock / HorizontalKineticBlock + IElectric). */
public abstract class KineticElectricBlock extends ElectricBlock implements IRotate {
    public KineticElectricBlock(Material material) {
        super(material);
    }

    @Override
    public int getLightOpacity(IBlockState state, IBlockAccess world, BlockPos pos) { return 0; }

    @Override
    public abstract boolean hasShaftTowards(World world, BlockPos pos, IBlockState state, EnumFacing side);

    @Override
    public abstract EnumFacing.Axis getRotationAxis(IBlockState state);
}
