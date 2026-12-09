/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.general.ceilingtile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;

import javax.annotation.Nullable;

/** Shared ceiling tile helpers (upstream CeilingBlock + the ceiling tile placement helper). */
public final class CeilingBlock {
    private CeilingBlock() {}

    /** wrench: take the attachment off, leaving a plain ceiling tile */
    public static boolean removeCeilingAttachment(World world, BlockPos pos, @Nullable EntityPlayer player, String attachmentId) {
        if(!world.isRemote) {
            Item attachment = PGRegistry.item(attachmentId);
            if(attachment != null && (player == null || !player.isCreative())) {
                ItemStack s = new ItemStack(attachment);
                if(player == null || !player.inventory.addItemStackToInventory(s))
                    net.minecraft.block.Block.spawnAsEntity(world, pos, s);
            }
            world.setBlockState(pos, PGRegistry.block("ceiling_tile").getDefaultState(), 3);
            world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, .2f, 1.5f);
        }
        return true;
    }

    /** holding a ceiling tile: extend the ceiling sideways from the clicked tile (upstream placement helper) */
    public static boolean placementHelper(World world, BlockPos pos, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hz) {
        if(hand != EnumHand.MAIN_HAND || player.isSneaking() || !player.capabilities.allowEdit)
            return false;
        ItemStack stack = player.getHeldItemMainhand();
        if(!(stack.getItem() instanceof ItemBlock ib) || ib.getBlock() != PGRegistry.block("ceiling_tile"))
            return false;
        EnumFacing best = null;
        double bestD = Double.MAX_VALUE;
        for(EnumFacing f : EnumFacing.HORIZONTALS) {
            if(f.getAxis() == side.getAxis() && side.getAxis() != EnumFacing.Axis.Y && f != side) continue;
            BlockPos n = pos.offset(f);
            if(!world.getBlockState(n).getBlock().isReplaceable(world, n)) continue;
            double d = Math.pow(hx - .5 - f.getXOffset() * .5, 2) + Math.pow(hz - .5 - f.getZOffset() * .5, 2);
            if(d < bestD) { bestD = d; best = f; }
        }
        if(best == null)
            return false;
        if(!world.isRemote) {
            BlockPos n = pos.offset(best);
            world.setBlockState(n, ib.getBlock().getDefaultState(), 3);
            world.playSound(null, n, SoundEvents.BLOCK_STONE_PLACE, SoundCategory.BLOCKS, 1, 1);
            if(!player.isCreative()) stack.shrink(1);
        }
        return true;
    }

    public static boolean isCeiling(IBlockState s) {
        return s.getBlock() instanceof CeilingTileBlock || s.getBlock() instanceof ICeiling;
    }

    /** marker for the ceiling tile variants */
    public interface ICeiling {}
}
