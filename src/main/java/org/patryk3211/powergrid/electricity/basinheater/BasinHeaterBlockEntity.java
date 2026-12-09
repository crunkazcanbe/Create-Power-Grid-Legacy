/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.basinheater;

import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import javax.annotation.Nullable;

public class BasinHeaterBlockEntity extends ElectricBlockEntity {
    /** upstream ElectricMotorBlockEntity.CONVERSION_CONSTANT */
    public static final float CONVERSION_CONSTANT = (float) (60 * Math.PI / 2);
    private ElectricWire coil;

    public void setState(BasinHeaterBlock.HeatLevel newState) {
        var s = world.getBlockState(pos);
        if(s.getBlock() instanceof BasinHeaterBlock && s.getValue(BasinHeaterBlock.HEAT_LEVEL) != newState)
            world.setBlockState(pos, s.withProperty(BasinHeaterBlock.HEAT_LEVEL, newState), 3);
    }

    public static float power() {
        // 16384 SU is what the heater outputs if it's used to power a steam engine
        return 256 * 64 * ModdedConfigs.server().kinetics.torqueForStress.getF() / CONVERSION_CONSTANT;
    }

    public static float minPower() {
        float factor = power() / (600 - ThermalBehaviour.STANDARD_TEMPERATURE);
        return factor * (300 - ThermalBehaviour.STANDARD_TEMPERATURE);
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        float factor = power() / (600 - ThermalBehaviour.STANDARD_TEMPERATURE);
        return ThermalBehaviour.always(this, 2.0f, factor, 1600);
    }

    @Override
    public void electricalTick() {
        applyPower(coil);
        if(thermalBehaviour == null)
            return;
        var T = thermalBehaviour.getTemperature();
        if(T < 300) {
            setState(BasinHeaterBlock.HeatLevel.NONE);
        } else if(T < 600) {
            setState(BasinHeaterBlock.HeatLevel.FADING);
        } else if(T < 1200) {
            setState(BasinHeaterBlock.HeatLevel.KINDLED);
        } else {
            setState(BasinHeaterBlock.HeatLevel.SEETHING);
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        coil = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }
}
