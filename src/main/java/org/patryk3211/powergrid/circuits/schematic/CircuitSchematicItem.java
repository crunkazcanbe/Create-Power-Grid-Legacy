/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.schematic;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import org.patryk3211.powergrid.circuits.CircuitItems;

import javax.annotation.Nullable;
import java.util.List;

/** a saved circuit design; creative + sneak + right-click turns it into a ready circuit board */
public class CircuitSchematicItem extends Item {
    public CircuitSchematicItem() {
        setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer user, EnumHand hand) {
        if(user.isCreative() && user.isSneaking()) {
            var block = new ItemStack(CircuitItems.CIRCUIT_BOARD, 1);
            block.setTagCompound(user.getHeldItem(hand).getTagCompound() == null ? null : user.getHeldItem(hand).getTagCompound().copy());
            block.clearCustomName();
            return new ActionResult<>(EnumActionResult.SUCCESS, block);
        }
        return super.onItemRightClick(world, user, hand);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag context) {
        tooltip.add(TextFormatting.DARK_PURPLE + "" + TextFormatting.ITALIC + I18n.translateToLocal(getTranslationKey() + ".tooltip.creative"));
    }
}
