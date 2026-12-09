/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import java.util.List;

public abstract class HorizontalAxisElectricBlock extends ElectricBlock {
    public static final PropertyEnum<EnumFacing.Axis> HORIZONTAL_AXIS = CustomProperties.HORIZONTAL_AXIS;

    public HorizontalAxisElectricBlock(Material material) {
        super(material);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_AXIS);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var facing = ctx.getHorizontalDirection();
        if(ctx.isSneaking())
            facing = facing.rotateY();
        return getDefaultState().withProperty(HORIZONTAL_AXIS, facing.getAxis());
    }

    public static BlockStateTerminalCollection horizontalZTerminals(Block block, TerminalBoundingBox[] terminals, VoxelShape northShape) {
        var shaper = VoxelShaper.forHorizontalAxis(northShape, EnumFacing.Axis.Z);
        return BlockStateTerminalCollection.builder(block)
                .forAllStates(state -> BlockStateTerminalCollection.each(terminals, terminal -> switch(state.getValue(HORIZONTAL_AXIS)) {
                    case Z -> terminal;
                    case X -> terminal.rotateAroundY(90);
                    default -> throw new IllegalStateException();
                }))
                .withShapeMapper(state -> shaper.get(state.getValue(HORIZONTAL_AXIS)))
                .build();
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        return state.withProperty(HORIZONTAL_AXIS, state.getValue(HORIZONTAL_AXIS) == EnumFacing.Axis.X ? EnumFacing.Axis.Z : EnumFacing.Axis.X);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        EnumFacing.Axis axis = state.getValue(HORIZONTAL_AXIS);
        return state.withProperty(HORIZONTAL_AXIS,
                rot.rotate(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis)).getAxis());
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state;
    }
}
