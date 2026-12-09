/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.battery;

import org.patryk3211.powergrid.collections.ModdedConfigs;

import java.util.function.Function;
import java.util.function.Supplier;

public class SimpleBatterySpec implements BatterySpec {
    public static final SimpleBatterySpec ACID_BATTERY = new SimpleBatterySpec(
            () -> ModdedConfigs.server().electricity.acidBatteryCapacity.getF() * 3600,
            () -> ModdedConfigs.server().electricity.acidBatteryCapacity.getF() * 3600 * ModdedConfigs.server().electricity.acidBatteryInitialCharge.getF(),
            e -> 1.2f * e + 11.5f,
            // This resistance makes the battery effectively dead after a deep discharge
            e -> Math.min(10000, (float) Math.exp(-21.18323 * e + 10.58157) + ModdedConfigs.server().electricity.acidBatteryFullChargeInternalResistance.getF())
    );

    private final Supplier<Float> maxCharge;
    private final Supplier<Float> initialCharge;
    private final Function<Float, Float> voltageFunction;
    private final Function<Float, Float> resistanceFunction;

    public SimpleBatterySpec(float maxCharge, float initialCharge, Function<Float, Float> voltageFunction, Function<Float, Float> resistanceFunction) {
        this(() -> maxCharge, () -> initialCharge, voltageFunction, resistanceFunction);
    }

    public SimpleBatterySpec(Supplier<Float> maxCharge, Supplier<Float> initialCharge, Function<Float, Float> voltageFunction, Function<Float, Float> resistanceFunction) {
        this.maxCharge = maxCharge;
        this.initialCharge = initialCharge;
        this.voltageFunction = voltageFunction;
        this.resistanceFunction = resistanceFunction;
    }

    @Override public float getMaxCharge() { return maxCharge.get(); }
    @Override public float getInitialCharge() { return initialCharge.get(); }
    @Override public float calculateVoltage(float chargeLevel) { return voltageFunction.apply(chargeLevel); }
    @Override public float calculateResistance(float chargeLevel) { return resistanceFunction.apply(chargeLevel); }
}
