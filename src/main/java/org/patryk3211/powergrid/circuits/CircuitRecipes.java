package org.patryk3211.powergrid.circuits;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreIngredient;
import net.minecraftforge.registries.IForgeRegistryEntry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Port stand-ins for the circuit recipes that upstream makes with Create machines (they carry the schematic NBT along):
 *  - unetched circuit: upstream sequenced assembly (deploy empty circuit, dough, copper sheet, press, 2 loops) on a schematic
 *    -> crafting: circuit schematic + empty circuit + dough + copper sheet
 *  - incomplete circuit: upstream mixing unetched circuit + 250 mB blazing acid (heated)
 *    -> crafting: unetched circuit + blaze powder + water bucket
 *  - schematic copy: upstream deploying an empty schematic onto a circuit schematic (kept)
 *    -> crafting: circuit schematic + empty schematic = two copies
 */
public class CircuitRecipes {
    @SubscribeEvent
    public void register(RegistryEvent.Register<IRecipe> e) {
        Item createIngredient = ForgeRegistries.ITEMS.getValue(new ResourceLocation("create", "ingredient"));
        Item emptySchematic = ForgeRegistries.ITEMS.getValue(new ResourceLocation("create", "empty_schematic"));
        Ingredient dough = createIngredient == null ? Ingredient.fromItem(Items.WHEAT) : Ingredient.fromStacks(new ItemStack(createIngredient, 1, 1));
        e.getRegistry().register(new NbtCopyRecipe("port_unetched_circuit", Ingredient.fromItem(CircuitItems.CIRCUIT_SCHEMATIC),
                Arrays.asList(Ingredient.fromItem(CircuitItems.EMPTY_CIRCUIT), dough, new OreIngredient("plateCopper")),
                new ItemStack(CircuitItems.UNETCHED_CIRCUIT), false));
        e.getRegistry().register(new NbtCopyRecipe("port_incomplete_circuit", Ingredient.fromItem(CircuitItems.UNETCHED_CIRCUIT),
                Arrays.asList(Ingredient.fromItem(Items.BLAZE_POWDER), Ingredient.fromItem(Items.WATER_BUCKET)),
                new ItemStack(CircuitItems.INCOMPLETE_CIRCUIT), false));
        if(emptySchematic != null)
            e.getRegistry().register(new NbtCopyRecipe("port_schematic_copy", Ingredient.fromItem(CircuitItems.CIRCUIT_SCHEMATIC),
                    Arrays.asList(Ingredient.fromItem(emptySchematic)), new ItemStack(CircuitItems.CIRCUIT_SCHEMATIC), true));
    }

    /** shapeless: one NBT source + other ingredients -> result with the source's NBT (optionally the source is kept) */
    public static class NbtCopyRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
        private final Ingredient source;
        private final List<Ingredient> others;
        private final ItemStack result;
        private final boolean keepSource;

        NbtCopyRecipe(String name, Ingredient source, List<Ingredient> others, ItemStack result, boolean keepSource) {
            setRegistryName("powergrid", name);
            this.source = source; this.others = others; this.result = result; this.keepSource = keepSource;
        }

        private int sourceSlot(InventoryCrafting inv) {
            List<Ingredient> need = new ArrayList<>(others);
            int src = -1;
            for(int i = 0; i < inv.getSizeInventory(); i++) {
                ItemStack s = inv.getStackInSlot(i);
                if(s.isEmpty()) continue;
                if(src < 0 && source.apply(s) && s.hasTagCompound()) { src = i; continue; }
                boolean used = false;
                for(int j = 0; j < need.size(); j++)
                    if(need.get(j).apply(s)) { need.remove(j); used = true; break; }
                if(!used) return -1;
            }
            return need.isEmpty() ? src : -1;
        }

        @Override public boolean matches(InventoryCrafting inv, World world) { return sourceSlot(inv) >= 0; }

        @Override
        public ItemStack getCraftingResult(InventoryCrafting inv) {
            int s = sourceSlot(inv);
            ItemStack out = result.copy();
            if(s >= 0) out.setTagCompound(inv.getStackInSlot(s).getTagCompound().copy());
            return out;
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
            NonNullList<ItemStack> rest = ForgeHooks.defaultRecipeGetRemainingItems(inv);
            if(keepSource) {
                int s = sourceSlot(inv);
                if(s >= 0) { ItemStack k = inv.getStackInSlot(s).copy(); k.setCount(1); rest.set(s, k); }
            }
            return rest;
        }

        @Override public boolean canFit(int w, int h) { return w * h >= others.size() + 1; }
        @Override public ItemStack getRecipeOutput() { return result; }
        @Override public boolean isDynamic() { return false; }

        @Override
        public NonNullList<Ingredient> getIngredients() {
            NonNullList<Ingredient> l = NonNullList.create();
            l.add(source);
            l.addAll(others);
            return l;
        }
    }
}
