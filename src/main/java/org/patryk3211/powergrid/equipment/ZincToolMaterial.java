/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment;

import net.minecraft.item.Item;
import net.minecraftforge.common.util.EnumHelper;

/** upstream ZincToolMaterial: 150 uses, speed 6, +1.5 damage, level 1, enchantability 12 (repair: zinc ingot) */
public final class ZincToolMaterial {
    private ZincToolMaterial() {}
    public static final Item.ToolMaterial INSTANCE = EnumHelper.addToolMaterial("POWERGRID_ZINC", 1, 150, 6.0f, 1.5f, 12);
}
