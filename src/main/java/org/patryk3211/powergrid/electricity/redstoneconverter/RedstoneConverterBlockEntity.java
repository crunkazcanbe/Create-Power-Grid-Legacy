/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.redstoneconverter;

import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;

public class RedstoneConverterBlockEntity extends ElectricBlockEntity implements Rotation4ElectricBlock.IRotation4Holder {
    private ElectricWire inverting, nonInverting;
    private int rotation;

    public Float signalOverride = null;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override public int getRotation4() { return rotation; }

    @Override
    public void setRotation4(int rotation) {
        this.rotation = rotation & 3;
        markDirty();
        sendData();
        if(world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    public void electricalTick() {
        applyPower(inverting);
        applyPower(nonInverting);
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof RedstoneConverterBlock))
            return;
        var facing = state.getValue(RedstoneConverterBlock.FACING);
        var p = pos.offset(facing);
        float signal;
        if(signalOverride != null) {
            signal = signalOverride;
        } else {
            signal = RedstoneConverterRegistry.get(world, world.getBlockState(p), p, facing.getOpposite());
        }
        if(!Float.isFinite(signal))
            signal = 0;
        signal = Mth.clamp(signal, 0, 1);
        if(signalOverride == null) {
            float signal2 = world.getStrongPower(pos) / 15.0f;
            signal = Math.max(signal, signal2);
        }
        if(signal > 1 / 30f && !state.getValue(RedstoneConverterBlock.POWERED)) {
            world.setBlockState(pos, state.withProperty(RedstoneConverterBlock.POWERED, true), 3);
        } else if(signal < 1 / 30f && state.getValue(RedstoneConverterBlock.POWERED)) {
            world.setBlockState(pos, state.withProperty(RedstoneConverterBlock.POWERED, false), 3);
        }
        updateResistance(signal);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(3);
        nonInverting = builder.connect(resistance("min"), builder.terminalNode(0), builder.terminalNode(2));
        inverting = builder.connect(resistance("max"), builder.terminalNode(2), builder.terminalNode(1));
    }

    public void updateResistance(float strength) {
        float min = resistance("min"), max = resistance("max");
        nonInverting.setResistance(min * strength + max * (1 - strength));
        inverting.setResistance(min * (1 - strength) + max * strength);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        int old = rotation;
        rotation = tag.getInteger("Rotation") & 3;
        if(clientPacket && old != rotation && world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
        if(tag.hasKey("SignalOverride")) {
            signalOverride = tag.getFloat("SignalOverride");
        } else {
            signalOverride = null;
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setInteger("Rotation", rotation);
        if(signalOverride != null) {
            tag.setFloat("SignalOverride", signalOverride);
        }
    }
}
