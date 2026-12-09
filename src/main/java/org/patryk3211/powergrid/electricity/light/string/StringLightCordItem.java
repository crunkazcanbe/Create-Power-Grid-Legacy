/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.light.string;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.wire.WireType;
import org.patryk3211.powergrid.electricity.wire.powercord.CordItem;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

/**
 * String light cord (upstream StringLightCordItem + StringLightCordEntity): a power cord with light bulbs along it. Plug it
 * into two cord devices (junctions, sockets, batteries ...) like a copper cord; at 120 V the bulbs glow (and light the area),
 * much above that they burn out. Craft it with dyes to give the bulbs a colour pattern.
 */
public class StringLightCordItem extends CordItem {
    public StringLightCordItem() {
        super(WireType.get("string_light_cord"));
    }

    @Nullable
    @Override
    protected int[] pattern(ItemStack stack) {
        if(!stack.hasTagCompound()) return null;
        byte[] dyes = stack.getTagCompound().getByteArray("Pattern");
        if(dyes.length == 0) return null;
        int[] rgb = new int[dyes.length];
        for(int i = 0; i < dyes.length; i++) rgb[i] = EnumDyeColor.byMetadata(dyes[i]).getColorValue();
        return rgb;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        super.addInformation(stack, world, tooltip, flag);
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.voltage.rated").string() + " " + TextFormatting.GOLD + "120 V");
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.power.rated").string() + " " + TextFormatting.GOLD + "3 W / bulb");
        if(stack.hasTagCompound() && stack.getTagCompound().getByteArray("Pattern").length > 0) {
            StringBuilder sb = new StringBuilder(TextFormatting.GRAY + Lang.translate("tooltip.string_light_cord_pattern").string());
            for(byte b : stack.getTagCompound().getByteArray("Pattern"))
                sb.append(dyeFormat(EnumDyeColor.byMetadata(b))).append("O");
            tooltip.add(sb.toString());
        }
    }

    private static TextFormatting dyeFormat(EnumDyeColor c) {
        return switch(c) {
            case WHITE -> TextFormatting.WHITE; case ORANGE -> TextFormatting.GOLD; case MAGENTA, PINK -> TextFormatting.LIGHT_PURPLE;
            case LIGHT_BLUE -> TextFormatting.AQUA; case YELLOW -> TextFormatting.YELLOW; case LIME -> TextFormatting.GREEN;
            case GRAY -> TextFormatting.DARK_GRAY; case SILVER -> TextFormatting.GRAY; case CYAN -> TextFormatting.DARK_AQUA;
            case PURPLE -> TextFormatting.DARK_PURPLE; case BLUE -> TextFormatting.BLUE; case BROWN, RED -> TextFormatting.RED;
            case GREEN -> TextFormatting.DARK_GREEN; case BLACK -> TextFormatting.BLACK;
        };
    }
}
