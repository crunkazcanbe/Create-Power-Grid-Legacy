/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * a plain registry instead of a Registrate/Forge registry; component -> item from the upstream component_items data
 * (item id + optional ore dictionary name instead of an item tag).
 */
package org.patryk3211.powergrid.circuits.components;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

public class ComponentRegistry {
    private static final Map<ResourceLocation, Component> BY_ID = new LinkedHashMap<>();
    private static final Map<Component, ResourceLocation> IDS = new IdentityHashMap<>();
    private static final Map<Component, String> ITEMS = new IdentityHashMap<>();
    private static final Map<Component, String> ORES = new IdentityHashMap<>();

    public static <T extends Component> T register(ResourceLocation id, T component, String itemId, @Nullable String oreName) {
        BY_ID.put(id, component);
        IDS.put(component, id);
        ITEMS.put(component, itemId);
        if (oreName != null) ORES.put(component, oreName);
        return component;
    }

    public static Iterable<Component> entries() {
        return BY_ID.values();
    }

    @Nonnull
    public static ResourceLocation getId(@Nonnull Component component) {
        return Objects.requireNonNull(IDS.get(component), "This component is not registered");
    }

    @Nonnull
    public static Component get(@Nonnull ResourceLocation id) {
        if ("powergrid:electron_tube".equals(id.toString()))
            id = new ResourceLocation("powergrid", "triode");
        return Objects.requireNonNull(BY_ID.get(id), "This id doesn't exist: " + id);
    }

    @Nullable
    public static Component getOrNull(ResourceLocation id) {
        return BY_ID.get(id);
    }

    @Nullable
    public static Item getItem(@Nullable World level, @Nullable Component component) {
        return getItem(component);
    }

    @Nullable
    public static Item getItem(@Nullable Component component) {
        if (component == null) return null;
        String id = ITEMS.get(component);
        return id == null ? null : ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
    }

    @Nullable
    public static String getOre(@Nullable Component component) {
        return component == null ? null : ORES.get(component);
    }

    /** true if the stack can be used as this component (its item or the ore dictionary entry) */
    public static boolean matches(Component component, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() == getItem(component)) return true;
        String ore = ORES.get(component);
        if (ore != null) for (int id : OreDictionary.getOreIDs(stack)) if (ore.equals(OreDictionary.getOreName(id))) return true;
        return false;
    }

    @Nullable
    public static ResourceLocation getComponentId(@Nullable World level, ItemStack stack) {
        Component c = getComponent(stack);
        return c == null ? null : getId(c);
    }

    @Nullable
    public static Component getComponent(ItemStack stack) {
        for (Component c : BY_ID.values()) if (matches(c, stack)) return c;
        return null;
    }

    @Nullable
    public static Component getComponent(Item item) {
        return getComponent(new ItemStack(item));
    }
}
