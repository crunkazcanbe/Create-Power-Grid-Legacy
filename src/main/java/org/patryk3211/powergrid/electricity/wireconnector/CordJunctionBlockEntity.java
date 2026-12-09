/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.wireconnector;

import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

public class CordJunctionBlockEntity extends ElectricBlockEntity {
    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
    }
}
