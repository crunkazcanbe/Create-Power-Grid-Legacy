package org.patryk3211.powergrid.electricity.sim.special;

import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;

/**
 * 1.12 port: upstream merges chains of hanging-wire segments into one "transmission line" wire (and can split big grids
 * at long lines, an experimental option that is off by default). The port keeps every wire as its own ElectricWire, so
 * this type is never created; it stays only so the graph code compiles unchanged.
 */
public abstract class TransmissionLine extends ElectricWire {
    protected TransmissionLine(double resistance, IElectricNode node1, IElectricNode node2) {
        super(resistance, node1, node2);
    }
}
