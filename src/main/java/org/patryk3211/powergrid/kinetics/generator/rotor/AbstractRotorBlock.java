/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.rotor;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import nl.melonstudios.create.kinetics.contraption.IWrenchable;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.kinetics.generator.IRotorAssemblyPart;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** A rotor assembly segment block (induction rotors; the commutators override the state set). */
public abstract class AbstractRotorBlock extends Block implements IRotorAssemblyPart, IWrenchable, ITileEntityProvider {
    public static final PropertyEnum<EnumFacing.Axis> AXIS = CustomProperties.AXIS;
    protected Supplier<? extends TileEntity> tileFactory;

    public AbstractRotorBlock() {
        super(Material.IRON);
        setHardness(3f);
        setResistance(6f);
        setSoundType(net.minecraft.block.SoundType.METAL);
        setHarvestLevel("pickaxe", 0);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AXIS);
    }

    @Override
    public int getMetaFromState(IBlockState state) { return state.getValue(AXIS).ordinal(); }

    @Override
    public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(AXIS, EnumFacing.Axis.values()[meta % 3]); }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) { return tileFactory.get(); }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    public static boolean hasPositive(IBlockAccess world, BlockPos pos, EnumFacing.Axis axis) {
        IBlockState state = world.getBlockState(pos.offset(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis)));
        return state.getBlock() instanceof IRotorAssemblyPart assembly && assembly.canConnect(state, EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, axis));
    }

    public static boolean hasNegative(IBlockAccess world, BlockPos pos, EnumFacing.Axis axis) {
        IBlockState state = world.getBlockState(pos.offset(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, axis)));
        return state.getBlock() instanceof IRotorAssemblyPart assembly && assembly.canConnect(state, EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        EnumFacing.Axis preferredAxis = null;
        for(EnumFacing.Axis axis : EnumFacing.Axis.values()) {
            if(hasPositive(world, pos, axis) || hasNegative(world, pos, axis)) {
                if(preferredAxis != null) {
                    preferredAxis = null;
                    break;
                }
                preferredAxis = axis;
            }
        }
        if(preferredAxis == null) {
            var look = placer.getLookVec();
            preferredAxis = EnumFacing.getFacingFromVector((float) look.x, (float) look.y, (float) look.z).getAxis();
        }
        return getDefaultState().withProperty(AXIS, preferredAxis);
    }

    @Override
    public boolean canConnect(IBlockState state, EnumFacing dir) {
        return state.getValue(AXIS) == dir.getAxis();
    }

    public EnumFacing.Axis getAssemblyRotationAxis(IBlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        IBlockState n = rotatedForWrench(state, side);
        if(n == null || n == state) return false;
        if(!world.isRemote) {
            world.setBlockState(pos, n, 3);
            var behaviour = BlockEntityBehaviour.get(world, pos, RotorBehaviour.TYPE);
            if(behaviour != null)
                behaviour.checkConnectivity(null);
        }
        return true;
    }

    @Nullable
    protected IBlockState rotatedForWrench(IBlockState state, EnumFacing side) {
        var axis = state.getValue(AXIS);
        if(axis == side.getAxis()) return null;
        return state.withProperty(AXIS, EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis).rotateAround(side.getAxis()).getAxis());
    }

    @Override
    public boolean onSneakWrenched(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if(world.isRemote) return true;
        if(!player.isCreative()) player.inventory.addItemStackToInventory(new ItemStack(this));
        world.setBlockToAir(pos);
        return true;
    }

    @Override
    public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int param) {
        TileEntity te = world.getTileEntity(pos);
        return te != null && te.receiveClientEvent(id, param);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        var axis = state.getValue(AXIS);
        return state.withProperty(AXIS, rot.rotate(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis)).getAxis());
    }
}
