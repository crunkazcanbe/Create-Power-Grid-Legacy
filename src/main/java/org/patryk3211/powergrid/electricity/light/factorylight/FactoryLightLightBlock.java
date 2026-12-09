/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.light.factorylight;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;

import javax.annotation.Nullable;

/** The invisible light the factory light projects onto the floor (air-like, replaceable). */
public class FactoryLightLightBlock extends Block {
    public static final PropertyInteger POWER = PropertyInteger.create("power", 0, 1);

    public FactoryLightLightBlock() {
        super(Material.AIR);
        setDefaultState(blockState.getBaseState().withProperty(POWER, 0));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, POWER); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(POWER); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(POWER, meta & 1); }
    @Override public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(POWER) == 1 ? LightBulb.LIGHT_LEVEL_FULL_POWER : LightBulb.LIGHT_LEVEL_LOW_POWER;
    }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.INVISIBLE; }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public boolean canCollideCheck(IBlockState state, boolean hitIfLiquid) { return false; }
    @Override public boolean isReplaceable(IBlockAccess world, BlockPos pos) { return true; }
    @Override public boolean isAir(IBlockState state, IBlockAccess world, BlockPos pos) { return true; }
    @Override public void dropBlockAsItemWithChance(World w, BlockPos p, IBlockState s, float c, int f) { }
}
