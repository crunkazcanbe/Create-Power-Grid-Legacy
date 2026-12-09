/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.resistor;

import net.minecraft.nbt.NBTTagCompound;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.SurfaceElectricBlock;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

public class ResistorBlockEntity extends ElectricBlockEntity {
    protected ResistorValueBehaviour value;
    protected ElectricWire wire;

    protected ResistorValueBehaviour makeScroll() {
        var v = new ResistorValueBehaviour(Lang.translateDirect("devices.resistor.resistance"), this, 1, 45);
        v.onFace((be, dir) -> {
            var s = getBlockState();
            return s == null || dir == s.getValue(SurfaceElectricBlock.FACING).getOpposite();
        });
        return v;
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        value = makeScroll();
        value.withResistanceCallback(R -> wire.setResistance(R));
        behaviours.add(value);
        wire.setResistance(value.getResistance());
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = builder.connect(0.1f, builder.terminalNode(0), builder.terminalNode(1));
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        wire.setResistance(value.getResistance());
    }

    @Override
    public void electricalTick() {
        applyPower(wire);
    }

    public void setValue(double value) {
        wire.setResistance(value);
    }

    public double getValue() {
        return wire.getResistance();
    }
}
