/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.inductionrotor;

import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.*;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.kinetics.generator.rotor.AbstractRotorBlock;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Generator commutator (and the vertical one, brushes below / above): the DC output of a rotor assembly. Its two
 * terminals are the brushes; which one is + follows the spin direction (upstream terminalsFlipped).
 */
public class CommutatorBlock extends AbstractRotorBlock implements IElectric {
    public static final PropertyDirection HORIZONTAL_FACING = CustomProperties.HORIZONTAL_FACING;
    public static final PropertyBool UP = PropertyBool.create("up");

    private static final TerminalBoundingBox[] TERMINALS_HORIZONTAL = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 0, 14, 6, 3, 16, 9).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 13, 14, 7, 16, 16, 10).withColor(IDecoratedTerminal.BLUE)
    };

    public final boolean vertical;
    private final BlockStateTerminalCollection terminals;

    public CommutatorBlock(boolean vertical) {
        this.vertical = vertical;
        tileFactory = CommutatorBlockEntity::new;
        VoxelShaper base = VoxelShaper.forHorizontalAxis(VoxelShape.union(
                VoxelShape.box(0, 0, 3, 16, 12, 13), VoxelShape.box(0, 12, 6, 3, 16, 9), VoxelShape.box(13, 12, 7, 16, 16, 10)), EnumFacing.Axis.Z);
        VoxelShaper up = VoxelShaper.forHorizontalAxis(VoxelShape.union(
                VoxelShape.box(0, 4, 2, 16, 12, 14), VoxelShape.box(0, 12, 6, 3, 16, 9), VoxelShape.box(13, 12, 7, 16, 16, 10)), EnumFacing.Axis.Z);
        VoxelShaper down = VoxelShaper.forHorizontalAxis(VoxelShape.union(
                VoxelShape.box(0, 4, 2, 16, 12, 14), VoxelShape.box(0, 0, 7, 3, 4, 10), VoxelShape.box(13, 0, 6, 16, 4, 9)), EnumFacing.Axis.Z);
        terminals = BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> {
                    var facing = state.getValue(HORIZONTAL_FACING);
                    boolean isUp = !vertical || state.getValue(UP);
                    return BlockStateTerminalCollection.each(TERMINALS_HORIZONTAL, t -> {
                        if(!isUp) t = t.rotateAroundX(180);
                        return t.rotateAroundY((int) facing.getHorizontalAngle() - 180);
                    });
                })
                .withShapeMapper(state -> {
                    var axis = state.getValue(HORIZONTAL_FACING).getAxis();
                    if(!vertical) return base.get(axis);
                    return (state.getValue(UP) ? up : down).get(axis);
                })
                .build();
    }

    @Override
    protected BlockStateContainer createBlockState() {
        // `vertical` is not set yet while the super constructor runs: both commutators carry UP (the horizontal one keeps it true)
        return new BlockStateContainer(this, HORIZONTAL_FACING, UP);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(HORIZONTAL_FACING).getHorizontalIndex() | (state.getValue(UP) ? 4 : 0);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(HORIZONTAL_FACING, EnumFacing.byHorizontalIndex(meta & 3)).withProperty(UP, !vertical || (meta & 4) != 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing clicked, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        EnumFacing.Axis preferredAxis = null;
        for(EnumFacing.Axis axis : new EnumFacing.Axis[]{EnumFacing.Axis.X, EnumFacing.Axis.Z}) {
            if(hasPositive(world, pos, axis) || hasNegative(world, pos, axis)) {
                if(preferredAxis != null) { preferredAxis = null; break; }
                preferredAxis = axis;
            }
        }
        EnumFacing facing = placer.getHorizontalFacing();
        if(preferredAxis != null && facing.getAxis() != preferredAxis)
            facing = facing.rotateY();
        boolean up = !vertical || hitY > 0.5f || clicked == EnumFacing.UP;
        return getDefaultState().withProperty(HORIZONTAL_FACING, facing).withProperty(UP, up);
    }

    @Override
    public float getInertia() {
        return ModdedConfigs.server().kinetics.generatorControls.generatorCommutatorInertia.getF();
    }

    @Override
    public boolean canConnect(IBlockState state, EnumFacing dir) {
        return state.getValue(HORIZONTAL_FACING).getAxis() == dir.getAxis();
    }

    @Override
    public EnumFacing.Axis getAssemblyRotationAxis(IBlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Nullable
    @Override
    protected IBlockState rotatedForWrench(IBlockState state, EnumFacing side) {
        if(side.getAxis() == EnumFacing.Axis.Y)
            return state.withProperty(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING).rotateY());
        return vertical ? state.cycleProperty(UP) : null;
    }

    public Vec3d brushOffset(IBlockState state) {
        switch(state.getValue(HORIZONTAL_FACING).getAxis()) {
            case Z: return new Vec3d(3.5 / 16f, 0, 1 / 16f);
            default: return new Vec3d(-1 / 16f, 0, 3.5 / 16);
        }
    }

    public Vec3d sparkVelocity(IBlockState state, float angularVelocity) {
        switch(state.getValue(HORIZONTAL_FACING).getAxis()) {
            case Z: return new Vec3d(0, 1 / 4f + Math.abs(angularVelocity) / 100f, 0);
            default: return new Vec3d(0, -1 / 4f - Math.abs(angularVelocity) / 100f, 0);
        }
    }

    // ---- terminals / shape
    @Override
    public int terminalCount() { return 2; }

    @Override
    public ITerminalPlacement terminal(IBlockState state, int index) { return terminals.get(state, index); }

    private VoxelShape shape(IBlockState state) { return terminals.shapeMapper().apply(state); }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) { return shape(state).bounds(); }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox, List<AxisAlignedBB> out, @Nullable Entity entity, boolean actual) {
        for(AxisAlignedBB b : shape(state).boxes) addCollisionBoxToList(pos, entityBox, out, b);
    }

    @Nullable
    @Override
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        RayTraceResult best = null;
        double bestD = Double.MAX_VALUE;
        for(AxisAlignedBB b : shape(state).boxes) {
            RayTraceResult r = rayTrace(pos, start, end, b);
            if(r != null && r.hitVec.squareDistanceTo(start) < bestD) { bestD = r.hitVec.squareDistanceTo(start); best = r; }
        }
        return best;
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
