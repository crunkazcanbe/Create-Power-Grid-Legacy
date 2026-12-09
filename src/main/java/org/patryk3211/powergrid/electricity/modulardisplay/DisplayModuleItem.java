/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.modulardisplay;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.patryk3211.powergrid.electricity.info.ElectricTooltips;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;

import javax.annotation.Nullable;
import java.util.List;

public class DisplayModuleItem extends Item implements IHaveElectricProperties {
    @Override
    public void appendProperties(ItemStack stack, @Nullable EntityPlayer player, List<String> tooltip) {
        ElectricTooltips.resistanceCoil(25f, player, tooltip);
        ElectricTooltips.currentMin(0.5f, tooltip);
        ElectricTooltips.powerMax(25f, tooltip);
    }
}
