/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 * Port: the server works out loudness and pitch from the coil current (same formulas) and sends them to clients as two
 * hidden properties; the client plays the looping annunciator sound from them.
 */
package com.feb.moregrid.component.buzzer;

import com.feb.moregrid.MoreGrid;
import com.feb.moregrid.util.MoreGridMath;
import com.google.common.collect.ImmutableCollection;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.OrientableComponent;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.FloatProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import javax.annotation.Nonnull;

/** A small 2x2 PCB sound emitter, 6 to 24 V. */
public final class BuzzerComponent extends OrientableComponent {
    public static final FloatProperty RATED_VOLTAGE = new FloatProperty(MoreGrid.MOD_ID, "buzzer_rated_voltage", 12.0F, 6.0F, 24.0F);
    public static final FloatProperty FREQUENCY = new FloatProperty(MoreGrid.MOD_ID, "buzzer_frequency", 830.0F, 400.0F, 1600.0F);
    public static final FloatProperty LEVEL = new FloatProperty(MoreGrid.MOD_ID, "buzzer_level", 0, 0, 1).hidden().cast();
    public static final FloatProperty PITCH = new FloatProperty(MoreGrid.MOD_ID, "buzzer_pitch", 1, 0.5f, 2).hidden().cast();

    public BuzzerComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(RATED_VOLTAGE);
        properties.add(FREQUENCY);
        properties.add(LEVEL);
        properties.add(PITCH);
        properties.add(power(2.0F));
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
        float voltage = placed.get(RATED_VOLTAGE);
        float resistance = voltage * voltage;
        ElectricWire wire = builder.connect(resistance, builder.terminalNode(0), builder.terminalNode(1));
        placed.add(wire);

        thermals.builder()
                .setThermalMass(0.01F)
                .setMaxPower(1.5F, 125.0F)
                .addHeatSource(wire);
    }

    @Override
    public boolean tick(@Nonnull PlacedComponent placed) {
        if (placed.isClient()) {
            BuzzerClientHandler.tickSound(placed);
            return true;
        }
        float level = getVolume(placed), pitch = getPitch(placed);
        float oldLevel = placed.get(LEVEL), oldPitch = placed.get(PITCH);
        if ((level == 0) != (oldLevel == 0) || Math.abs(level - oldLevel) > 0.03f || Math.abs(pitch - oldPitch) > 0.01f) {
            placed.set(LEVEL, level);
            placed.set(PITCH, pitch);
            placed.notifyClients(LEVEL);
            placed.notifyClients(PITCH);
        }
        return true;
    }

    public static float getVolume(PlacedComponent placed) {
        if (placed.wires.isEmpty()) return 0;
        ElectricWire wire = (ElectricWire) placed.wires.get(0);
        if (!wire.isConverged()) return 0;
        double current = Math.abs(wire.current());
        if (current < 0.02) return 0;
        float ratedVoltage = placed.get(RATED_VOLTAGE);
        double ratedCurrent = 2.0 / ratedVoltage;
        return (float) Math.min(current / ratedCurrent, 1.0);
    }

    public static float getPitch(PlacedComponent placed) {
        if (placed.wires.isEmpty()) return 1.0F;
        float freq = placed.get(FREQUENCY);
        float pitchMultiplier = freq / 830.0F;
        ElectricWire wire = (ElectricWire) placed.wires.get(0);
        double current = Math.abs(wire.current());
        return MoreGridMath.clamp((float) (pitchMultiplier * (0.9 + current * 0.1)), 0.5f, 2.0f);
    }
}
