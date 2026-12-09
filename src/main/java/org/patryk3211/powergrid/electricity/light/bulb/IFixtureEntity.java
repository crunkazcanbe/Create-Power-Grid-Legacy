package org.patryk3211.powergrid.electricity.light.bulb;

import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

/** Copyright 2025 patryk3211 - Apache 2.0. Modified 2026 for 1.12.2. */
public interface IFixtureEntity {
    SwitchedWire getFilament();

    void setPowerLevel(int bulbPower);
    int getPowerLevel();
}
