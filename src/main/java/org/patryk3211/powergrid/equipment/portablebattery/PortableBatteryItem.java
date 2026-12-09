/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.portablebattery;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.energy.CapabilityEnergy;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * Portable Battery (Create backtank style): worn as a chestplate it powers the Electro-Zapper / Baton / Portable Drill /
 * Portable Saw and charges Forge Energy items in the main hand; right-click a block to set it down, wire it to a grid to
 * charge it, right-click it with an empty hand (and empty chest slot) to wear it again.
 */
public class PortableBatteryItem extends ItemArmor {
    public static final ArmorMaterial ZINC = EnumHelper.addArmorMaterial("POWERGRID_ZINC", "powergrid:zinc", 10,
            new int[]{1, 2, 3, 1}, 12, SoundEvents.ITEM_ARMOR_EQUIP_GENERIC, 0);
    public static final int BAR_COLOR = 0xEFEFDE;
    private final Supplier<Block> block;

    public PortableBatteryItem(Supplier<Block> block) {
        super(ZINC, 0, EntityEquipmentSlot.CHEST);
        this.block = block;
        setMaxDamage(0);
        setMaxStackSize(1);
    }

    @Nullable
    public static PortableBatteryItem getWornBy(Entity entity) {
        if(entity instanceof EntityPlayer p && p.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() instanceof PortableBatteryItem battery)
            return battery;
        return null;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return "powergrid:textures/models/armor/zinc_layer_1.png";
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1 - Math.max(0, Math.min(1, (double) BatteryUtils.getCurrentCharge(stack) / BatteryUtils.getMaxCharge(stack)));
    }

    @Override
    public int getRGBDurabilityForDisplay(ItemStack stack) {
        return BAR_COLOR;
    }

    /** place the battery block (upstream: the item uses its placeable block item) */
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        IBlockState clicked = world.getBlockState(pos);
        BlockPos place = clicked.getBlock().isReplaceable(world, pos) ? pos : pos.offset(facing);
        Block b = block.get();
        if(!player.canPlayerEdit(place, facing, stack) || !world.mayPlace(b, place, false, facing, player))
            return EnumActionResult.FAIL;
        if(world.isRemote)
            return EnumActionResult.SUCCESS;
        IBlockState state = b.getStateForPlacement(world, place, facing, hitX, hitY, hitZ, 0, player, hand);
        if(!world.setBlockState(place, state, 3))
            return EnumActionResult.FAIL;
        b.onBlockPlacedBy(world, place, state, player, stack);
        world.playSound(null, place, b.getSoundType(state, world, place, player).getPlaceSound(), net.minecraft.util.SoundCategory.BLOCKS, 1, 1);
        if(!player.capabilities.isCreativeMode)
            stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack batteryStack) {
        if(world.isRemote)
            return;
        ItemStack held = player.getHeldItemMainhand();
        if(held.isEmpty() || held == batteryStack || !held.hasCapability(CapabilityEnergy.ENERGY, null))
            return;
        var handler = held.getCapability(CapabilityEnergy.ENERGY, null);
        if(handler == null)
            return;
        int maxEnergyDrain = handler.getMaxEnergyStored() - handler.getEnergyStored();
        if(maxEnergyDrain < 1) return;
        int energyDrain = handler.receiveEnergy(maxEnergyDrain, true);
        if(energyDrain <= 0) return;
        float available = BatteryUtils.drawEnergy(player, energyDrain);
        if(available <= 0) return;
        handler.receiveEnergy((int) (available * energyDrain), false);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        float charge = (float) BatteryUtils.getCurrentCharge(stack) / BatteryUtils.getMaxCharge(stack);
        tooltip.add(TextFormatting.GRAY + Lang.translate("tooltip.charge.current").string());
        tooltip.add(TextFormatting.AQUA + " " + NumberFormats.formatConstant(charge * 100) + "%");
    }
}
