/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.light.string;

import net.minecraft.block.Block;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Random;

/** Invisible light source placed along lit string lights (upstream StringLightBlock: air with light level 5). */
public class StringLightBlock extends Block {
    public StringLightBlock() {
        super(Material.AIR);
        setLightLevel(5 / 15f);
    }

    @Override public boolean isAir(IBlockState state, IBlockAccess world, BlockPos pos) { return true; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.INVISIBLE; }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }
    @Nullable @Override public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) { return null; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public boolean canCollideCheck(IBlockState state, boolean hitIfLiquid) { return false; }
    @Override public boolean isReplaceable(IBlockAccess world, BlockPos pos) { return true; }
    @Override public int quantityDropped(Random random) { return 0; }
    @Override public EnumPushReaction getPushReaction(IBlockState state) { return EnumPushReaction.DESTROY; }
}
