/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.housing;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import nl.melonstudios.create.kinetics.contraption.IWrenchable;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.kinetics.generator.winding.IWindingConnectable;

/**
 * Generator housing: joins windings on both of its open sides into one (series) winding group. Horizontal housing: open
 * towards FACING and up/down (UP); vertical housing: open towards FACING and FACING turned counter-clockwise.
 */
public class GeneratorHousing extends Block implements IWrenchable, IWindingConnectable {
    public static final PropertyDirection HORIZONTAL_FACING = CustomProperties.HORIZONTAL_FACING;
    public static final PropertyBool UP = PropertyBool.create("up");
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(1 / 16d, 1 / 16d, 1 / 16d, 15 / 16d, 15 / 16d, 15 / 16d);

    public final boolean vertical;

    public GeneratorHousing(boolean vertical) {
        super(Material.IRON);
        this.vertical = vertical;
        setHardness(3f);
        setResistance(6f);
        setSoundType(net.minecraft.block.SoundType.METAL);
        setHarvestLevel("pickaxe", 0);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return vertical ? new BlockStateContainer(this, HORIZONTAL_FACING) : new BlockStateContainer(this, HORIZONTAL_FACING, UP);
    }

    @Override
    public int damageDropped(IBlockState state) { return 0; }

    @Override
    public int getMetaFromState(IBlockState state) {
        int m = state.getValue(HORIZONTAL_FACING).getHorizontalIndex();
        return vertical ? m : m | (state.getValue(UP) ? 4 : 0);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        IBlockState s = getDefaultState().withProperty(HORIZONTAL_FACING, EnumFacing.byHorizontalIndex(meta & 3));
        return vertical ? s : s.withProperty(UP, (meta & 4) != 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState s = getDefaultState().withProperty(HORIZONTAL_FACING, placer.getHorizontalFacing());
        return vertical ? s : s.withProperty(UP, hitY > 0.5f);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) { return SHAPE; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }

    @Override
    public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }

    @Override
    public boolean canConnect(IBlockState state, EnumFacing side) {
        if(vertical) {
            var face = state.getValue(HORIZONTAL_FACING);
            return side == face || side == face.rotateYCCW();
        }
        if(side.getAxis() == EnumFacing.Axis.Y) {
            var up = state.getValue(UP);
            return (up && side == EnumFacing.UP) || (!up && side == EnumFacing.DOWN);
        }
        return side == state.getValue(HORIZONTAL_FACING);
    }

    @Override
    public EnumFacing getOtherSide(IBlockState state, EnumFacing sideIn) {
        if(vertical)
            return sideIn == state.getValue(HORIZONTAL_FACING) ? sideIn.rotateYCCW() : sideIn.rotateY();
        if(sideIn.getAxis() == EnumFacing.Axis.Y)
            return state.getValue(HORIZONTAL_FACING);
        return state.getValue(UP) ? EnumFacing.UP : EnumFacing.DOWN;
    }

    /** upstream getRotatedBlockState (incl. switching between the horizontal and vertical housing) */
    private IBlockState rotated(IBlockState state, EnumFacing targetedFace) {
        var facing = state.getValue(HORIZONTAL_FACING);
        if(vertical) {
            var secondFacing = facing.rotateYCCW();
            IBlockState h = PGRegistry.block("generator_housing").getDefaultState();
            switch(targetedFace.getAxis()) {
                case Y: return state.withProperty(HORIZONTAL_FACING, facing.rotateY());
                case X:
                    if(facing.getAxis() == EnumFacing.Axis.X)
                        return h.withProperty(HORIZONTAL_FACING, facing).withProperty(UP, secondFacing.getAxisDirection() != facing.getAxisDirection());
                    return h.withProperty(HORIZONTAL_FACING, secondFacing).withProperty(UP, facing.getAxisDirection() != secondFacing.getAxisDirection());
                default:
                    if(facing.getAxis() == EnumFacing.Axis.Z)
                        return h.withProperty(HORIZONTAL_FACING, facing).withProperty(UP, secondFacing.getAxisDirection() == facing.getAxisDirection());
                    return h.withProperty(HORIZONTAL_FACING, secondFacing).withProperty(UP, facing.getAxisDirection() == secondFacing.getAxisDirection());
            }
        }
        if(targetedFace.getAxis() == EnumFacing.Axis.Y)
            return state.withProperty(HORIZONTAL_FACING, facing.rotateY());
        IBlockState v = PGRegistry.block("vertical_generator_housing").getDefaultState();
        if(targetedFace.getAxis() == facing.getAxis())
            return v.withProperty(HORIZONTAL_FACING, state.getValue(UP) ? facing.rotateY() : facing);
        var up = state.getValue(UP);
        if(up)
            return facing.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? state.withProperty(HORIZONTAL_FACING, facing.getOpposite()) : state.withProperty(UP, false);
        return facing.getAxisDirection() == EnumFacing.AxisDirection.NEGATIVE ? state.withProperty(HORIZONTAL_FACING, facing.getOpposite()) : state.withProperty(UP, true);
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(!world.isRemote) world.setBlockState(pos, rotated(state, side), 3);
        return true;
    }

    @Override
    public boolean onSneakWrenched(World world, BlockPos pos, IBlockState state, net.minecraft.entity.player.EntityPlayer player) {
        if(world.isRemote) return true;
        if(!player.isCreative()) player.inventory.addItemStackToInventory(new net.minecraft.item.ItemStack(this));
        world.setBlockToAir(pos);
        return true;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(HORIZONTAL_FACING, rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(HORIZONTAL_FACING)));
    }
}
