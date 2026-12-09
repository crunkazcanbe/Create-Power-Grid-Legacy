/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.equipment.portablebattery;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import javax.annotation.Nullable;
import java.util.List;

/** Charging: a resistive load across the terminals while not full; volts x FE-per-volt are stored each tick. */
public class PortableBatteryBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    private int charge;
    private int maxCharge = -1;
    private SwitchedWire wire;
    private NBTTagCompound vanillaTag = new NBTTagCompound();

    private int maxCharge() {
        if(maxCharge < 0)
            maxCharge = BatteryUtils.getMaxCharge(0);
        return maxCharge;
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void electricalTick() {
        applyPower(wire);
        if(wire.getState()) {
            if(!world.isRemote) {
                int prevComparatorLevel = getComparatorOutput();
                var fePerTick = Math.abs(wire.potentialDifference()) * ModdedConfigs.server().electricity.forgeEnergyPerVolt.getF();
                int before = charge;
                charge = (int) Math.min(charge + fePerTick, maxCharge());
                markDirty();
                if(getComparatorOutput() != prevComparatorLevel) {
                    world.updateComparatorOutputLevel(pos, getBlockType());
                    sendData();
                }
                if(before < maxCharge() && charge >= maxCharge())
                    sendData();
            }
        }
        wire.setState(charge < maxCharge());
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = builder.connectSwitch(resistance(), builder.terminalNode(0), builder.terminalNode(1), charge < maxCharge());
    }

    private void playFilledEffect() {
        world.playSound(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, net.minecraft.init.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
                net.minecraft.util.SoundCategory.BLOCKS, 0.4f, 1, false);
        for(int i = 0; i < 360; i += 10) {
            double a = Math.toRadians(i);
            world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
                    Math.cos(a) * .25, 0.1, Math.sin(a) * .25);
        }
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        int prev = charge;
        charge = tag.getInteger("Charge");
        vanillaTag = tag.getCompoundTag("VanillaTag");
        if(prev != 0 && prev != charge && charge == maxCharge() && clientPacket && world != null)
            playFilledEffect();
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setInteger("Charge", charge);
        tag.setTag("VanillaTag", vanillaTag);
    }

    public void setCharge(int charge) {
        this.charge = charge;
        if(world != null && !world.isRemote)
            sendData();
    }

    public void setTags(NBTTagCompound vanillaTag) {
        this.vanillaTag = vanillaTag;
    }

    public NBTTagCompound getVanillaTag() {
        return vanillaTag.copy();
    }

    public int getCharge() {
        return charge;
    }

    public int getComparatorOutput() {
        return (int) ((float) charge / maxCharge() * 15);
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("tooltip.charge.current").forGoggles(tooltip);
        Lang.text(NumberFormats.formatConstant(100f * charge / maxCharge()) + "% (" + charge + " / " + maxCharge() + ")").style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        return true;
    }
}
