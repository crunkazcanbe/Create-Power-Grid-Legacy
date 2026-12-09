/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream Range / Power / Voltage / Current / Resistance / ElectricPropertiesUtils tooltip helpers in one class.
 */
package org.patryk3211.powergrid.electricity.info;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

public final class ElectricTooltips {
    private ElectricTooltips() {}

    private static void line(List<String> tooltip, String key, TextFormatting color, float value, Lang.Builder unit) {
        tooltip.add(Lang.translate(key).style(TextFormatting.GRAY).string());
        tooltip.add(Lang.text(" ").add(Lang.number(value)).text(" ").add(unit).style(color).string());
    }

    // ---- Range
    public static void rangeMax(int value, List<String> tooltip) {
        line(tooltip, "tooltip.range.max", TextFormatting.AQUA, value, Lang.translate("generic.unit.block"));
    }

    // ---- Power
    public static void powerRated(float value, List<String> tooltip) { line(tooltip, "tooltip.power.rated", TextFormatting.YELLOW, value, Unit.POWER.get()); }
    public static void powerMax(float power, List<String> tooltip) { line(tooltip, "tooltip.power.max", TextFormatting.RED, power, Unit.POWER.get()); }
    public static void powerMax(ItemStack stack, List<String> tooltip) {
        if(stack.getItem() instanceof ItemBlock ib && BlockValues.hasThermal(ib.getBlock()))
            powerMax(BlockValues.thermalPower(ib.getBlock()), tooltip);
    }

    // ---- Voltage
    public static void voltage(String key, TextFormatting color, float value, List<String> tooltip) { line(tooltip, key, color, value, Unit.VOLTAGE.get()); }
    public static void voltageMax(float value, List<String> tooltip) { voltage("tooltip.voltage.max", TextFormatting.RED, value, tooltip); }
    public static void voltageMin(float value, List<String> tooltip) { voltage("tooltip.voltage.min", TextFormatting.DARK_AQUA, value, tooltip); }
    public static void voltageRated(float value, List<String> tooltip) { voltage("tooltip.voltage.rated", TextFormatting.DARK_AQUA, value, tooltip); }

    // ---- Current
    public static void current(String key, TextFormatting color, float value, List<String> tooltip) { line(tooltip, key, color, value, Unit.CURRENT.get()); }
    public static void currentMax(float value, List<String> tooltip) { current("tooltip.current.max", TextFormatting.RED, value, tooltip); }
    public static void currentMin(float value, List<String> tooltip) { current("tooltip.current.min", TextFormatting.RED, value, tooltip); }
    public static void currentMax(float resistance, float power, List<String> tooltip) {
        currentMax((float) Math.round(Math.sqrt(power / resistance) * 10) / 10, tooltip);
    }
    /** I max of a block from its config resistance (+ suffix) and max power */
    public static void currentMax(Block block, @Nullable String suffix, List<String> tooltip) {
        float r = suffix == null ? BlockValues.resistance(block) : BlockValues.resistance(block, suffix);
        currentMax(r, BlockValues.thermalPower(block), tooltip);
    }

    // ---- Resistance (only shown with goggles, like upstream)
    private static void resistance(String key, float value, @Nullable EntityPlayer player, List<String> tooltip, Lang.Builder unit) {
        if(value == 0 || !wearingGoggles(player))
            return;
        tooltip.add(Lang.translate(key).style(TextFormatting.GRAY).string());
        tooltip.add(Lang.text(" ").add(formatPrefixed(value, unit)).style(TextFormatting.DARK_AQUA).string());
    }

    private static Lang.Builder formatPrefixed(float value, Lang.Builder unit) {
        if(value < 1) return Lang.number(value * 1000).text(" m").add(unit);
        if(value < 1000) return Lang.number(value).text(" ").add(unit);
        if(value < 1000000) return Lang.number(value / 1000).text(" k").add(unit);
        return Lang.number(value / 1000000).text(" M").add(unit);
    }

    public static void resistanceSeries(float v, @Nullable EntityPlayer p, List<String> t) { resistance("tooltip.resistance.series", v, p, t, Unit.RESISTANCE.get()); }
    public static void resistanceMinimum(float v, @Nullable EntityPlayer p, List<String> t) { resistance("tooltip.resistance.minimum", v, p, t, Unit.RESISTANCE.get()); }
    public static void resistanceMaximum(float v, @Nullable EntityPlayer p, List<String> t) { resistance("tooltip.resistance.maximum", v, p, t, Unit.RESISTANCE.get()); }
    public static void resistanceSwitch(float v, @Nullable EntityPlayer p, List<String> t) { resistance("tooltip.resistance.switch", v, p, t, Unit.RESISTANCE.get()); }
    public static void resistanceCoil(float v, @Nullable EntityPlayer p, List<String> t) { resistance("tooltip.resistance.coil", v, p, t, Unit.RESISTANCE.get()); }

    public static boolean wearingGoggles(@Nullable EntityPlayer player) {
        return player != null && player.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() instanceof nl.melonstudios.create.item.ItemGoggles;
    }

    /** "Hold [Shift] for electrical properties" header (upstream ElectricPropertiesUtils#header) */
    public static String header(boolean shift) {
        String[] hold = Lang.translate("tooltip.holdForDescription", "$").string().split("\\$");
        String key = (shift ? TextFormatting.WHITE : TextFormatting.GRAY) + "Shift";
        return TextFormatting.DARK_GRAY + (hold.length > 0 ? hold[0] : "Hold [") + key + TextFormatting.DARK_GRAY + (hold.length > 1 ? hold[1] : "]");
    }

    /** upstream ElectricPropertiesUtils#modify */
    public static void modify(IHaveElectricProperties properties, ItemStack stack, @Nullable EntityPlayer player, boolean shift, List<String> tooltip) {
        if(!properties.alwaysDisplay()) {
            tooltip.add(header(shift));
            if(shift)
                properties.appendProperties(stack, player, tooltip);
        } else {
            properties.appendProperties(stack, player, tooltip);
        }
    }
}
