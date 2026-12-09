/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.saw;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.equipment.portablebattery.BatteryUtils;

import java.util.*;

/** Portable Saw: a fast powered axe; sneak-mining a log fells the whole tree (upstream: Create's TreeCutter). */
public class SawItem extends ItemAxe {
    public SawItem() {
        super(ToolMaterial.IRON, 1.0f, -1.0f);   // upstream AxeItem(IRON, 1, -1)
        setMaxDamage(250);
    }

    public static int energyPerUse() {
        return ModdedConfigs.server().equipment.sawEnergyPerUse.get();
    }

    public static float baseSpeed() {
        return ModdedConfigs.server().equipment.sawMineSpeed.getF();
    }

    @Override
    public float getDestroySpeed(ItemStack stack, IBlockState state) {
        return (super.getDestroySpeed(stack, state) > 1 ? baseSpeed() : 1.0F) * (org.patryk3211.powergrid.equipment.ItemBoostUtils.isBoosted(stack) ? 2 : 1);
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return BatteryUtils.barVisible(BatteryUtils.CLIENT_PLAYER.get(), stack, energyPerUse());
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return BatteryUtils.barFraction(BatteryUtils.CLIENT_PLAYER.get(), stack, energyPerUse());
    }

    @Override
    public boolean onBlockDestroyed(ItemStack stack, World level, IBlockState state, BlockPos pos, EntityLivingBase miner) {
        if(miner instanceof EntityPlayer player) {
            boolean boosted = org.patryk3211.powergrid.equipment.ItemBoostUtils.useBoost(stack, player);
            float power = BatteryUtils.drawEnergy(player, energyPerUse() * (boosted ? 2 : 1));
            if(!level.isRemote && state.getBlockHardness(level, pos) != 0.0F && power == 0)
                stack.damageItem(1, miner);
            if(player.isSneaking() && power >= 0.3f && !level.isRemote && isLog(state))
                fellTree(level, pos);
            return true;
        }
        return super.onBlockDestroyed(stack, level, state, pos, miner);
    }

    static boolean isLog(IBlockState s) {
        return s.getBlock() instanceof net.minecraft.block.BlockLog || s.getMaterial() == Material.WOOD && s.getBlock().getRegistryName().getPath().contains("log");
    }

    /** logs connected to the broken one (above / beside, diagonals included) and their leaves are broken and dropped */
    static void fellTree(World level, BlockPos start) {
        Deque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        queue.add(start);
        seen.add(start);
        int broken = 0;
        while(!queue.isEmpty() && broken < 256) {
            BlockPos p = queue.poll();
            for(int dx = -1; dx <= 1; dx++)
                for(int dy = 0; dy <= 1; dy++)
                    for(int dz = -1; dz <= 1; dz++) {
                        BlockPos n = p.add(dx, dy, dz);
                        if(!seen.add(n) || Math.abs(n.getX() - start.getX()) > 12 || Math.abs(n.getZ() - start.getZ()) > 12)
                            continue;
                        IBlockState s = level.getBlockState(n);
                        if(isLog(s) || s.getMaterial() == Material.LEAVES) {
                            level.destroyBlock(n, true);
                            broken++;
                            if(isLog(s)) queue.add(n);
                        }
                    }
        }
    }

    @Override
    public void addInformation(net.minecraft.item.ItemStack stack, @javax.annotation.Nullable net.minecraft.world.World world, java.util.List<String> tooltip, net.minecraft.client.util.ITooltipFlag flag) {
        super.addInformation(stack, world, tooltip, flag);
        org.patryk3211.powergrid.equipment.ItemBoostUtils.addTooltip(stack, tooltip);
    }
}
