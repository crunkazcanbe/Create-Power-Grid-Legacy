/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * PART (0 = start / main block, 1 = middle, 2 = end), CASE_LEFT and CASE_RIGHT are worked out from the neighbours in
 * getActualState (1.12 metadata holds 16 states); the start is always the block at the negative end of the run.
 * Like upstream, its coil is wired through a Device Connector on an end face of the magnetic axis.
 */
package org.patryk3211.powergrid.kinetics.generator.winding;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import nl.melonstudios.create.block.BlockKineticRotatedPillarBase;
import nl.melonstudios.create.init.BlockInit;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.kinetics.generator.housing.GeneratorHousing;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.BiConsumer;

public class WindingBlock extends ElectricBlock implements IWindingConnectable, org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    public static final PropertyEnum<EnumFacing.Axis> AXIS = CustomProperties.AXIS;
    public static final PropertyInteger PART = PropertyInteger.create("part", 0, 2);
    public static final PropertyBool ALONG_FIRST_AXIS = CustomProperties.ALONG_FIRST_AXIS;
    public static final PropertyBool CASE_RIGHT = PropertyBool.create("right");
    public static final PropertyBool CASE_LEFT = PropertyBool.create("left");

    private static final VoxelShaper HORIZONTAL_END_SHAPER = VoxelShaper.forDirectional(VoxelShape.union(
            VoxelShape.box(2, 3, 3, 14, 13, 16), VoxelShape.box(0, 6, 6, 16, 10, 10)), EnumFacing.SOUTH);
    private static final VoxelShaper VERTICAL_END_SHAPER = VoxelShaper.forDirectional(VoxelShape.union(
            VoxelShape.box(3, 2, 3, 13, 14, 16), VoxelShape.box(6, 0, 6, 10, 16, 10)), EnumFacing.SOUTH);
    private static final VoxelShaper HORIZONTAL_MIDDLE_SHAPER = VoxelShaper.forAxis(VoxelShape.box(2, 3, 0, 14, 13, 16), EnumFacing.Axis.Z);
    private static final VoxelShaper VERTICAL_MIDDLE_SHAPER = VoxelShaper.forAxis(VoxelShape.box(3, 2, 0, 13, 14, 16), EnumFacing.Axis.Z);

    public WindingBlock() {
        super(Material.IRON);
        setHardness(2f);
        setSoundType(net.minecraft.block.SoundType.METAL);
        tile(WindingBlockEntity::new);
        // like upstream: the winding has no wire terminals of its own - put a Device Connector on an end face of the
        // magnetic axis and hang the wires on the connector's terminals (IAcceptConnector below)
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> new TerminalBoundingBox[0])
                .withShapeMapper(WindingBlock::shape)
                .build());
    }


    private static VoxelShape shape(IBlockState state) {
        var part = state.getValue(PART);
        var along = state.getValue(ALONG_FIRST_AXIS);
        if(part == 0 || part == 2) {
            var dir = EnumFacing.getFacingFromAxis(part == 0 ? EnumFacing.AxisDirection.POSITIVE : EnumFacing.AxisDirection.NEGATIVE, state.getValue(AXIS));
            return (along ? VERTICAL_END_SHAPER : HORIZONTAL_END_SHAPER).get(dir);
        }
        return (along ? VERTICAL_MIDDLE_SHAPER : HORIZONTAL_MIDDLE_SHAPER).get(state.getValue(AXIS));
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        builder.add(AXIS);
        builder.add(PART);
        builder.add(ALONG_FIRST_AXIS);
        builder.add(CASE_RIGHT);
        builder.add(CASE_LEFT);
    }

    @Override
    protected boolean isMetaProperty(IProperty<?> p) {
        return p == AXIS || p == ALONG_FIRST_AXIS;
    }

    private boolean sameRun(IBlockState a, IBlockState b) {
        return b.getBlock() == this && b.getValue(AXIS) == a.getValue(AXIS) && b.getValue(ALONG_FIRST_AXIS) == a.getValue(ALONG_FIRST_AXIS);
    }

    /** 0 = start (negative end), 1 = middle, 2 = end */
    public int part(IBlockAccess world, BlockPos pos, IBlockState state) {
        var axis = state.getValue(AXIS);
        var neg = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, axis);
        boolean hasNeg = sameRun(state, world.getBlockState(pos.offset(neg)));
        boolean hasPos = sameRun(state, world.getBlockState(pos.offset(neg.getOpposite())));
        if(!hasNeg) return 0;
        return hasPos ? 1 : 2;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        state = state.withProperty(PART, part(world, pos, state));
        var axis = getParallelCheckAxis(state);
        var left = canConnect(state, false, world.getBlockState(pos.offset(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, axis))));
        var right = canConnect(state, true, world.getBlockState(pos.offset(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis))));
        return state.withProperty(CASE_LEFT, left).withProperty(CASE_RIGHT, right);
    }

    /** every block of the winding at pos (start first) */
    public void walk(World world, BlockPos pos, BiConsumer<BlockPos, IBlockState> callback) {
        var state = world.getBlockState(pos);
        if(state.getBlock() != this) return;
        var neg = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, state.getValue(AXIS));
        var p = pos;
        while(sameRun(state, world.getBlockState(p.offset(neg)))) p = p.offset(neg);
        while(true) {
            var s = world.getBlockState(p);
            if(!sameRun(state, s)) break;
            callback.accept(p, s);
            p = p.offset(neg.getOpposite());
        }
    }

    @Nullable
    public BlockPos getMainBlockPos(World world, BlockPos pos) {
        if(!world.isBlockLoaded(pos, false)) return null;
        var state = world.getBlockState(pos);
        if(state.getBlock() != this) return null;
        var neg = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, state.getValue(AXIS));
        var p = pos;
        while(world.isBlockLoaded(p.offset(neg), false) && sameRun(state, world.getBlockState(p.offset(neg)))) p = p.offset(neg);
        return p;
    }

    public static boolean canConnect(IBlockState thisState, boolean positive, IBlockState state) {
        if(state.getBlock() instanceof WindingBlock) {
            return state.getValue(AXIS) == thisState.getValue(AXIS) && state.getValue(ALONG_FIRST_AXIS) == thisState.getValue(ALONG_FIRST_AXIS);
        } else if(state.getBlock() instanceof GeneratorHousing housing) {
            var parallelAxis = getParallelCheckAxisOf(thisState);
            var expectedFacing = EnumFacing.getFacingFromAxis(positive ? EnumFacing.AxisDirection.NEGATIVE : EnumFacing.AxisDirection.POSITIVE, parallelAxis);
            if(!housing.vertical) {
                if(parallelAxis.isHorizontal())
                    return state.getValue(GeneratorHousing.HORIZONTAL_FACING) == expectedFacing;
                return state.getValue(GeneratorHousing.UP) == !positive;
            }
            if(parallelAxis.isVertical())
                return false;
            var housingFacing = state.getValue(GeneratorHousing.HORIZONTAL_FACING);
            return housingFacing == expectedFacing || housingFacing.rotateYCCW() == expectedFacing;
        }
        return false;
    }

    @Override
    public boolean canConnect(IBlockState state, EnumFacing side) {
        return getParallelCheckAxis(state) == side.getAxis();
    }

    @Override
    public EnumFacing getOtherSide(IBlockState state, EnumFacing sideIn) {
        return sideIn.getOpposite();
    }

    public EnumFacing.Axis getParallelCheckAxis(IBlockState state) {
        return getParallelCheckAxisOf(state);
    }

    public static EnumFacing.Axis getParallelCheckAxisOf(IBlockState state) {
        var along = state.getValue(ALONG_FIRST_AXIS);
        switch(state.getValue(AXIS)) {
            case X: return along ? EnumFacing.Axis.Z : EnumFacing.Axis.Y;
            case Y: return along ? EnumFacing.Axis.X : EnumFacing.Axis.Z;
            default: return along ? EnumFacing.Axis.X : EnumFacing.Axis.Y;
        }
    }

    /** upstream: a Device Connector goes on either end face of the magnetic axis (not on a middle block) */
    @Override
    public boolean canConnect(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side) {
        state = state.getActualState(world, pos);
        return side.getAxis() == getMagneticAxis(state) && state.getValue(PART) != 1;
    }

    @Override
    public boolean isPolarized() {
        return true;
    }

    public EnumFacing.Axis getMagneticAxis(IBlockState state) {
        var along = state.getValue(ALONG_FIRST_AXIS);
        switch(state.getValue(AXIS)) {
            case X: return along ? EnumFacing.Axis.Y : EnumFacing.Axis.Z;
            case Y: return along ? EnumFacing.Axis.Z : EnumFacing.Axis.X;
            default: return along ? EnumFacing.Axis.Y : EnumFacing.Axis.X;
        }
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof WindingBlockEntity w)
            w.onNeighborChanged(fromPos);
    }

    /** breaking any block of a winding turns the rest back into shafts (the end blocks were shafts) */
    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        drops.add(new ItemStack(PGRegistry.item("copper_coil")));
        int part = world instanceof World w ? part(w, pos, state) : 1;
        if(part != 1) drops.add(new ItemStack(BlockInit.SHAFT));
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(PGRegistry.item("copper_coil"));
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        return false;
    }

    /** sneak-wrench: take the whole winding back (coils + the end shafts turn back into shafts) */
    @Override
    public boolean onSneakWrenched(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if(world.isRemote) return true;
        var mag = getMagneticAxis(state);
        java.util.List<BlockPos> blocks = new java.util.ArrayList<>();
        java.util.List<Integer> parts = new java.util.ArrayList<>();
        walk(world, pos, (p, s) -> { blocks.add(p); parts.add(part(world, p, s)); });
        for(int i = 0; i < blocks.size(); i++) {
            var p = blocks.get(i);
            if(!player.isCreative()) player.inventory.addItemStackToInventory(new ItemStack(PGRegistry.item("copper_coil")));
            world.setBlockState(p, Blocks.AIR.getDefaultState(), 3);
            if(parts.get(i) != 1) {
                if(p.equals(pos)) {
                    if(!player.isCreative()) player.inventory.addItemStackToInventory(new ItemStack(BlockInit.SHAFT));
                } else {
                    world.setBlockState(p, BlockInit.SHAFT.getDefaultState().withProperty(BlockKineticRotatedPillarBase.AXIS, mag), 3);
                }
            }
        }
        return true;
    }
}
