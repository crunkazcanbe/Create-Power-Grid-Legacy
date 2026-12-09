/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.transformer;

import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

public class TransformerCoilParameters {
    private int turns;
    private int terminal1 = -1;
    private int terminal2 = -1;
    private Item item;

    public void writeNbt(NBTTagCompound tag) {
        tag.setInteger("Turns", turns);
        tag.setInteger("Terminal1", terminal1);
        tag.setInteger("Terminal2", terminal2);
        tag.setString("Item", item.getRegistryName().toString());
    }

    public boolean readNbt(NBTTagCompound tag) {
        var oldTurns = turns;
        var oldT1 = terminal1;
        var oldT2 = terminal2;
        var oldItem = item;

        turns = tag.getInteger("Turns");
        terminal1 = tag.getInteger("Terminal1");
        terminal2 = tag.getInteger("Terminal2");
        item = Item.REGISTRY.getObject(new ResourceLocation(tag.getString("Item")));

        return turns != oldTurns || terminal1 != oldT1 || terminal2 != oldT2 || (oldItem == null) != (item == null);
    }

    public boolean clear() {
        if(item != null) {
            turns = 0;
            terminal1 = -1;
            terminal2 = -1;
            item = null;
            return true;
        }
        return false;
    }

    public boolean isDefined() {
        return item != null;
    }

    public int getTurns() {
        return turns;
    }

    public int getTerminal1() {
        return terminal1;
    }

    public int getTerminal2() {
        return terminal2;
    }

    public void set(int terminal1, int terminal2, int turns, Item item) {
        this.terminal1 = terminal1;
        this.terminal2 = terminal2;
        this.turns = turns;
        this.item = item;
    }

    public Item getItem() {
        return item;
    }
}
