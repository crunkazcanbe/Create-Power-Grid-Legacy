/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.base;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.util.interfaces.IRotate;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.electricswitch.KineticElectricBlock;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

import java.util.List;

/** A device whose knob is turned by a shaft from above (or below when it has no base): rheostat, variac. */
public class TunedBlock extends KineticElectricBlock {
    public static final PropertyDirection HORIZONTAL_FACING = CustomProperties.HORIZONTAL_FACING;
    public static final PropertyBool BASE = PropertyBool.create("base");

    public TunedBlock(Material material) {
        super(material);
        setHardness(1.5f);
        setDefaultState(getDefaultState().withProperty(BASE, true));
    }

    public static BlockStateTerminalCollection tunedNorthTerminals(Block block, TerminalBoundingBox[] terminals, VoxelShape northShapeBased, VoxelShape northShapeBaseless) {
        var shaperBased = VoxelShaper.forHorizontal(northShapeBased, EnumFacing.NORTH);
        var shaperBaseless = VoxelShaper.forHorizontal(northShapeBaseless, EnumFacing.NORTH);
        return BlockStateTerminalCollection.builder(block)
                .forAllStates(state -> BlockStateTerminalCollection.each(terminals, terminal -> switch(state.getValue(HORIZONTAL_FACING)) {
                    case NORTH -> terminal;
                    case SOUTH -> terminal.rotateAroundY(180);
                    case EAST -> terminal.rotateAroundY(90);
                    case WEST -> terminal.rotateAroundY(-90);
                    default -> throw new IllegalStateException();
                }))
                .withShapeMapper(state -> state.getValue(BASE)
                        ? shaperBased.get(state.getValue(HORIZONTAL_FACING))
                        : shaperBaseless.get(state.getValue(HORIZONTAL_FACING)))
                .build();
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_FACING);
        builder.add(BASE);
    }

    @Override
    public EnumFacing.Axis getRotationAxis(IBlockState state) {
        return EnumFacing.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(World world, BlockPos pos, IBlockState state, EnumFacing face) {
        if(!state.getValue(BASE) && face == EnumFacing.DOWN)
            return true;
        return face == EnumFacing.UP;
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var state = getDefaultState().withProperty(HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
        var belowPos = ctx.pos.down();
        var below = ctx.world.getBlockState(belowPos);
        if(below.getBlock() instanceof IRotate kinetic && kinetic.hasShaftTowards(ctx.world, belowPos, below, EnumFacing.UP))
            state = state.withProperty(BASE, false);
        return state;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(HORIZONTAL_FACING, rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState originalState, EnumFacing targetedFace) {
        if(targetedFace == EnumFacing.DOWN)
            return originalState.cycleProperty(BASE);
        return originalState.withProperty(HORIZONTAL_FACING, originalState.getValue(HORIZONTAL_FACING).rotateY());
    }
}
