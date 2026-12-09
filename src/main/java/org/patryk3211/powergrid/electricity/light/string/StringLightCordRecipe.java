/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.light.string;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.registries.IForgeRegistryEntry;

/** One string light cord + dyes (in crafting-grid order) = the cord with that bulb colour pattern (upstream StringLightCordRecipe). */
public class StringLightCordRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    public StringLightCordRecipe() {
        setRegistryName(new ResourceLocation("powergrid", "string_light_cord_pattern"));
    }

    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        boolean cord = false, dye = false;
        for(int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if(s.isEmpty()) continue;
            if(s.getItem() instanceof StringLightCordItem) { if(cord) return false; cord = true; }
            else if(s.getItem() == Items.DYE) dye = true;
            else return false;
        }
        return cord && dye;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        ItemStack result = ItemStack.EMPTY;
        java.io.ByteArrayOutputStream colors = new java.io.ByteArrayOutputStream();
        for(int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if(s.getItem() instanceof StringLightCordItem) { result = s.copy(); result.setCount(1); }
            else if(s.getItem() == Items.DYE) colors.write(15 - s.getMetadata());   // dye damage -> EnumDyeColor meta
        }
        if(result.isEmpty()) return result;
        NBTTagCompound tag = result.hasTagCompound() ? result.getTagCompound() : new NBTTagCompound();
        tag.setByteArray("Pattern", colors.toByteArray());
        result.setTagCompound(tag);
        return result;
    }

    @Override public boolean canFit(int w, int h) { return w * h >= 2; }
    @Override public ItemStack getRecipeOutput() { return ItemStack.EMPTY; }
    @Override public boolean isDynamic() { return true; }
}
