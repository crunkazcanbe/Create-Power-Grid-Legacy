/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.general.ceilingtile.solar;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.solarpanel.SolarPanelBlockEntity;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

/**
 * Ceiling tile with a solar panel built in, facing the sky (upstream CeilingTileSolarBlock). Right-click a ceiling tile with
 * a solar panel to make it; the wrench takes the panel back off. No wire terminals: connect it with a device connector or
 * a power cord. 1.12 port: each tile is its own panel (upstream can wrench-merge tiles into a series string).
 */
public class CeilingTileSolarBlock extends ElectricBlock implements CeilingBlock.ICeiling,
        org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord, org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    private static final VoxelShape SHAPE = VoxelShape.box(0, 0, 0, 16, 4, 16);

    public CeilingTileSolarBlock() {
        super(Material.ROCK);
        setSoundType(SoundType.STONE);
        setHardness(1.5f);
        setShape(state -> SHAPE);
        tile(SolarPanelBlockEntity::new);
    }

    @Override
    public boolean isPolarized() {
        return true;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        return CeilingBlock.placementHelper(world, pos, player, hand, side, hx, hz);
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        return CeilingBlock.removeCeilingAttachment(world, pos, null, "solar_panel");
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        Item tile = PGRegistry.item("ceiling_tile"), panel = PGRegistry.item("solar_panel");
        if(tile != null) drops.add(new ItemStack(tile));
        if(panel != null) drops.add(new ItemStack(panel));
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        Item panel = PGRegistry.item("solar_panel");
        return panel == null ? ItemStack.EMPTY : new ItemStack(panel);
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
}
