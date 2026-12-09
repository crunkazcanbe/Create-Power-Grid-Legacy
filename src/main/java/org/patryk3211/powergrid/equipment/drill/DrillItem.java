/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.drill;

import com.google.common.collect.ImmutableSet;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.equipment.portablebattery.BatteryUtils;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Portable Drill: mines everything a diamond pickaxe or shovel can, faster the longer it keeps drilling (upstream: from
 * drillMineSpeedBase up to drillMineSpeedBulk over 80 ticks; 1.12 uses the BreakSpeed event instead of a player mixin).
 */
public class DrillItem extends ItemTool {
    public static final int MAX_SPEED_TICKS = 80;
    public static final int TICKS_PER_SPEED_LEVEL = 20;

    public DrillItem() {
        super(1.0f, -3.0f, ToolMaterial.DIAMOND, ImmutableSet.of());
        setMaxDamage(250);
        setMaxStackSize(1);
        setHarvestLevel("pickaxe", 3);
        setHarvestLevel("shovel", 3);
    }

    public static boolean canMine(IBlockState state) {
        var m = state.getMaterial();
        String tool = state.getBlock().getHarvestTool(state);
        return "pickaxe".equals(tool) || "shovel".equals(tool) || m == Material.ROCK || m == Material.IRON || m == Material.ANVIL
                || m == Material.GROUND || m == Material.GRASS || m == Material.SAND || m == Material.SNOW || m == Material.CRAFTED_SNOW || m == Material.CLAY;
    }

    public static int energyPerUse() {
        return ModdedConfigs.server().equipment.drillEnergyPerUse.get();
    }

    public static float baseSpeed() {
        return ModdedConfigs.server().equipment.drillMineSpeedBase.getF();
    }

    public static float bulkSpeed() {
        return ModdedConfigs.server().equipment.drillMineSpeedBulk.getF();
    }

    @Override
    public float getDestroySpeed(ItemStack stack, IBlockState state) {
        return canMine(state) ? baseSpeed() : 1.0F;
    }

    @Override
    public boolean canHarvestBlock(IBlockState state) {
        return canMine(state);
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
            Drilling.get(player).drilled(power, level.getTotalWorldTime());
            if(!level.isRemote && state.getBlockHardness(level, pos) != 0.0F && power == 0)
                stack.damageItem(1, miner);
            return true;
        }
        return super.onBlockDestroyed(stack, level, state, pos, miner);
    }

    /** per-player continuous drilling (upstream PlayerDrillExtensions) */
    public static final class Drilling {
        private static final Map<UUID, Drilling> MAP = new WeakHashMap<>();
        int ticks;
        float power = 1;
        long lastTick;

        static Drilling get(EntityPlayer p) { return MAP.computeIfAbsent(p.getUniqueID(), k -> new Drilling()); }

        void drilled(float power, long now) {
            this.power = power;
            if(now - lastTick > 30) ticks = 0;
            lastTick = now;
        }

        float speed(long now) {
            if(now - lastTick > 30) ticks = 0;
            else ticks = Math.min(MAX_SPEED_TICKS, ticks + 1);
            int level = ticks / TICKS_PER_SPEED_LEVEL;
            float f = level / (float) (MAX_SPEED_TICKS / TICKS_PER_SPEED_LEVEL);
            return (baseSpeed() + (bulkSpeed() - baseSpeed()) * f) * Math.max(power, 0.25f);
        }
    }

    public static final class Events {
        @SubscribeEvent
        public void breakSpeed(PlayerEvent.BreakSpeed e) {
            var p = e.getEntityPlayer();
            if(!(p.getHeldItemMainhand().getItem() instanceof DrillItem) || !canMine(e.getState()))
                return;
            float s = Drilling.get(p).speed(p.world.getTotalWorldTime());
            e.setNewSpeed(e.getOriginalSpeed() / baseSpeed() * s);
        }
    }

    @Override
    public void addInformation(net.minecraft.item.ItemStack stack, @javax.annotation.Nullable net.minecraft.world.World world, java.util.List<String> tooltip, net.minecraft.client.util.ITooltipFlag flag) {
        super.addInformation(stack, world, tooltip, flag);
        org.patryk3211.powergrid.equipment.ItemBoostUtils.addTooltip(stack, tooltip);
    }
}
