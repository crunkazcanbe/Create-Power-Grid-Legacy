package org.patryk3211.powergrid.commands;

import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.utility.Pair;

import java.util.Collection;

/** Upstream keeps the last convergence problems for its /powergrid debug command; the port logs them (when logs are on). */
public final class DebugCommand {
    private DebugCommand() {}
    public static void pushProblems(ElectricalNetwork network, double residual, Collection<Pair<AbstractElectricWire, Double>> wires) {
        if (ModdedConfigs.logsEnabled())
            PowerGrid.LOGGER.warn("Network {} did not converge (residual {}), worst wires {}", network, residual, wires);
    }
}
