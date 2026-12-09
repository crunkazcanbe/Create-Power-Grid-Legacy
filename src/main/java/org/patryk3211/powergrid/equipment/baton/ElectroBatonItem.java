/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.baton;

import com.google.common.collect.Multimap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.PotionEffect;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.equipment.ZincToolMaterial;
import org.patryk3211.powergrid.equipment.portablebattery.BatteryUtils;
import org.patryk3211.powergrid.utility.Mth;

/** Electro-Baton: a zinc club that stuns (Slowness up to X) when the worn Portable Battery has enough charge. */
public class ElectroBatonItem extends ItemSword {
    public ElectroBatonItem() {
        super(ZincToolMaterial.INSTANCE);
        setMaxDamage(20);
    }

    public static int energyPerUse() {
        return ModdedConfigs.server().equipment.electroBatonEnergyPerUse.get();
    }

    @Override
    public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
        Multimap<String, AttributeModifier> m = super.getItemAttributeModifiers(slot);
        if(slot == EntityEquipmentSlot.MAINHAND) {
            m.removeAll(SharedMonsterAttributes.ATTACK_DAMAGE.getName());
            m.removeAll(SharedMonsterAttributes.ATTACK_SPEED.getName());
            // upstream: SwordItem(zinc, -1, -2.6) -> 1.5 - 1 + 1 (hand) damage, speed -2.6
            m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", 0.5, 0));
            m.put(SharedMonsterAttributes.ATTACK_SPEED.getName(), new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", -2.6, 0));
        }
        return m;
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
    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        if(attacker instanceof EntityPlayer player) {
            boolean boosted = org.patryk3211.powergrid.equipment.ItemBoostUtils.useBoost(stack, attacker);
            float power = BatteryUtils.drawEnergy(player, energyPerUse());
            if(power > 0.3f) {
                // Apply stun
                var health = target.getMaxHealth();
                var stunStrength = (int) Mth.clamp(Math.round((boosted ? 60 : 30) - health) * power, 0, 10);
                if(stunStrength > 0)
                    target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, boosted ? 120 : 60, stunStrength, false, false));
                target.knockBack(attacker, 0.5f, attacker.posX - target.posX, attacker.posZ - target.posZ);
            }
            return true;
        }
        stack.damageItem(1, attacker);
        return true;
    }

    @Override
    public void addInformation(net.minecraft.item.ItemStack stack, @javax.annotation.Nullable net.minecraft.world.World world, java.util.List<String> tooltip, net.minecraft.client.util.ITooltipFlag flag) {
        super.addInformation(stack, world, tooltip, flag);
        org.patryk3211.powergrid.equipment.ItemBoostUtils.addTooltip(stack, tooltip);
    }
}
