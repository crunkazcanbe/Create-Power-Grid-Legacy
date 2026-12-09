/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.config.CSolver;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.wire.WireData;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

public class GlobalElectricNetworks {
    protected static final Map<World, WorldNetworks> worldNetworks = new WeakHashMap<>();

    public static void preTick(World world) {
        var networks = worldNetworks.get(world);
        if(networks == null)
            return;
        networks.preTick();
    }

    public static void postTick(World world) {
        var networks = worldNetworks.get(world);
        if(networks == null)
            return;
        networks.postTick();
    }

    public static void unloadWorld(World world) {
        worldNetworks.remove(world);
    }

    public static WorldNetworks getWorldNetworks(World world) {
        return worldNetworks.computeIfAbsent(world, key -> {
            if(key.isRemote || PowerGrid.isPonderWorld(key))
                return key.isRemote && !PowerGrid.isPonderWorld(key) ? new ClientWorldNetworks(key) : new WorldNetworks(key, null);
            WireData data = (WireData) key.getPerWorldStorage().getOrLoadData(WireData.class, WireData.NAME);
            if(data == null) {
                data = new WireData();
                key.getPerWorldStorage().setData(WireData.NAME, data);
            }
            return new WorldNetworks(key, data);
        });
    }

    @Nullable
    public static WorldNetworks getIfPresent(World world) {
        return worldNetworks.get(world);
    }

    public static void nodeHolderUnloaded(ElectricBehaviour behaviour) {
        getWorldNetworks(behaviour.getWorld()).nodeHolderUnloaded(behaviour);
    }

    public static void nodeHolderRemoved(ElectricBehaviour behaviour) {
        getWorldNetworks(behaviour.getWorld()).nodeHolderRemoved(behaviour);
    }

    public static void nodeHolderAdded(ElectricBehaviour behaviour) {
        getWorldNetworks(behaviour.getWorld()).nodeHolderAdded(behaviour);
    }

    public static void configsReloaded() {
        var cSolver = ModdedConfigs.server().electricity.solver;
        var backend = cSolver.solverBackend.get();
        var rA = cSolver.solverAbsolutePrecision.get();
        var rR = cSolver.solverRelativePrecision.get();
        var rM = cSolver.solverAbsoluteMinimumPrecision.get();
        var sA = cSolver.solverMaxSearchAlpha.get();
        if(!backend.isSupported()) {
            backend = CSolver.SolverBackend.JAVA;
        }
        final var selectedBackend = backend;
        for(var networks : worldNetworks.values()) {
            if(networks instanceof ClientWorldNetworks)
                continue;
            networks.subnetworks.forEach(network -> {
                network.switchBackend(selectedBackend);
                network.setPrecision(rA, rR, rM, sA);
                network.bjtSmoothAlpha = cSolver.bjtLimAlpha.getF();
                network.diodeSmoothAlpha = cSolver.diodeLimAlpha.getF();
                network.triodeLimCathode = cSolver.triodeLimCathode.getF();
                network.triodeLimAnode = cSolver.triodeLimAnode.getF();
                network.triodeLimGrid = cSolver.triodeLimGrid.getF();
            });
        }
    }

    public static boolean isServerWorld(World w) { return w instanceof WorldServer; }
}
