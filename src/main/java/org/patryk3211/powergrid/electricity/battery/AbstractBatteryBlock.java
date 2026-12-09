/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.battery;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;

import javax.annotation.Nullable;

/** Battery blocks keep their charge as "Energy" item NBT when broken and placed again (upstream AbstractBatteryBlock + loot). */
public abstract class AbstractBatteryBlock extends ElectricBlock {
    public AbstractBatteryBlock(Material material) {
        super(material);
    }

    public abstract BatterySpec getSpec();

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        if(stack.hasTagCompound() && stack.getTagCompound().hasKey("Energy")) {
            TileEntity te = world.getTileEntity(pos);
            if(te instanceof BatteryBlockEntity be)
                be.setEnergy(stack.getTagCompound().getDouble("Energy"));
        }
    }

    // keep the tile until the drops are made (1.12 removes it before getDrops otherwise)
    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        return willHarvest || super.removedByPlayer(state, world, pos, player, false);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack tool) {
        super.harvestBlock(world, player, pos, state, te, tool);
        world.setBlockToAir(pos);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        ItemStack stack = new ItemStack(getItemDropped(state, RANDOM, fortune), 1, damageDropped(state));
        if(stack.isEmpty())
            return;
        TileEntity te = world.getTileEntity(pos);
        if(te instanceof BatteryBlockEntity be && be.dropsCharge()) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setDouble("Energy", Math.floor(be.getEnergy()));
            stack.setTagCompound(tag);
        }
        drops.add(stack);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if(!(te instanceof BatteryBlockEntity be))
            return 0;
        double fill = be.getEnergy() / be.getCapacity();
        return (int) Math.floor(fill * 14.0f) + (fill > 0.001 ? 1 : 0);
    }
}
