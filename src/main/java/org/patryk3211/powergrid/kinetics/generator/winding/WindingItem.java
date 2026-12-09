/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.winding;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.block.BlockKineticRotatedPillarBase;
import nl.melonstudios.create.init.BlockInit;
import org.patryk3211.powergrid.collections.PGRegistry;

/**
 * Copper coil: click a Create shaft, then another shaft in line with it (same shaft axis, the line across the shafts)
 * to wind a coil between them (one copper coil per block); click the end face of a winding to make it one longer.
 * Sneak = forget the first shaft.
 */
public class WindingItem extends Item {
    @Override
    public boolean hasEffect(ItemStack stack) {
        return super.hasEffect(stack) || (stack.hasTagCompound() && stack.getTagCompound().hasKey("Connection"));
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer user, EnumHand hand) {
        var stack = user.getHeldItem(hand);
        if(user.isSneaking() && stack.hasTagCompound()) {
            stack.getTagCompound().removeTag("Connection");
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        return super.onItemRightClick(world, user, hand);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        var stack = player.getHeldItem(hand);
        if(player.isSneaking()) {
            if(stack.hasTagCompound()) stack.getTagCompound().removeTag("Connection");
            return EnumActionResult.SUCCESS;
        }
        var hitState = world.getBlockState(pos);
        var winding = (WindingBlock) PGRegistry.block("winding");
        if(hitState.getBlock() == winding) {
            if(hitState.getValue(WindingBlock.AXIS) != side.getAxis())
                return EnumActionResult.FAIL;
            var newPos = pos.offset(side);
            if(!world.getBlockState(newPos).getBlock().isReplaceable(world, newPos))
                return EnumActionResult.FAIL;
            if(!world.isRemote) {
                if(!player.isCreative()) stack.shrink(1);
                world.setBlockState(newPos, hitState.getBlock().getDefaultState()
                        .withProperty(WindingBlock.AXIS, hitState.getValue(WindingBlock.AXIS))
                        .withProperty(WindingBlock.ALONG_FIRST_AXIS, hitState.getValue(WindingBlock.ALONG_FIRST_AXIS)), 3);
                world.playSound(null, pos, SoundEvents.BLOCK_METAL_PLACE, SoundCategory.BLOCKS, 1, 1);
            }
            return EnumActionResult.SUCCESS;
        }
        if(hitState.getBlock() != BlockInit.SHAFT)
            return EnumActionResult.FAIL;
        NBTTagCompound tag = stack.hasTagCompound() && stack.getTagCompound().hasKey("Connection") ? stack.getTagCompound().getCompoundTag("Connection") : null;
        if(tag != null) {
            var posArray = tag.getIntArray("Position");
            var firstPos = new BlockPos(posArray[0], posArray[1], posArray[2]);
            if(firstPos.equals(pos))
                return EnumActionResult.FAIL;
            var firstState = world.getBlockState(firstPos);
            if(firstState.getBlock() != BlockInit.SHAFT) {
                stack.getTagCompound().removeTag("Connection");
                return EnumActionResult.FAIL;
            }
            var axis = hitState.getValue(BlockKineticRotatedPillarBase.AXIS);
            if(axis != firstState.getValue(BlockKineticRotatedPillarBase.AXIS))
                return EnumActionResult.FAIL;
            var placementAxis = getPlacementAxis(pos, firstPos);
            if(placementAxis == axis || !isPlacementAxisAligned(pos, firstPos))
                return EnumActionResult.FAIL;
            var baseState = winding.getDefaultState()
                    .withProperty(WindingBlock.AXIS, placementAxis)
                    .withProperty(WindingBlock.ALONG_FIRST_AXIS, isAlongFirst(placementAxis, axis));
            var length = getPlacementDelta(pos, firstPos);
            int needed = Math.abs(length) + 1;
            if(!player.isCreative() && count(player, this) < needed)
                return EnumActionResult.FAIL;
            var dir = EnumFacing.getFacingFromAxis(length > 0 ? EnumFacing.AxisDirection.POSITIVE : EnumFacing.AxisDirection.NEGATIVE, placementAxis);
            for(int i = 1; i < Math.abs(length); ++i) {
                var p = firstPos.offset(dir, i);
                if(!world.getBlockState(p).getBlock().isReplaceable(world, p))
                    return EnumActionResult.FAIL;
            }
            if(world.isRemote)
                return EnumActionResult.SUCCESS;
            for(int i = 0; i <= Math.abs(length); ++i)
                world.setBlockState(firstPos.offset(dir, i), baseState, 3);
            stack.getTagCompound().removeTag("Connection");
            if(!player.isCreative()) remove(player, this, needed);
            world.playSound(null, pos, SoundEvents.BLOCK_METAL_PLACE, SoundCategory.BLOCKS, 1, 1);
        } else {
            if(world.isRemote)
                return EnumActionResult.SUCCESS;
            if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
            var t = new NBTTagCompound();
            t.setIntArray("Position", new int[]{pos.getX(), pos.getY(), pos.getZ()});
            stack.getTagCompound().setTag("Connection", t);
        }
        return EnumActionResult.SUCCESS;
    }

    private static int count(EntityPlayer p, Item item) {
        int n = 0;
        for(ItemStack s : p.inventory.mainInventory) if(s.getItem() == item) n += s.getCount();
        return n;
    }

    private static void remove(EntityPlayer p, Item item, int n) {
        for(ItemStack s : p.inventory.mainInventory) {
            if(n <= 0) return;
            if(s.getItem() != item) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }

    private static boolean isAlongFirst(EnumFacing.Axis placementAxis, EnumFacing.Axis shaftAxis) {
        if(placementAxis.isHorizontal() && shaftAxis.isHorizontal())
            return false;
        if(placementAxis.isHorizontal() && shaftAxis.isVertical())
            return true;
        return shaftAxis == EnumFacing.Axis.Z;
    }

    public static EnumFacing.Axis getPlacementAxis(BlockPos pos, BlockPos firstPos) {
        var lenX = Math.abs(pos.getX() - firstPos.getX());
        var lenY = Math.abs(pos.getY() - firstPos.getY());
        var lenZ = Math.abs(pos.getZ() - firstPos.getZ());
        if(lenX > lenY && lenX > lenZ) return EnumFacing.Axis.X;
        else if(lenY > lenZ) return EnumFacing.Axis.Y;
        return EnumFacing.Axis.Z;
    }

    public static int getPlacementDelta(BlockPos pos, BlockPos firstPos) {
        var dX = pos.getX() - firstPos.getX();
        var dY = pos.getY() - firstPos.getY();
        var dZ = pos.getZ() - firstPos.getZ();
        var lenX = Math.abs(dX);
        var lenY = Math.abs(dY);
        var lenZ = Math.abs(dZ);
        if(lenX > lenY && lenX > lenZ) return dX;
        else if(lenY > lenZ) return dY;
        return dZ;
    }

    public static boolean isPlacementAxisAligned(BlockPos pos, BlockPos firstPos) {
        var hasX = pos.getX() != firstPos.getX() ? 1 : 0;
        var hasY = pos.getY() != firstPos.getY() ? 1 : 0;
        var hasZ = pos.getZ() != firstPos.getZ() ? 1 : 0;
        return hasX + hasY + hasZ < 2;
    }
}
