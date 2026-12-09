/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.bell;

import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import javax.annotation.Nullable;

/** Rings while current flows (>= 0.25 A); louder and higher with more current. */
public class AlarmBellBlockEntity extends ElectricBlockEntity {
    private ElectricWire wire;
    public boolean hasSoundInstance = false;
    public float prevPitch, prevVolume;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void tick() {
        super.tick();
        if(world.isRemote && !isVirtual())
            org.patryk3211.powergrid.client.lights.AlarmBellSound.tickAudio(this);
    }

    @Override
    public void electricalTick() {
        applyPower(wire);
    }

    public float getVolume() {
        if(wire == null) return 0;
        double I = Math.abs(wire.current());
        if(I < 0.25)
            return 0;
        return (float) (I * 2.0);
    }

    public float getPitch() {
        if(wire == null) return 0.75f;
        double I = Math.abs(wire.current());
        if(I < 0.5)
            return 0.75f;
        return (float) Math.min(0.5 + I * 0.5, 1.25);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }
}
