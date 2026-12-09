/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.base;

import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.SmartKineticBlockEntity;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;

import javax.annotation.Nullable;
import java.util.List;

public abstract class ElectricKineticBlockEntity extends SmartKineticBlockEntity implements IElectricEntity {
    protected ElectricBehaviour electricBehaviour;
    @Nullable
    protected ThermalBehaviour thermalBehaviour;

    private float power;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        electricBehaviour = specifyElectricBehaviour();
        if(electricBehaviour != null) {
            behaviours.add(electricBehaviour);
        }

        thermalBehaviour = specifyThermalBehaviour();
        if(thermalBehaviour != null) {
            behaviours.add(thermalBehaviour);
        }
    }

    public ElectricBehaviour specifyElectricBehaviour() {
        return new ElectricBehaviour(this);
    }

    @Nullable
    public ThermalBehaviour specifyThermalBehaviour() {
        return null;
    }

    protected void applyPower(@Nullable AbstractElectricWire wire) {
        if(wire != null)
            power += wire.power();
        if(thermalBehaviour != null)
            thermalBehaviour.applyWirePower(wire);
    }

    /** power dissipated this tick (W), for the hum sound */
    public float getTickPower() {
        return power;
    }

    @Override
    public void tick() {
        behaviours();
        if(!world.isRemote || isVirtual())
            electricalTick();
        super.tick();
        power = 0;
    }

    public void electricalTick() {

    }

    public boolean isNoisy() {
        return true;
    }

    public ElectricBehaviour getElectricBehaviour() {
        behaviours();
        return electricBehaviour;
    }

    public void setUnsaved() {
        markDirty();
    }
}
