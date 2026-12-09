package org.patryk3211.powergrid.electricity.wire;

import net.minecraft.item.Item;

/** Wire cutter: right-click a hanging wire to cut it (all items back; shears work too but waste a quarter). */
public class WireCutterItem extends Item {
    public WireCutterItem() {
        setMaxStackSize(1);
        setMaxDamage(238);
    }
}
