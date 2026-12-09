/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.portablebattery;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketTitle;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;

/** Energy of the worn Portable Battery, used by the powered tools (upstream BatteryUtils). */
public class BatteryUtils {
    /** the client player (set by the client group; null on a dedicated server), for durability bars */
    public static java.util.function.Supplier<EntityPlayer> CLIENT_PLAYER = () -> null;

    // ponytail: Create's Capacity enchantment does not exist in Create Legacy+, so the level is always 0
    public static int getMaxCharge(ItemStack stack) {
        return getMaxCharge(0);
    }

    public static int getMaxCharge(int level) {
        return ModdedConfigs.server().equipment.portableBatteryBaseCapacity.get() +
                ModdedConfigs.server().equipment.portableBatteryEnchantCapacity.get() * level;
    }

    public static int getCurrentCharge(ItemStack stack) {
        if(!stack.hasTagCompound())
            return 0;
        return stack.getTagCompound().getInteger("Charge");
    }

    public static void setCharge(ItemStack stack, int charge) {
        if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound().setInteger("Charge", charge);
    }

    /** take energy from the worn battery; returns the output fraction (0 = nothing, 1 = full power; creative = 1) */
    public static float drawEnergy(EntityPlayer player, int energy) {
        if(player.capabilities.isCreativeMode)
            return 1.0f;
        var stack = player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if(stack.isEmpty() || !(stack.getItem() instanceof PortableBatteryItem))
            return 0.0f;
        var charge = getCurrentCharge(stack);
        float chargePercent = (float) charge / getMaxCharge(stack);
        float outputPercent = 1.0f;
        if(chargePercent < 0.5f) {
            // High ESR causing lower energy output
            outputPercent = chargePercent / 0.5f;
            if(outputPercent < 0.25f)
                outputPercent = 0.25f;
        }
        if(energy == 0 || !stack.hasTagCompound())
            return 0.0f;
        setCharge(stack, Math.max(charge - energy, 0));
        if(charge < energy)
            return 0.0f;
        if(player instanceof EntityPlayerMP serverPlayer) {
            float maxCharge = getMaxCharge(stack);
            sendWarning(serverPlayer, charge, charge - energy, (maxCharge / 10));
            sendWarning(serverPlayer, charge, charge - energy, 25);
        }
        return outputPercent;
    }

    @Nullable
    public static ItemStack getBattery(EntityPlayer player) {
        var stack = player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if(!(stack.getItem() instanceof PortableBatteryItem))
            return null;
        return stack;
    }

    public static float tryDrawEnergy(ItemStack battery, int energy) {
        var charge = getCurrentCharge(battery);
        float chargePercent = (float) charge / getMaxCharge(battery);
        float outputPercent = 1.0f;
        if(chargePercent < 0.5f) {
            outputPercent = chargePercent / 0.5f;
            if(outputPercent < 0.25f)
                outputPercent = 0.25f;
        }
        if(energy == 0 || !battery.hasTagCompound())
            return 0.0f;
        if(charge < energy)
            return 0.0f;
        return outputPercent;
    }

    private static void sendWarning(EntityPlayerMP player, float charge, float newCharge, float threshold) {
        if (newCharge > threshold)
            return;
        if (charge <= threshold)
            return;
        boolean depleted = threshold <= 25;
        ModdedSoundEvents.UI_FAIL.playOnServer(player.world, player.getPosition(), .75f, 1);
        ModdedSoundEvents.WIRE_BURNED.playOnServer(player.world, player.getPosition(), 1, .5f);
        player.connection.sendPacket(new SPacketTitle(10, 40, 10));
        player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.SUBTITLE,
                new net.minecraft.util.text.TextComponentTranslation(PowerGrid.MOD_ID + "." + (depleted ? "gui.portable.battery.depleted" : "gui.portable.battery.low"))
                        .setStyle(new net.minecraft.util.text.Style().setColor(depleted ? TextFormatting.RED : TextFormatting.GOLD))));
        player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE, new TextComponentString("")));
    }

    /** durability-bar helpers for the powered tools: show the worn battery charge while it can power them */
    public static double barFraction(@Nullable EntityPlayer player, ItemStack tool, int energyPerUse) {
        if(player != null && energyPerUse > 0) {
            var battery = getBattery(player);
            if(battery != null && tryDrawEnergy(battery, energyPerUse) > 0)
                return 1 - Math.min(1, (double) getCurrentCharge(battery) / getMaxCharge(battery));
        }
        return tool.getMaxDamage() == 0 ? 0 : (double) tool.getItemDamage() / tool.getMaxDamage();
    }

    public static boolean barVisible(@Nullable EntityPlayer player, ItemStack tool, int energyPerUse) {
        if(energyPerUse == 0)
            return false;
        if(player != null) {
            var battery = getBattery(player);
            if(battery != null && tryDrawEnergy(battery, energyPerUse) > 0)
                return true;
        }
        return tool.isItemDamaged();
    }
}
