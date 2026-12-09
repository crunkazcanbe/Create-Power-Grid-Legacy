/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.util.math.BlockPos;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * An electric behaviour that hands its terminals to the behaviour of another block (the "main" one: the first commutator
 * of a rotor assembly, the owner winding of a winding group). While {@code target} points at another loaded block this
 * one has no nodes of its own; wires attached to this block's terminals end on the main block's nodes. When the target
 * is empty / itself it acts as a normal behaviour with its own circuit.
 *
 * 1.12 port: wires are world data, so instead of inheriting wire entities the proxy (re)activates the wires stored at
 * its own endpoints, and call {@link #targetChanged()} when the main block changes.
 */
public class ProxyElectricBehaviour extends ElectricBehaviour {
    protected final Supplier<BlockPos> behaviourPosition;
    private boolean fetching = false;
    private boolean actingNormal = false;
    private boolean initialized = false;
    private boolean forceOwn = false;

    public <T extends ISmartTile & IElectricEntity> ProxyElectricBehaviour(T be, Supplier<BlockPos> behaviourPosition) {
        super(be, true);
        this.behaviourPosition = behaviourPosition;
    }

    public Optional<ElectricBehaviour> getMainBehaviour() {
        var pos = behaviourPosition.get();
        if(pos == null || getWorld() == null || getPos().equals(pos) || !getWorld().isBlockLoaded(pos, false))
            return Optional.empty();
        var b = get(getWorld(), pos, TYPE);
        return b == this ? Optional.empty() : Optional.ofNullable(b);
    }

    public boolean isProxying() {
        return behaviourPosition.get() != null && !getPos().equals(behaviourPosition.get());
    }

    @Override
    public void joinNetwork(@Nonnull ElectricalNetwork network, int externalIndex) {
        var main = getMainBehaviour();
        if(main.isPresent()) main.get().joinNetwork(network, externalIndex);
        else if(!isProxying()) super.joinNetwork(network, externalIndex);
    }

    @Nullable
    @Override
    public OwnedFloatingNode getTerminal(int index) {
        if(isProxying())
            return getMainBehaviour().map(b -> b.getTerminal(index)).orElse(null);
        return super.getTerminal(index);
    }

    @Override
    public boolean hasTerminal(int terminal) {
        if(isProxying())
            return getMainBehaviour().map(b -> b.hasTerminal(terminal)).orElse(false);
        return super.hasTerminal(terminal);
    }

    @Override
    public List<OwnedFloatingNode> getExternalNodes() {
        if(forceOwn)
            return super.getExternalNodes();
        if(fetching || !isProxying())
            return isProxying() ? Collections.emptyList() : super.getExternalNodes();
        fetching = true;
        var result = getMainBehaviour().map(ElectricBehaviour::getExternalNodes).orElse(Collections.emptyList());
        fetching = false;
        return result;
    }

    /** own circuit nodes, independent of proxying */
    public List<OwnedFloatingNode> ownExternalNodes() {
        return super.getExternalNodes();
    }

    private List<BlockWireEndpoint> ownEndpoints() {
        List<BlockWireEndpoint> l = new ArrayList<>();
        int n = Math.max(super.getExternalNodes().size(), 2);
        for(int i = 0; i < n; i++) l.add(new BlockWireEndpoint(getPos(), i));
        return l;
    }

    /** wires stored at this block's own endpoints: make them while the main block is there */
    public void refreshEndpoints() {
        if(getWorld() == null || getWorld().isRemote)
            return;
        var nets = GlobalElectricNetworks.getWorldNetworks(getWorld());
        for(var e : ownEndpoints())
            for(var w : new ArrayList<>(nets.wiresAt(e))) {
                if(w.wire != null && (w.wire.getNode1() == null || w.wire.getNode1().getNetwork() == null || w.wire.getNode2() == null || w.wire.getNode2().getNetwork() == null))
                    nets.deactivate(w);
                nets.activate(w);
            }
    }

    private void dropOwnWires() {
        if(getWorld() == null || getWorld().isRemote)
            return;
        var nets = GlobalElectricNetworks.getWorldNetworks(getWorld());
        for(var e : ownEndpoints())
            for(var w : new ArrayList<>(nets.wiresAt(e))) nets.deactivate(w);
    }

    @Override
    public void initialize() {
        initialized = true;
        if(isProxying()) {
            actingNormal = false;
            refreshEndpoints();
        } else {
            actingNormal = true;
            super.initialize();
        }
    }

    /** call after the main block of this proxy changed (or it became / stopped being the main one) */
    public void targetChanged() {
        if(!initialized || getWorld() == null)
            return;
        boolean proxy = isProxying();
        if(actingNormal && proxy) {
            forceOwn = true;
            super.unload();
            forceOwn = false;
            actingNormal = false;
        }
        dropOwnWires();
        if(!proxy && !actingNormal) {
            actingNormal = true;
            super.initialize();
        }
        refreshEndpoints();
    }

    @Override
    public void lazyTick() {
        if(actingNormal) super.lazyTick();
        else refreshEndpoints();
    }

    @Override
    public void unload() {
        if(actingNormal) { forceOwn = true; super.unload(); forceOwn = false; }
        else dropOwnWires();
    }

    @Override
    public void remove() {
        if(actingNormal) {
            forceOwn = true;
            super.remove();
            forceOwn = false;
            return;
        }
        if(getWorld() != null && !getWorld().isRemote) {
            var nets = GlobalElectricNetworks.getWorldNetworks(getWorld());
            for(var e : ownEndpoints())
                for(var w : new ArrayList<>(nets.wiresAt(e))) nets.removeWire(w, true);
        }
    }
}
