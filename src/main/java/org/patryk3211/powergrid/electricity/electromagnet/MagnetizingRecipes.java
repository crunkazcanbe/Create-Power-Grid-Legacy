package org.patryk3211.powergrid.electricity.electromagnet;

import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

/**
 * Electromagnet recipes (upstream powergrid:magnetization: andesite alloy -> magnet, crushed iron -> 8 + 40% 3 nuggets).
 * Other code (sequenced assembly, JEI) can add / read them here.
 */
public final class MagnetizingRecipes {
    private MagnetizingRecipes() {}

    public static final class Output {
        public final ItemStack stack; public final float chance;
        public Output(ItemStack stack, float chance) { this.stack = stack; this.chance = chance; }
    }

    public static final class Recipe {
        public final Predicate<ItemStack> input;
        public final List<ItemStack> displayInputs;
        public final List<Output> outputs;
        public Recipe(Predicate<ItemStack> input, List<ItemStack> displayInputs, List<Output> outputs) {
            this.input = input; this.displayInputs = displayInputs; this.outputs = outputs;
        }

        public List<ItemStack> roll(Random r) {
            List<ItemStack> out = new ArrayList<>();
            for (Output o : outputs) if (o.chance >= 1 || r.nextFloat() < o.chance) out.add(o.stack.copy());
            return out;
        }
    }

    public static final List<Recipe> RECIPES = new ArrayList<>();

    public static void add(ItemStack in, Output... outs) {
        ItemStack key = in.copy();
        RECIPES.add(new Recipe(s -> !s.isEmpty() && s.getItem() == key.getItem() && (key.getMetadata() == OreDictionary.WILDCARD_VALUE || key.getMetadata() == s.getMetadata()),
                java.util.Collections.singletonList(key), java.util.Arrays.asList(outs)));
    }

    public static void addOre(String ore, Output... outs) {
        RECIPES.add(new Recipe(s -> {
            if (s.isEmpty()) return false;
            for (int id : OreDictionary.getOreIDs(s)) if (ore.equals(OreDictionary.getOreName(id))) return true;
            return false;
        }, OreDictionary.getOres(ore, false), java.util.Arrays.asList(outs)));
    }

    private static boolean defaults;

    /** upstream data/powergrid/recipes/magnetization (added on first use, after every item exists) */
    public static void ensureDefaults() {
        if (defaults) return;
        defaults = true;
        net.minecraft.item.Item magnet = org.patryk3211.powergrid.collections.PGRegistry.item("magnet");
        net.minecraft.item.Item ingredient = net.minecraft.item.Item.REGISTRY.getObject(new net.minecraft.util.ResourceLocation("create", "ingredient"));
        if (magnet != null && ingredient != null)
            add(new ItemStack(ingredient, 1, 15), new Output(new ItemStack(magnet), 1));   // create:andesite_alloy
        addOre("crushedIron", new Output(new ItemStack(net.minecraft.init.Items.IRON_NUGGET, 8), 1),
                new Output(new ItemStack(net.minecraft.init.Items.IRON_NUGGET, 3), 0.4f));
    }

    public static Recipe find(ItemStack s) {
        ensureDefaults();
        for (Recipe r : RECIPES) if (r.input.test(s)) return r;
        return null;
    }
}
