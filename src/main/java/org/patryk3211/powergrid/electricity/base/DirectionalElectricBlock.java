/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import javax.annotation.Nullable;
import java.util.List;

public abstract class DirectionalElectricBlock extends ElectricBlock {
    public static final PropertyDirection FACING = CustomProperties.FACING;

    public DirectionalElectricBlock(Material material) {
        super(material);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var player = !ctx.isSneaking() ? ctx.getNearestLookingDirection() : ctx.getNearestLookingDirection().getOpposite();
        return getDefaultState().withProperty(FACING, player);
    }

    public static BlockStateTerminalCollection directionalNorthTerminals(Block block, TerminalBoundingBox[] terminals, VoxelShape northShape) {
        return directionalNorthTerminals(block, terminals, northShape, null);
    }

    public static BlockStateTerminalCollection directionalNorthTerminals(Block block, TerminalBoundingBox[] terminals, VoxelShape northShape, @Nullable VoxelShape upShape) {
        var shaper = VoxelShaper.forDirectional(northShape, EnumFacing.NORTH);
        if(upShape != null) shaper.withVerticalShapes(upShape);
        return BlockStateTerminalCollection.builder(block)
                .forAllStates(state -> BlockStateTerminalCollection.each(terminals, terminal -> switch(state.getValue(FACING)) {
                    case NORTH -> terminal;
                    case SOUTH -> terminal.rotateAroundY(180);
                    case EAST -> terminal.rotateAroundY(90);
                    case WEST -> terminal.rotateAroundY(-90);
                    case UP -> terminal.rotateAroundX(-90);
                    case DOWN -> terminal.rotateAroundX(90);
                }))
                .withShapeMapper(state -> shaper.get(state.getValue(FACING)))
                .build();
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        EnumFacing f = state.getValue(FACING);
        return state.withProperty(FACING, f.getAxis() == face.getAxis() ? f : f.rotateAround(face.getAxis()));
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
    }
}
