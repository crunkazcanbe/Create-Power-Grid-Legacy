/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;

/** HV breaker: a shaft winds its spring ("charge"); a redstone pulse closes / opens it; trips above the set current. */
public class HvBreakerBlock extends KineticElectricBlock {
    public static final PropertyDirection HORIZONTAL_FACING = CustomProperties.HORIZONTAL_FACING;

    private static final VoxelShape SHAPE = VoxelShape.box(0, 0, 0, 3, 16, 16)
            .or(VoxelShape.box(3, 0, 0, 13, 16, 10), VoxelShape.box(13, 0, 0, 16, 16, 16));

    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 1, 14, 10, 5, 16),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 11, 14, 10, 15, 16)
    };

    public HvBreakerBlock() {
        super(Material.IRON);
        setHardness(2.0f);
        setTerminalCollection(HorizontalElectricBlock.horizontalNorthTerminals(this, TERMINALS, SHAPE));
        tile(HvBreakerBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_FACING);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        // Create HorizontalKineticBlock: preferred side from a neighbouring shaft, else the player's facing
        var preferred = HvSwitchBlock.preferredHorizontalFacing(ctx);
        var facing = preferred != null && !ctx.isSneaking() ? preferred.rotateY() : ctx.getHorizontalDirection().getOpposite();
        return getDefaultState().withProperty(HORIZONTAL_FACING, facing);
    }

    @Override
    public EnumFacing.Axis getRotationAxis(IBlockState state) {
        return state.getValue(HORIZONTAL_FACING).rotateY().getAxis();
    }

    @Override
    public boolean hasShaftTowards(World world, BlockPos pos, IBlockState state, EnumFacing face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        if(world.getTileEntity(pos) instanceof HvBreakerBlockEntity be)
            be.trigger();
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return world.getTileEntity(pos) instanceof HvBreakerBlockEntity be ? be.getSignal() : 0;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        return state.withProperty(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING).rotateY());
    }
}
