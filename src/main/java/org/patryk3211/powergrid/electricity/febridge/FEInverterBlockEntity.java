/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.febridge;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.sim.node.ProvidedVoltageSourceCoupling;
import org.patryk3211.powergrid.electricity.sim.special.CRSeriesWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;
import org.patryk3211.powergrid.utility.NumberFormats;

import javax.annotation.Nullable;
import java.util.List;

public class FEInverterBlockEntity extends ElectricBlockEntity implements Rotation4ElectricBlock.IRotation4Holder, IHaveGoggleInformation {
    private ProvidedVoltageSourceCoupling outputSource;
    private CRSeriesWire control;
    private float prevThrottling;
    private int rotation = 1;
    private final InverterFEStorage storage = new InverterFEStorage();

    private float rawThrottling() {
        return Mth.clamp((float) (control.capacitorVoltage() / ModdedConfigs.server().electricity.feInverterControlVoltage.get()), 0, 1);
    }

    protected float inputThrottling() {
        return Mth.clamp((rawThrottling() + prevThrottling) * 0.5f, 0, 1);
    }

    public static int energyBufferSize() {
        return ModdedConfigs.server().electricity.feInverterBufferSize.get();
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        prevThrottling = rawThrottling() * 0.5f + prevThrottling * 0.5f;
        double power = -outputSource.getCurrent() * outputSource.getVoltage();
        power -= outputSource.getCurrent() * outputSource.getCurrent() * outputSource.getResistance();
        markDirty();
        if(power < 0)
            return;
        int fe = (int) Math.ceil(ModdedConfigs.server().electricity.forgeEnergyPerWatt.getF() * power);
        storage.energy = Math.max(storage.energy - fe, 0);
    }

    protected float outputVoltage() {
        return (storage.energy / ModdedConfigs.server().electricity.forgeEnergyPerVolt.getF() * (1 - inputThrottling()));
    }

    protected float outputResistance() {
        float V = outputVoltage();
        float W = storage.energy / ModdedConfigs.server().electricity.forgeEnergyPerWatt.getF();
        float R = V * V / (2 * W);
        if(W <= 0 || R <= 0)
            return 1000;
        return R;
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setFloat("ControlVoltage", (float) control.capacitorVoltage());
        tag.setFloat("PrevThrottle", prevThrottling);
        tag.setInteger("Energy", storage.energy);
        tag.setInteger("Rotation", rotation);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        control.setVoltage(tag.getFloat("ControlVoltage"));
        prevThrottling = tag.getFloat("PrevThrottle");
        storage.energy = tag.getInteger("Energy");
        int r = tag.hasKey("Rotation") ? tag.getInteger("Rotation") : 1;
        if(r != rotation && clientPacket && world != null) {
            rotation = r;
            world.markBlockRangeForRenderUpdate(pos, pos);
        }
        rotation = r;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(3);
        outputSource = new ProvidedVoltageSourceCoupling(builder.terminalNode(0), builder.terminalNode(1), 1);
        outputSource.setVoltageProvider(this::outputVoltage);
        outputSource.setResistanceProvider(this::outputResistance);
        builder.add(outputSource);
        control = new CRSeriesWire(
                ModdedConfigs.server().electricity.feInverterControlCapacitance.get(),
                10000, builder.terminalNode(2), builder.terminalNode(1));
        builder.connect(100000, builder.terminalNode(2), builder.terminalNode(1));
        builder.add(control);
    }

    @Override public int getRotation4() { return rotation; }

    @Override
    public void setRotation4(int rotation) {
        this.rotation = rotation;
        markDirty();
        sendData();
    }

    /** FE goes in on the face the inverter is mounted on (upstream: side == FACING) */
    private boolean isInputSide(@Nullable EnumFacing side) {
        var s = getBlockState();
        return side == null || s != null && s.getValue(Rotation4ElectricBlock.FACING) == side;
    }

    @Override
    public boolean hasCapability(Capability<?> cap, @Nullable EnumFacing side) {
        if(cap == CapabilityEnergy.ENERGY && isInputSide(side))
            return true;
        return super.hasCapability(cap, side);
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> cap, @Nullable EnumFacing side) {
        if(cap == CapabilityEnergy.ENERGY && isInputSide(side))
            return CapabilityEnergy.ENERGY.cast(storage);
        return super.getCapability(cap, side);
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.fe_inverter.info_header").forGoggles(tooltip);
        Lang.text(storage.energy + " / " + energyBufferSize() + " FE").style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(outputSource.getVoltage()) + " V").style(TextFormatting.BLUE).forGoggles(tooltip, 1);
        return true;
    }

    public class InverterFEStorage implements IEnergyStorage {
        public int energy;

        @Override
        public int receiveEnergy(int energy, boolean simulate) {
            int emptySpace = energyBufferSize() - this.energy;
            int received = Math.max(0, Math.min(energy, emptySpace));
            if(!simulate) {
                this.energy += received;
                markDirty();
            }
            return received;
        }

        @Override public int extractEnergy(int energy, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return energy; }
        @Override public int getMaxEnergyStored() { return energyBufferSize(); }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    }
}
