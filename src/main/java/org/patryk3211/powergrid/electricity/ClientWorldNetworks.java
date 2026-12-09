/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity;

import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.sim.DummyElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.wire.WireConnection;

/** Client side: no solving, one dummy network holding the values the server sends. */
public class ClientWorldNetworks extends WorldNetworks {
    private final DummyElectricalNetwork network = new DummyElectricalNetwork(globalGraph);

    public ClientWorldNetworks(World world) {
        super(world, null);
        perf.rename("ClientWorld");
        subnetworks.add(network);
    }

    @Override
    public ElectricalNetwork newNetwork() {
        return network;
    }

    @Override
    public void scheduleIslandDiscovery(ElectricalNetwork network) { }

    /** upstream: the client network reports converged once per tick so client-side readers (CRT, plotter, meters) work */
    @Override
    public void preTick() {
        network.singleTick();
    }

    @Override
    public void nodeHolderAdded(ElectricBehaviour behaviour) {
        super.nodeHolderAdded(behaviour);
        for(var node : behaviour.getExternalNodes()) {
            if(node.getNetwork() == null)
                behaviour.joinNetwork(network, behaviour.getExternalNodes().indexOf(node));
        }
    }

    public void clientAddWire(WireConnection w) {
        if(wires.containsKey(w.id))
            return;
        indexWire(w);
    }

    public void clientRemoveWire(long id) {
        var w = wires.get(id);
        if(w != null)
            unindexWire(w);
    }

    public void clientReset() {
        for(var w : new java.util.ArrayList<>(wires.values()))
            unindexWire(w);
    }
}
