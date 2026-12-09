/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * Integrated-circuit boost (upstream ItemBoostUtils + BoostRecipe): a deployer puts an integrated circuit into the
 * electrobaton / electrozapper / portable drill / saw; the tool is then boosted for 30% of its durability in uses
 * (stronger effect, twice the battery draw).
 */
public final class ItemBoostUtils {
    private ItemBoostUtils() {}

    public static boolean isBoosted(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().getInteger("Boosted") > 0;
    }

    public static void setBoosted(ItemStack stack, boolean boosted) {
        if(boosted) {
            if(!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
            stack.getTagCompound().setInteger("Boosted", Math.max(1, (int) (stack.getMaxDamage() * 0.3f)));
        } else if(stack.hasTagCompound()) {
            stack.getTagCompound().removeTag("Boosted");
        }
    }

    /** one boosted use: true if the stack was boosted (the boost wears off after its uses) */
    public static boolean useBoost(ItemStack stack, EntityLivingBase entity) {
        if(!isBoosted(stack))
            return false;
        var tag = stack.getTagCompound();
        int left = tag.getInteger("Boosted") - 1;
        if(left <= 0) {
            tag.removeTag("Boosted");
            entity.renderBrokenItemStack(stack);
        } else {
            tag.setInteger("Boosted", left);
        }
        return true;
    }

    public static void addTooltip(ItemStack stack, List<String> tooltip) {
        if(isBoosted(stack))
            tooltip.add(TextFormatting.BLUE + "" + TextFormatting.ITALIC + Lang.translate("tooltip.boosted").string()
                    + TextFormatting.DARK_GRAY + " (" + stack.getTagCompound().getInteger("Boosted") + ")");
    }
}
