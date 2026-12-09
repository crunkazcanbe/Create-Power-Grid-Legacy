/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.battery;

public interface BatterySpec {
    float getInitialCharge();
    float getMaxCharge();
    float calculateResistance(float chargeLevel);
    float calculateVoltage(float chargeLevel);
}
