/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * PART (strip piece) is worked out from the neighbours and POWER comes from the tile (getActualState); only the axis is
 * stored. Upstream it has no wire terminals: power comes through a cord plug or a device connector.
 * TODO(merge): implement IAcceptCord + IAcceptConnector once the cord / device connector packages are merged.
 */
package org.patryk3211.powergrid.electricity.light.factorylight;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;
import java.util.List;

public class FactoryLightBlock extends HorizontalAxisElectricBlock implements org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord, org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    public static final PropertyInteger PART = PropertyInteger.create("part", 0, 6);
    public static final PropertyInteger POWER = PropertyInteger.create("power", 0, 3);

    public static final VoxelShape SHAPE_SINGLE = VoxelShape.box(2, 8, 2, 14, 16, 14);
    public static final VoxelShaper SHAPER_ENDS = VoxelShaper.forHorizontal(VoxelShape.box(2, 8, 2, 14, 16, 16), EnumFacing.NORTH);
    public static final VoxelShaper SHAPER_MIDDLE = VoxelShaper.forHorizontalAxis(VoxelShape.box(2, 8, 0, 14, 16, 16), EnumFacing.Axis.Z);

    public FactoryLightBlock() {
        super(Material.IRON);
        setDefaultState(getDefaultState().withProperty(PART, 0).withProperty(POWER, 0));
        setShape(state -> switch(state.getValue(PART)) {
            case 1 -> SHAPER_ENDS.get(EnumFacing.NORTH);
            case 2 -> SHAPER_MIDDLE.get(EnumFacing.Axis.Z);
            case 3 -> SHAPER_ENDS.get(EnumFacing.SOUTH);
            case 4 -> SHAPER_ENDS.get(EnumFacing.WEST);
            case 5 -> SHAPER_MIDDLE.get(EnumFacing.Axis.X);
            case 6 -> SHAPER_ENDS.get(EnumFacing.EAST);
            default -> SHAPE_SINGLE;
        });
        tile(FactoryLightBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
        builder.add(POWER);
    }

    @Override
    protected boolean isMetaProperty(IProperty<?> p) {
        return p != PART && p != POWER;
    }

    static BlockPos step(BlockPos p, EnumFacing.Axis axis, int d) {
        return axis == EnumFacing.Axis.X ? p.add(d, 0, 0) : p.add(0, 0, d);
    }

    boolean joins(IBlockState neighbour, EnumFacing.Axis axis) {
        return neighbour.getBlock() == this && neighbour.getValue(HORIZONTAL_AXIS) == axis;
    }

    public int partAt(IBlockAccess world, BlockPos pos, IBlockState state) {
        var axis = state.getValue(HORIZONTAL_AXIS);
        boolean neg = joins(world.getBlockState(step(pos, axis, -1)), axis);
        boolean posi = joins(world.getBlockState(step(pos, axis, 1)), axis);
        int base = axis == EnumFacing.Axis.Z ? 1 : 4;
        if(neg && posi) return base + 1;
        if(posi) return base;
        if(neg) return base + 2;
        return 0;
    }

    public static boolean isCenter(int part) { return part == 2 || part == 5; }
    public static boolean isNegativeEdge(int part) { return part == 1 || part == 4; }
    public static boolean isPositiveEdge(int part) { return part == 3 || part == 6; }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        state = state.withProperty(PART, partAt(world, pos, state));
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof FactoryLightBlockEntity f)
            state = state.withProperty(POWER, Math.max(0, Math.min(3, f.getPowerState())));
        return state;
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof FactoryLightBlockEntity f) {
            return switch(f.getPowerState()) {
                case 2 -> LightBulb.LIGHT_LEVEL_LOW_POWER;
                case 3 -> LightBulb.LIGHT_LEVEL_FULL_POWER;
                default -> 0;
            };
        }
        return 0;
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var dir = ctx.getClickedFace();
        var clicked = ctx.getLevel().getBlockState(ctx.getClickedPos().offset(dir.getOpposite()));
        if(clicked.getBlock() == this && dir.getAxis() != EnumFacing.Axis.Y)
            return getDefaultState().withProperty(HORIZONTAL_AXIS, dir.getAxis());
        return super.getStateForPlacement(ctx);
    }

    /** a single light takes the axis of a strip it is placed against (upstream updateShape) */
    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        if(world.isRemote)
            return;
        if(partAt(world, pos, state) == 0) {
            for(EnumFacing f : EnumFacing.HORIZONTALS) {
                var n = world.getBlockState(pos.offset(f));
                if(n.getBlock() == this && n.getValue(HORIZONTAL_AXIS) == f.getAxis() && n.getValue(HORIZONTAL_AXIS) != state.getValue(HORIZONTAL_AXIS)) {
                    world.setBlockState(pos, state.withProperty(HORIZONTAL_AXIS, f.getAxis()), 3);
                    break;
                }
            }
        }
        if(world.getTileEntity(pos) instanceof FactoryLightBlockEntity f)
            f.relink();
    }

    @Nullable
    @Override
    public ElectricBehaviour getBehaviour(World world, BlockPos pos, IBlockState state) {
        if(world.getTileEntity(pos) instanceof FactoryLightBlockEntity f)
            return f.getController().getElectricBehaviour();
        return super.getBehaviour(world, pos, state);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        if(hand != EnumHand.MAIN_HAND)
            return false;
        var stack = player.getHeldItem(hand);
        if(!(world.getTileEntity(pos) instanceof FactoryLightBlockEntity be))
            return false;
        if(stack.isEmpty() || stack.getItem() instanceof LightBulb) {
            if(stack.isEmpty() && be.getBulbState() == null)
                return false;
            be.replaceBulb(player, hand, stack);
            return true;
        }
        return false;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if(world.getTileEntity(pos) instanceof FactoryLightBlockEntity f && !world.isRemote) {
            f.removeLights();
            var bulb = f.getBulbState();
            if(bulb != null && !bulb.isBurned())
                spawnAsEntity(world, pos, bulb.toStack());
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean isPolarized() {
        return org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord.super.isPolarized();
    }
}
