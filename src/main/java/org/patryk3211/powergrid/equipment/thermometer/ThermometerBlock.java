/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.thermometer;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;

/** Dial thermometer: reads the temperature of the device it is stuck on (or ambient); right-click resets the max needle. */
public class ThermometerBlock extends Block implements ITileEntityProvider {
    public static final PropertyDirection FACING = CustomProperties.FACING;

    private static final VoxelShaper SHAPER = VoxelShaper.forDirectional(
            VoxelShape.box(1, 1, 0, 15, 15, 2), EnumFacing.NORTH
    ).withVerticalShapes(VoxelShape.box(1, 14, 1, 15, 16, 15));

    public ThermometerBlock() {
        super(Material.IRON);
        setHardness(1.5f);
        setHarvestLevel("pickaxe", 0);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getIndex(); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byIndex(meta & 7)); }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, facing.getOpposite());
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(world.getTileEntity(pos) instanceof ThermometerBlockEntity be) {
            if(!world.isRemote) be.resetMax();
            return true;
        }
        return false;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return SHAPER.get(state.getValue(FACING)).bounds();
    }

    @Override public boolean hasComparatorInputOverride(IBlockState state) { return true; }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return world.getTileEntity(pos) instanceof ThermometerBlockEntity be ? be.redstoneOutput : 0;
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }

    @Override public IBlockState withRotation(IBlockState state, Rotation rot) { return state.withProperty(FACING, rot.rotate(state.getValue(FACING))); }
    @Override public IBlockState withMirror(IBlockState state, Mirror m) { return state.withRotation(m.toRotation(state.getValue(FACING))); }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World world, int meta) { return new ThermometerBlockEntity(); }
}
