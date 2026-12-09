/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream fills an incomplete circuit with a Mechanical Arm putting component items onto it on a depot (mixins into
 * Create). Port stand-in: hold the incomplete circuit and right-click: the next missing component is taken from your
 * inventory and inserted (same assembly NBT and rules, so the Arm path can be added later without changing items).
 */
package org.patryk3211.powergrid.circuits.circuitboard;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.circuits.CircuitItems;
import org.patryk3211.powergrid.circuits.components.ComponentRegistry;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;

public class IncompleteCircuitItem extends Item {
    public IncompleteCircuitItem() {
        setMaxStackSize(1);
    }

    private static NBTTagCompound makeAssemblyTag(NBTTagCompound schematicTag) {
        var schematic = CircuitSchematic.fromNbt(schematicTag);
        var componentAmounts = new HashMap<org.patryk3211.powergrid.circuits.components.Component, Integer>();
        int componentCount = 0;
        for(var placed : schematic.components()) {
            componentAmounts.compute(placed.component, (key, current) -> current == null ? 1 : current + 1);
            ++componentCount;
        }
        var componentTag = new NBTTagCompound();
        componentAmounts.forEach((component, count) -> componentTag.setInteger(ComponentRegistry.getId(component).toString(), count));

        var assemblyTag = new NBTTagCompound();
        assemblyTag.setTag("Missing", componentTag);
        assemblyTag.setInteger("Inserted", 0);
        assemblyTag.setInteger("Total", componentCount);
        return assemblyTag;
    }

    private static boolean insertComponent(NBTTagCompound assemblyTag, ItemStack component) {
        var missingComponents = assemblyTag.getCompoundTag("Missing");
        var location = ComponentRegistry.getComponentId(null, component);
        if(location == null)
            return false;
        var id = location.toString();
        if(!missingComponents.hasKey(id))
            return false;
        int missingAmount = missingComponents.getInteger(id);
        if(--missingAmount <= 0) {
            missingComponents.removeTag(id);
        } else {
            missingComponents.setInteger(id, missingAmount);
        }
        assemblyTag.setInteger("Inserted", assemblyTag.getInteger("Inserted") + 1);
        return true;
    }

    /** the circuit with one more component in it, or null if this component is not needed */
    @Nullable
    public static ItemStack insert(World level, ItemStack circuit, ItemStack component) {
        if(circuit.getItem() != CircuitItems.INCOMPLETE_CIRCUIT || !circuit.hasTagCompound())
            return null;
        var tag = circuit.getTagCompound().copy();
        if(!tag.hasKey("Assembly")) {
            tag.setTag("Assembly", makeAssemblyTag(tag.getCompoundTag("Schematic")));
        }
        if(!insertComponent(tag.getCompoundTag("Assembly"), component))
            return null;
        var missing = tag.getCompoundTag("Assembly").getCompoundTag("Missing");
        ItemStack newStack;
        if(missing.isEmpty()) {
            tag.removeTag("Assembly");
            newStack = new ItemStack(CircuitItems.CIRCUIT_BOARD);
        } else {
            newStack = new ItemStack(CircuitItems.INCOMPLETE_CIRCUIT);
        }
        newStack.setTagCompound(tag);
        return newStack;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack circuit = player.getHeldItem(hand);
        if(world.isRemote)
            return new ActionResult<>(EnumActionResult.SUCCESS, circuit);
        var inv = player.inventory;
        for(int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if(s.isEmpty() || s == circuit)
                continue;
            ItemStack result = insert(world, circuit, s);
            if(result == null)
                continue;
            if(!player.isCreative())
                s.shrink(1);
            world.playSound(null, player.posX, player.posY, player.posZ, ModdedSoundEvents.UI_PLACE_COMPONENT.event, SoundCategory.PLAYERS, 0.6f, 1.2f);
            return new ActionResult<>(EnumActionResult.SUCCESS, result);
        }
        player.sendStatusMessage(Lang.translate("message.circuit_assembly.missing").style(TextFormatting.RED).component(), true);
        return new ActionResult<>(EnumActionResult.FAIL, circuit);
    }

    public static float getProgress(ItemStack stack) {
        if(!stack.hasTagCompound() || !stack.getTagCompound().hasKey("Assembly"))
            return 0;
        var assemblyTag = stack.getTagCompound().getCompoundTag("Assembly");
        return (float) assemblyTag.getInteger("Inserted") / Math.max(1, assemblyTag.getInteger("Total"));
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1 - getProgress(stack);
    }

    @Override
    public int getRGBDurabilityForDisplay(ItemStack stack) {
        float t = getProgress(stack);
        int a = 0xFFC074, b = 0x46FFE0;
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag context) {
        if(!stack.hasTagCompound())
            return;
        NBTTagCompound assemblyTag;
        if(!stack.getTagCompound().hasKey("Assembly")) {
            if(!stack.getTagCompound().hasKey("Schematic"))
                return;
            assemblyTag = makeAssemblyTag(stack.getTagCompound().getCompoundTag("Schematic"));
        } else {
            assemblyTag = stack.getTagCompound().getCompoundTag("Assembly");
        }
        tooltip.add("");
        tooltip.add(Lang.translate("tooltip.circuit_assembly").style(TextFormatting.GRAY).string());
        var inserted = assemblyTag.getInteger("Inserted");
        var total = assemblyTag.getInteger("Total");
        tooltip.add(Lang.translate("tooltip.circuit_assembly.progress").text(String.format(": %d/%d", inserted, total))
                .style(TextFormatting.DARK_GRAY).string());
        var missing = assemblyTag.getCompoundTag("Missing");
        int index = 0;
        for(var componentId : missing.getKeySet()) {
            var component = ComponentRegistry.getOrNull(new ResourceLocation(componentId));
            var item = ComponentRegistry.getItem(component);
            String name = item == null ? componentId : new ItemStack(item).getDisplayName();
            var line = index == 0
                    ? Lang.translate("tooltip.circuit_assembly.insert").text(" " + name).style(TextFormatting.AQUA).string()
                    : Lang.text("-> ").add(Lang.translate("tooltip.circuit_assembly.insert")).text(" " + name).style(TextFormatting.DARK_AQUA).string();
            tooltip.add(line);
            if(++index >= 2)
                break;
        }
        tooltip.add(TextFormatting.DARK_GRAY + Lang.translate("tooltip.circuit_assembly.port_hint").string());
    }
}
