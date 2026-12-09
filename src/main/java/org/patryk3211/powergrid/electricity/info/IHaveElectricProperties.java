/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.info;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/** A block or item that lists electrical ratings in its tooltip (shown while holding shift). */
public interface IHaveElectricProperties {
    void appendProperties(ItemStack stack, @Nullable EntityPlayer player, List<String> tooltip);

    default boolean alwaysDisplay() {
        return false;
    }
}
