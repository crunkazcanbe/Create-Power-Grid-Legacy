/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.battery;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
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

/** A potato with a copper and a zinc nail: ~0.9 V, very weak, cannot be recharged; overheating bakes it (dead). */
public class PotatoBatteryBlock extends AbstractBatteryBlock {
    public static final BatterySpec BATTERY_SPEC = new SimpleBatterySpec(
            0.216f,
            0.216f,
            e -> 0.4f * e + 0.5f,
            e -> (float) Math.exp(-6.15619f * e + 9.28731f) + 430
    );

    public static final PropertyBool BAKED = PropertyBool.create("baked");

    private static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 7, 3, 4.5, 9, 5.5, 6)
                    .withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 7, 3, 10, 9, 5.5, 11.5)
                    .withColor(IDecoratedTerminal.BLUE)
    };

    private static final VoxelShape SHAPE_NORTH = VoxelShape.box(6, 0, 5, 10, 3, 11);

    public PotatoBatteryBlock() {
        super(Material.PLANTS);
        setSoundType(SoundType.PLANT);
        setHardness(0.5f);
        setDefaultState(getDefaultState().withProperty(BAKED, false));
        setTerminalCollection(HorizontalElectricBlock.horizontalNorthTerminals(this, TERMINALS_NORTH, SHAPE_NORTH));
        tile(PotatoBatteryBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CustomProperties.HORIZONTAL_FACING);
        builder.add(BAKED);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var player = !ctx.isSneaking() ? ctx.getHorizontalDirection() : ctx.getHorizontalDirection().getOpposite();
        return getDefaultState().withProperty(CustomProperties.HORIZONTAL_FACING, player.rotateY());
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && world.isSideSolid(pos.down(), EnumFacing.UP);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        if(!world.isRemote && !world.isSideSolid(pos.down(), EnumFacing.UP)) {
            dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        }
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    public void getDrops(net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> drops, net.minecraft.world.IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        // upstream loot: a baked one drops a baked potato, a fresh one drops itself
        if(state.getValue(BAKED)) {
            drops.add(new net.minecraft.item.ItemStack(net.minecraft.init.Items.BAKED_POTATO));
            return;
        }
        super.getDrops(drops, world, pos, state, fortune);
    }

    @Override
    public BatterySpec getSpec() {
        return BATTERY_SPEC;
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        return state.withProperty(CustomProperties.HORIZONTAL_FACING, state.getValue(CustomProperties.HORIZONTAL_FACING).rotateY());
    }
}
