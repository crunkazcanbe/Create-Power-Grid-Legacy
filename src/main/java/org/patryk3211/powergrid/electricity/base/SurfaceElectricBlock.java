/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import java.util.List;

/** A device mounted flat on a face (FACING = the face it sits on), lying along one of the two axes of that face. */
public abstract class SurfaceElectricBlock extends DirectionalElectricBlock {
    public static final PropertyBool ALONG_FIRST_AXIS = CustomProperties.ALONG_FIRST_AXIS;

    public SurfaceElectricBlock(Material material) {
        super(material);
    }

    public static BlockStateTerminalCollection surfaceTerminals(Block block, TerminalBoundingBox[] terminalsDown, VoxelShape shapeDown1, VoxelShape shapeDown2, IProperty<?>... ignored) {
        var shaper = VoxelShaper.forDirectional(shapeDown1, EnumFacing.DOWN);
        var shaper2 = VoxelShaper.forDirectional(shapeDown2, EnumFacing.DOWN);
        return BlockStateTerminalCollection.builder(block)
                .forAllStatesExcept(state -> BlockStateTerminalCollection.each(terminalsDown, terminal -> {
                    var facing = state.getValue(FACING);
                    terminal = switch(facing) {
                        case DOWN -> terminal;
                        case UP -> terminal.rotateAroundX(180);
                        case EAST -> terminal.rotateAroundZ(90).rotateAroundY(180);
                        case WEST -> terminal.rotateAroundZ(90);
                        case NORTH -> terminal.rotateAroundZ(90).rotateAroundY(90);
                        case SOUTH -> terminal.rotateAroundZ(90).rotateAroundY(-90);
                    };
                    if(!state.getValue(ALONG_FIRST_AXIS)) {
                        terminal = terminal.rotate(facing.getAxis(), 90);
                    }
                    return terminal;
                }), ignored)
                .withShapeMapper(state -> {
                    var facing = state.getValue(FACING);
                    var axis_along = state.getValue(ALONG_FIRST_AXIS);
                    var prov = (axis_along ^ facing.getAxis() == EnumFacing.Axis.Y) ? shaper2 : shaper;
                    return prov.get(facing);
                })
                .build();
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ALONG_FIRST_AXIS);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var facing = ctx.getClickedFace().getOpposite();
        boolean along = true;
        if(facing.getAxis() == EnumFacing.Axis.Y) {
            var player = ctx.getHorizontalDirection();
            if(player.getAxis() == EnumFacing.Axis.X)
                along = false;
        } else {
            along = ctx.getNearestLookingDirection().getAxis() == facing.rotateY().getAxis();
        }

        return getDefaultState()
                .withProperty(FACING, facing)
                .withProperty(ALONG_FIRST_AXIS, along);
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        return state.cycleProperty(ALONG_FIRST_AXIS);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        if(state.getValue(FACING).getAxis() == EnumFacing.Axis.Y) {
            if(rot == Rotation.NONE || rot == Rotation.CLOCKWISE_180)
                return state;
            return state.withProperty(ALONG_FIRST_AXIS, !state.getValue(ALONG_FIRST_AXIS));
        }
        return super.withRotation(state, rot);
    }
}
