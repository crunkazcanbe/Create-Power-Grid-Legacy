/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * one class for the three bulbs (upstream LightBulb / LvLightBulb / GrowthLamp), same rated numbers and filament model.
 */
package org.patryk3211.powergrid.electricity.light.bulb;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.BlockStem;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import javax.annotation.Nullable;
import java.util.List;

public class LightBulb extends Item {
    public static final int LIGHT_LEVEL_LOW_POWER = 10;
    public static final int LIGHT_LEVEL_FULL_POWER = 15;

    public enum Kind { LV, NORMAL, GROWTH }

    public final Kind kind;
    protected final float T_max, R_max, R_min;
    public final float dissipationFactor, thermalMass, overheatTemperature;
    protected final float power, voltage;
    /** model base name under powergrid:block/lamps/ ("light_bulb" / "growth_lamp") */
    public final String modelBase;

    /** upstream LightBulb.setProperties(ratedPower, ratedVoltage, minResistance, thermalMass) */
    public LightBulb(Kind kind, float ratedPower, float ratedVoltage, float minResistance, float thermalMass) {
        this.kind = kind;
        this.R_max = ratedVoltage * ratedVoltage / ratedPower;
        this.T_max = 1450f;
        this.R_min = minResistance;
        this.dissipationFactor = ratedPower / (T_max - ThermalBehaviour.STANDARD_TEMPERATURE);
        this.thermalMass = thermalMass;
        this.overheatTemperature = T_max + 400f;
        this.power = ratedPower;
        this.voltage = ratedVoltage;
        this.modelBase = kind == Kind.GROWTH ? "growth_lamp" : "light_bulb";
    }

    public float resistanceFunction(float temperature) {
        return R_min + ((R_max - R_min) / T_max) * temperature;
    }

    public boolean canBeDyed() {
        return kind != Kind.GROWTH;
    }

    /** LV bulbs never go past the low power glow (upstream LvLightBulb.State) */
    public int clampPowerLevel(int level) {
        return kind == Kind.LV ? Math.min(level, 1) : level;
    }

    /** growth lamp: random-ticks crops around it (upstream GrowthLamp.State#specialEffects) */
    public void specialEffects(World world, BlockPos origin, @Nullable EnumFacing facing) {
        if(kind != Kind.GROWTH || !(world instanceof WorldServer serverWorld))
            return;
        final var radius = ModdedConfigs.server().electricity.growthLampRadius.get();
        int xMin = -radius, xMax = radius;
        int yMin = -radius, yMax = radius;
        int zMin = -radius, zMax = radius;
        if(facing != null) {
            switch(facing) {
                case EAST -> xMin = 0;
                case WEST -> xMax = 0;
                case UP -> yMin = 0;
                case DOWN -> yMax = 0;
                case SOUTH -> zMin = 0;
                case NORTH -> zMax = 0;
            }
        }
        int chanceValue = ModdedConfigs.server().electricity.growthLampChance.get();
        var random = serverWorld.rand;
        for(int x = xMin; x <= xMax; x++) {
            for(int y = yMin; y <= yMax; y++) {
                for(int z = zMin; z <= zMax; z++) {
                    if(chanceValue > 1 && random.nextInt(chanceValue) != 0)
                        continue;
                    var pos = origin.add(x, y, z);
                    IBlockState state = serverWorld.getBlockState(pos);
                    if(affectedByLamp(state.getBlock()))
                        state.getBlock().randomTick(serverWorld, pos, state, random);
                }
            }
        }
    }

    /** 1.12 stand-in for the affected_by_lamp tag (bee_growables = crops, stems, berries + cactus, sugar cane) */
    public static boolean affectedByLamp(Block b) {
        return b instanceof BlockCrops || b instanceof BlockStem || b instanceof BlockCactus || b instanceof BlockReed || b instanceof BlockSapling;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.voltage.rated").string());
        tooltip.add(TextFormatting.DARK_AQUA + " " + NumberFormats.formatPrecise(voltage) + " " + Lang.translate("generic.unit.volt").string());
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.power.rated").string());
        tooltip.add(TextFormatting.YELLOW + " " + NumberFormats.formatPrecise(power) + " " + Lang.translate("generic.unit.watt").string());
    }
}
