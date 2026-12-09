/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.deviceconnector;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.energy.CapabilityEnergy;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import java.util.List;

/**
 * Device connector: put it on a device that accepts connectors (contactor coil, battery, heater, ...) to reach its
 * terminals, or on any Forge Energy receiver to charge it from the grid (FE bridge).
 */
public class DeviceConnectorBlock extends Rotation4ElectricBlock {
    public static final PropertyBool POLARIZED = PropertyBool.create("polarized");

    private final TerminalBoundingBox[] TERMINALS_DOWN = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 5.5, 1, 1.5, 10.5, 4, 4.5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 5.5, 1, 11.5, 10.5, 4, 14.5)
    };

    // This assumes that terminal 0 is positive and terminal 1 is negative which holds true for all blocks of this mod.
    private final TerminalBoundingBox[] POLARIZED_TERMINALS_DOWN = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 5.5, 1, 1.5, 10.5, 4, 4.5).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 5.5, 1, 11.5, 10.5, 4, 14.5).withColor(IDecoratedTerminal.BLUE)
    };

    private static final VoxelShape SHAPE_DOWN = VoxelShape.box(4.5, 0, 3.5, 11.5, 4, 12.5);
    private static final VoxelShape SHAPE_DOWN_2 = VoxelShape.box(3.5, 0, 4.5, 12.5, 4, 11.5);

    public DeviceConnectorBlock() {
        super(Material.CIRCUITS);
        setHardness(0.5f);
        setDefaultState(getDefaultState().withProperty(POLARIZED, false));
        var shaper = VoxelShaper.forDirectional(SHAPE_DOWN, EnumFacing.DOWN);
        var shaper2 = VoxelShaper.forDirectional(SHAPE_DOWN_2, EnumFacing.DOWN);
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(
                        state.getValue(POLARIZED) ? POLARIZED_TERMINALS_DOWN : TERMINALS_DOWN,
                        terminal -> {
                            var facing = state.getValue(FACING);
                            terminal = switch(facing) {
                                case DOWN -> terminal;
                                case UP -> terminal.rotateAroundX(180);
                                case EAST -> terminal.rotateAroundZ(90).rotateAroundY(180);
                                case WEST -> terminal.rotateAroundZ(90);
                                case NORTH -> terminal.rotateAroundZ(90).rotateAroundY(90);
                                case SOUTH -> terminal.rotateAroundZ(90).rotateAroundY(-90);
                            };
                            var rotation = state.getValue(ROTATION);
                            return terminal.rotate(facing.getAxis(), 90 * rotation - 90);
                        }))
                .withShapeMapper(state -> {
                    var facing = state.getValue(FACING);
                    var rotation = state.getValue(ROTATION);
                    boolean axisAlong = rotation % 2 == 1;
                    var prov = (axisAlong ^ facing.getAxis() == EnumFacing.Axis.Y) ? shaper2 : shaper;
                    return prov.get(facing);
                })
                .build());
        tile(DeviceConnectorBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POLARIZED);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var facing = ctx.getClickedFace().getOpposite();
        var neighbor = ctx.world.getBlockState(ctx.pos.offset(facing));
        var polarized = neighbor.getBlock() instanceof IAcceptConnector acceptor && acceptor.isPolarized();
        return super.getStateForPlacement(ctx).withProperty(POLARIZED, polarized);
    }

    public static boolean hasEnergyStorage(IBlockAccess world, BlockPos pos, EnumFacing side) {
        TileEntity te = world.getTileEntity(pos);
        if(te == null || !te.hasCapability(CapabilityEnergy.ENERGY, side))
            return false;
        var cap = te.getCapability(CapabilityEnergy.ENERGY, side);
        return cap != null && cap.canReceive();
    }

    /** the supporting block's shape covers the middle of the face the connector sits on */
    public static boolean canSupport(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side) {
        AxisAlignedBB bb = state.getBoundingBox(world, pos);
        double lo = 6 / 16.0, hi = 10 / 16.0, eps = 1e-3;
        return switch(side) {
            case UP -> bb.maxY >= 1 - eps && bb.minX <= lo && bb.maxX >= hi && bb.minZ <= lo && bb.maxZ >= hi;
            case DOWN -> bb.minY <= eps && bb.minX <= lo && bb.maxX >= hi && bb.minZ <= lo && bb.maxZ >= hi;
            case NORTH -> bb.minZ <= eps && bb.minX <= lo && bb.maxX >= hi && bb.minY <= lo && bb.maxY >= hi;
            case SOUTH -> bb.maxZ >= 1 - eps && bb.minX <= lo && bb.maxX >= hi && bb.minY <= lo && bb.maxY >= hi;
            case WEST -> bb.minX <= eps && bb.minZ <= lo && bb.maxZ >= hi && bb.minY <= lo && bb.maxY >= hi;
            case EAST -> bb.maxX >= 1 - eps && bb.minZ <= lo && bb.maxZ >= hi && bb.minY <= lo && bb.maxY >= hi;
        };
    }

    public boolean canSurvive(IBlockState state, World world, BlockPos pos) {
        var facing = state.getValue(FACING);
        var neighborPos = pos.offset(facing);
        var neighbor = world.getBlockState(neighborPos);
        if(neighbor.getBlock() == this)
            return false;
        if(hasEnergyStorage(world, neighborPos, facing.getOpposite()))
            return canSupport(world, neighborPos, neighbor, facing.getOpposite());
        if(!(neighbor.getBlock() instanceof IAcceptConnector acceptor))
            return false;
        return acceptor.canConnect(world, neighborPos, neighbor, facing.getOpposite());
    }

    @Override
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side) {
        var state = getDefaultState().withProperty(FACING, side.getOpposite());
        return super.canPlaceBlockOnSide(world, pos, side) && canSurvive(state, world, pos);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        if(!world.isRemote && !canSurvive(state, world, pos))
            world.destroyBlock(pos, true);
    }
}
