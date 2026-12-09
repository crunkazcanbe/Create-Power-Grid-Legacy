/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.punchcard;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;

import javax.annotation.Nullable;
import java.util.List;

/** Punch card: 16 rows x 8 bits ("Data" byte array). Right-click to punch holes (edit screen). */
public class PunchCardItem extends Item {
    /** client hook: open the edit screen for the held card */
    public static java.util.function.Consumer<EnumHand> OPEN_SCREEN = h -> { };

    public PunchCardItem() {
        setMaxStackSize(16);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        var stack = player.getHeldItem(hand);
        if(!player.isSneaking() && hand == EnumHand.MAIN_HAND) {
            if(world.isRemote)
                OPEN_SCREEN.accept(hand);
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        return new ActionResult<>(EnumActionResult.PASS, stack);
    }

    public static byte[] data(ItemStack stack) {
        if(stack.hasTagCompound()) {
            var d = stack.getTagCompound().getByteArray("Data");
            if(d.length == 16) return d.clone();
        }
        return new byte[16];
    }

    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        if(!stack.hasTagCompound()) return;
        var d = data(stack);
        int holes = 0;
        for(byte b : d) holes += Integer.bitCount(b & 0xFF);
        tooltip.add(TextFormatting.GRAY + "" + holes + " holes");
        var author = stack.getTagCompound().getString("Author");
        if(!author.isEmpty())
            tooltip.add(TextFormatting.GRAY + net.minecraft.client.resources.I18n.format(PowerGrid.MOD_ID + ".gui.punch_card.author") + author);
    }
}
