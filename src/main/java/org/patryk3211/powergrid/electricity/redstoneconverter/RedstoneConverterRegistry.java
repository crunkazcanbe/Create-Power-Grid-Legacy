/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * the behaviours (chest fill, Create gauge dial, daylight sensor, default redstone) in one class.
 */
package org.patryk3211.powergrid.electricity.redstoneconverter;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDaylightDetector;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import nl.melonstudios.create.tileentity.TileEntityGaugeBase;

import java.util.HashMap;
import java.util.Map;

/** What a redstone converter reads from the block it faces, 0..1. */
public final class RedstoneConverterRegistry {
    private RedstoneConverterRegistry() {}

    public interface IRedstoneConverterBehaviour {
        float getSignal(World level, IBlockState state, BlockPos pos, EnumFacing face);
    }

    public static final Map<Block, IRedstoneConverterBehaviour> REGISTRY = new HashMap<>();

    static {
        REGISTRY.put(Blocks.DAYLIGHT_DETECTOR, RedstoneConverterRegistry::daylight);
        REGISTRY.put(Blocks.DAYLIGHT_DETECTOR_INVERTED, RedstoneConverterRegistry::daylight);
    }

    public static void register(Block block, IRedstoneConverterBehaviour behaviour) {
        REGISTRY.put(block, behaviour);
    }

    public static float get(World level, IBlockState state, BlockPos pos, EnumFacing face) {
        var impl = REGISTRY.get(state.getBlock());
        if(impl != null)
            return impl.getSignal(level, state, pos, face);
        TileEntity te = level.getTileEntity(pos);
        if(te instanceof TileEntityGaugeBase gauge)   // Create speedometer / stressometer (+ Power Grid meters built on it)
            return gauge.dialTarget;
        if(te != null && te.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face))
            return container(te.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face));
        if(te instanceof IInventory inv)
            return container(inv);
        return defaultSignal(level, state, pos, face);
    }

    static float container(IItemHandler h) {
        if(h == null || h.getSlots() == 0)
            return 0;
        float fill = 0;
        for(int j = 0; j < h.getSlots(); ++j) {
            ItemStack stack = h.getStackInSlot(j);
            if(!stack.isEmpty())
                fill += (float) stack.getCount() / Math.min(h.getSlotLimit(j), stack.getMaxStackSize());
        }
        return fill / h.getSlots();
    }

    static float container(IInventory inv) {
        if(inv.getSizeInventory() == 0)
            return 0;
        float fill = 0;
        for(int j = 0; j < inv.getSizeInventory(); ++j) {
            ItemStack stack = inv.getStackInSlot(j);
            if(!stack.isEmpty())
                fill += (float) stack.getCount() / Math.min(inv.getInventoryStackLimit(), stack.getMaxStackSize());
        }
        return fill / inv.getSizeInventory();
    }

    static float daylight(World level, IBlockState state, BlockPos pos, EnumFacing face) {
        // 0.25 - 0.75 = Night
        float timeOfDay = level.getCelestialAngle(1.0f);
        boolean invert = state.getBlock() == Blocks.DAYLIGHT_DETECTOR_INVERTED;
        if(invert) {
            timeOfDay -= 0.25f;
            return 1 - Math.abs(timeOfDay - 0.25f) / 0.25f;
        } else {
            if(timeOfDay > 0.75f) {
                timeOfDay -= 0.75f;
            } else {
                timeOfDay += 0.25f;
            }
            return 1 - Math.abs(timeOfDay - 0.25f) / 0.25f;
        }
    }

    static float defaultSignal(World level, IBlockState state, BlockPos pos, EnumFacing face) {
        if(state.hasComparatorInputOverride()) {
            return state.getComparatorInputOverride(level, pos) / 15.0f;
        } else if(state.canProvidePower()) {
            return state.getWeakPower(level, pos, face) / 15.0f;
        } else {
            return level.getRedstonePower(pos, face) / 15.0f;
        }
    }
}
