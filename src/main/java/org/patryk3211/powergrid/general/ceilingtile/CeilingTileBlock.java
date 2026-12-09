/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.general.ceilingtile;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;

/** A thin ceiling panel; right-click with a factory light / wire connector / cord junction to build it in. */
public class CeilingTileBlock extends Block {
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0, 0, 0, 1, 2 / 16.0, 1);

    public CeilingTileBlock() {
        super(Material.ROCK);
        setHardness(1.5f);
        setSoundType(SoundType.STONE);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        if(CeilingBlock.placementHelper(world, pos, player, hand, side, hx, hz))
            return true;
        if(hand != EnumHand.MAIN_HAND)
            return false;
        var stack = player.getHeldItemMainhand();
        if(!(stack.getItem() instanceof ItemBlock ib))
            return false;
        String into = null;
        Block held = ib.getBlock();
        if(held == PGRegistry.block("factory_light")) into = "ceiling_tile_lamp";
        else if(held == PGRegistry.block("wire_connector")) into = "ceiling_tile_connector";
        else if(held == PGRegistry.block("cord_junction")) into = "ceiling_tile_junction";
        else if(held == PGRegistry.block("solar_panel")) into = "ceiling_tile_solar";
        Block target = into == null ? null : PGRegistry.block(into);
        if(target == null)
            return false;
        if(!player.isCreative())
            stack.shrink(1);
        if(!world.isRemote) {
            world.setBlockState(pos, target.getDefaultState(), 3);
            var sound = held.getSoundType();
            world.playSound(null, pos, sound.getPlaceSound(), SoundCategory.BLOCKS, 1.0f, world.rand.nextFloat() * 0.25f + 1.0f);
        }
        return true;
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) { return SHAPE; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return f == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED; }
}
