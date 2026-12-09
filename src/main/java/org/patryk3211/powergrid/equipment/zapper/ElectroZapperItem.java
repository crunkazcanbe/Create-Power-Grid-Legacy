/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.zapper;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.equipment.portablebattery.BatteryUtils;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Electro-Zapper: shoots an electric bolt (8 damage at full power, split over up to 3 nearby mobs and chaining to 2 more
 * above 60% power), 10 tick reload. Power comes from the worn Portable Battery; without one it still fires at half power
 * and wears the zapper (upstream rules).
 */
public class ElectroZapperItem extends Item {
    public static final int MAX_DAMAGE = 50;

    public ElectroZapperItem() {
        setMaxDamage(MAX_DAMAGE);
        setMaxStackSize(1);
    }

    public static int energyPerUse() {
        return ModdedConfigs.server().equipment.electroZapperEnergyPerShot.get();
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return BatteryUtils.barVisible(BatteryUtils.CLIENT_PLAYER.get(), stack, energyPerUse());
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return BatteryUtils.barFraction(BatteryUtils.CLIENT_PLAYER.get(), stack, energyPerUse());
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.NONE;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer user, EnumHand hand) {
        var stack = user.getHeldItem(hand);
        if(user.getCooldownTracker().hasCooldown(this))
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        if(world.isRemote)
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        boolean boosted = org.patryk3211.powergrid.equipment.ItemBoostUtils.useBoost(stack, user);
        float power = BatteryUtils.drawEnergy(user, energyPerUse() * (boosted ? 2 : 1));
        Vec3d look = user.getLookVec();
        // barrel: a bit right and down of the eye (upstream ShootableGadgetItemMethods.getGunBarrelVec(.25, -.15, 1))
        Vec3d right = new Vec3d(-look.z, 0, look.x).normalize().scale(hand == EnumHand.MAIN_HAND ? .25 : -.25);
        Vec3d barrel = user.getPositionEyes(1).add(look).add(right).add(0, -.15, 0);
        var projectile = new ZapProjectileEntity(world, user, barrel, look.normalize().scale(4), Math.max(power, 0.5f) * (boosted ? 2 : 1));
        world.spawnEntity(projectile);
        ModdedSoundEvents.ELECTROZAPPER_SHOOT.playAt(world, barrel, 1, 1, true);
        user.getCooldownTracker().setCooldown(this, 10);
        if(power == 0)
            stack.damageItem(1, user);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        org.patryk3211.powergrid.equipment.ItemBoostUtils.addTooltip(stack, tooltip);
        tooltip.add("");
        tooltip.add(TextFormatting.GRAY + Lang.translate("electrozapper.bolt").string() + ":");
        tooltip.add(TextFormatting.DARK_GREEN + " " + Lang.translate("electrozapper.bolt.damage", "8").string());
        tooltip.add(TextFormatting.DARK_GREEN + " " + Lang.translate("electrozapper.bolt.reload", "10").string());
    }
}
