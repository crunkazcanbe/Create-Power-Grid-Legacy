/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.battery;

import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;

import javax.annotation.Nullable;

public class PotatoBatteryBlockEntity extends BatteryBlockEntity {
    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        var b = ThermalBehaviour.simple(this, 0.2f, 0.01f, 100f);
        if(b != null)
            b.behaviourFlags(ThermalBehaviour.OVERHEAT_PARTICLES);
        return b;
    }

    @Override
    public float calculatePower() {
        // No recharging
        return Math.max(super.calculatePower(), 0);
    }

    @Override
    public void electricalTick() {
        var state = getBlockState();
        if(state == null || sourceCoupling == null)
            return;
        if(state.getValue(PotatoBatteryBlock.BAKED)) {
            sourceCoupling.setVoltage(0);
            sourceCoupling.setResistance(1e+6f);
            energy = 0;
            return;
        } else {
            super.electricalTick();
        }
        if(thermalBehaviour != null && thermalBehaviour.isOverheated() && !world.isRemote) {
            thermalBehaviour.setTemperature(150);
            world.setBlockState(pos, state.withProperty(PotatoBatteryBlock.BAKED, true), 3);
            notifyUpdate();
        }
    }

    @Override
    public boolean dropsCharge() {
        return false;
    }
}
