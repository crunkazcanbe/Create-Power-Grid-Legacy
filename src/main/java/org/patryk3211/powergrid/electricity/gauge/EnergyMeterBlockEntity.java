/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import javax.annotation.Nullable;

/** Watt-hour meter: counts energy through series/shunt, 5 mechanical dials, comparator pulses per (k)Wh. */
public class EnergyMeterBlockEntity extends ElectricBlockEntity {
    private ElectricWire series;
    private ElectricWire shunt;

    public double lastEnergy;
    public double energy;

    private int lastRedstoneEnergy;
    private int redstoneTick;
    private int impulses;
    public boolean measurementPrecision;

    @Override
    public void electricalTick() {
        super.electricalTick();
        if(++redstoneTick >= 2) {
            if(this.impulses != 0) {
                // Guarantee that the comparator output is always a pulse
                this.impulses = 0;
                world.updateComparatorOutputLevel(pos, getBlockType());
            } else {
                int impulses = (int) energy - lastRedstoneEnergy;
                if (impulses < 0) impulses = 0;
                if (impulses > 15) impulses = 15;
                if (this.impulses != impulses) {
                    this.impulses = impulses;
                    world.updateComparatorOutputLevel(pos, getBlockType());
                }
                lastRedstoneEnergy = (int) energy;
            }
            redstoneTick = 0;
        }
        setUnsaved();
    }

    @Override
    public void tick() {
        if(series != null) {
            applyPower(series);
            lastEnergy = energy;
            energy += series.current() * shunt.potentialDifference() * 0.05 / (measurementPrecision ? 3_600 : 3_600_000);
            if(energy < 0) {
                lastEnergy += 100000;
                energy = 100000 + energy;
            }
            if(energy > 100000) {
                lastEnergy -= 100000;
                energy -= 100000;
            }
        }
        super.tick();
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    public int pulses() {
        return impulses;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(3);
        series = builder.connect(resistance("series"), builder.terminalNode(0), builder.terminalNode(1));
        shunt = builder.connect(resistance("shunt"), builder.terminalNode(0), builder.terminalNode(2));
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        lastEnergy = energy = tag.getDouble("Energy");
        measurementPrecision = tag.getBoolean("Wh");
        lastRedstoneEnergy = tag.getInteger("Redstone");
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setDouble("Energy", energy);
        tag.setBoolean("Wh", measurementPrecision);
        tag.setInteger("Redstone", lastRedstoneEnergy);
    }

    public double getEnergy() {
        return energy;
    }

    public void zero() {
        energy = 0;
        notifyUpdate();
    }

    public void setPrecise(boolean value) {
        measurementPrecision = value;
        notifyUpdate();
    }
}
