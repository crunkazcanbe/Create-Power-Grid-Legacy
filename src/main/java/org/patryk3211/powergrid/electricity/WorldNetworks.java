/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy): the per-world network manager. Keeps upstream's global
 * graph, sub-networks, island discovery and solver ticking; transmission-line merging is replaced by plain wires stored
 * as world data (WireConnection), each one an ElectricWire while both of its terminal blocks are loaded.
 */
package org.patryk3211.powergrid.electricity;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.config.CSolver;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.*;
import org.patryk3211.powergrid.electricity.sim.node.*;
import org.patryk3211.powergrid.electricity.wire.*;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.network.StatePacket;
import org.patryk3211.powergrid.network.WirePacket;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

public class WorldNetworks implements NetworkGraph.IGraphModifyHooks {
    public final World world;
    public final NetworkGraph globalGraph = new NetworkGraph();
    protected final PerformanceCounter perf;

    public final List<ElectricalNetwork> subnetworks = new ArrayList<>();
    public final Map<IWireEndpoint, OwnedFloatingNode> globalExternalNodes = new HashMap<>();
    /** every loaded electric behaviour (sync + lookups) */
    public final Set<ElectricBehaviour> behaviours = Collections.newSetFromMap(new IdentityHashMap<>());

    /** all wires of this world, by id */
    public final Map<Long, WireConnection> wires = new LinkedHashMap<>();
    protected final Map<IWireEndpoint, Set<WireConnection>> wiresByEndpoint = new HashMap<>();
    @Nullable protected final WireData data;

    protected final Set<ElectricalNetwork> islandDiscoveryQueue = new HashSet<>();
    private boolean runningDiscovery = false;
    private int syncTicks = 0;

    public WorldNetworks(World world, @Nullable WireData data) {
        this.world = world;
        this.data = data;
        this.globalGraph.hooks = this;
        this.perf = new PerformanceCounter(String.valueOf(world.provider.getDimension()));
        if(data != null) {
            for(var w : data.wires) indexWire(w);
        }
    }

    // ------------------------------------------------------------------ wires
    protected void indexWire(WireConnection w) {
        wires.put(w.id, w);
        wiresByEndpoint.computeIfAbsent(w.endpoint1, k -> new HashSet<>()).add(w);
        wiresByEndpoint.computeIfAbsent(w.endpoint2, k -> new HashSet<>()).add(w);
    }

    protected void unindexWire(WireConnection w) {
        wires.remove(w.id);
        var s1 = wiresByEndpoint.get(w.endpoint1);
        if(s1 != null) { s1.remove(w); if(s1.isEmpty()) wiresByEndpoint.remove(w.endpoint1); }
        var s2 = wiresByEndpoint.get(w.endpoint2);
        if(s2 != null) { s2.remove(w); if(s2.isEmpty()) wiresByEndpoint.remove(w.endpoint2); }
    }

    public Collection<WireConnection> wiresAt(IWireEndpoint endpoint) {
        var s = wiresByEndpoint.get(endpoint);
        return s == null ? Collections.emptyList() : s;
    }

    public boolean hasConnection(IWireEndpoint a, IWireEndpoint b) {
        for(var w : wiresAt(a)) if(w.connects(a, b)) return true;
        return false;
    }

    /** new wire (server): stored, synced to clients and activated */
    public WireConnection addWire(BlockWireEndpoint e1, BlockWireEndpoint e2, WireType type, int items, int color) {
        return addWire(e1, e2, type, items, color, null);
    }

    public WireConnection addWire(BlockWireEndpoint e1, BlockWireEndpoint e2, WireType type, int items, int color, @Nullable int[] pattern) {
        long id = data != null ? data.nextId++ : (long) (Math.random() * Long.MAX_VALUE);
        var w = new WireConnection(id, e1, e2, type, items, color);
        w.pattern = pattern;
        indexWire(w);
        if(data != null) { data.wires.add(w); data.markDirty(); }
        // sync first: activate() may take the wire straight down again (lost terminal) and its REMOVE packet must not
        // reach the client before the ADD (that left a ghost wire drawn until relog)
        if(!world.isRemote) PGNet.sendToDimension(WirePacket.add(w), world.provider.getDimension());
        activate(w);
        return w;
    }

    /** remove a wire (server); {@code drop} = drop its items at the middle of the wire */
    public void removeWire(WireConnection w, boolean drop) {
        deactivate(w);
        if(w.lit) setStringLightBlocks(w, false);
        unindexWire(w);
        if(data != null) { data.wires.remove(w); data.markDirty(); }
        if(!world.isRemote) {
            PGNet.sendToDimension(WirePacket.remove(w.id), world.provider.getDimension());
            if(drop) {
                Vec3d a = w.endpoint1.getExactPosition(world), b = w.endpoint2.getExactPosition(world);
                var item = WireItem.itemFor(w.type);
                if(item != null) {
                    int left = w.itemCount;
                    while(left > 0) {
                        int n = Math.min(left, 64);
                        left -= n;
                        var e = new EntityItem(world, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, new ItemStack(item, n));
                        e.setDefaultPickupDelay();
                        world.spawnEntity(e);
                    }
                }
            }
        }
    }

    /** make the ElectricWire for a stored wire if both ends are loaded */
    public void activate(WireConnection w) {
        if(w.wire != null || world.isRemote)
            return;
        // (cords plug into terminal-less cord devices - junctions, batteries, panels - so they never count as lost)
        if(!w.type.cord && (w.endpoint1.lostTerminal(world) || w.endpoint2.lostTerminal(world))) {
            removeWire(w, true);       // its items drop, so nothing is lost
            return;
        }
        if(!w.endpoint1.isValid(world) || !w.endpoint2.isValid(world))
            return;
        w.wire = makeSimpleWire(w.endpoint1, w.endpoint2, w.resistance());
        if(w.isStringLight()) {
            // upstream StringLightCordEntity#makeWire: every bulb ~576*8 ohm, half of the bulbs at each end of the cord
            float rpar = 576f * 8 / Math.max(w.itemCount, 1);
            var a1 = new BlockWireEndpoint(w.endpoint1.getPos(), 1);
            var b1 = new BlockWireEndpoint(w.endpoint2.getPos(), 1);
            if(a1.isValid(world) && b1.isValid(world)) {
                w.load1 = makeSimpleWire(w.endpoint1, a1, rpar * 2);
                w.load2 = makeSimpleWire(w.endpoint2, b1, rpar * 2);
            }
        }
    }

    public void deactivate(WireConnection w) {
        if(w.wire == null)
            return;
        var network = w.wire.getNetwork();
        w.wire.remove();
        w.wire = null;
        if(w.load1 != null) { w.load1.remove(); w.load1 = null; }
        if(w.load2 != null) { w.load2.remove(); w.load2 = null; }
        scheduleIslandDiscovery(network);
    }

    // ------------------------------------------------------------------ networks
    @Override
    public void lineConnected(org.patryk3211.powergrid.electricity.sim.special.TransmissionLine line) { }

    @Override
    public void lineDisconnected(org.patryk3211.powergrid.electricity.sim.special.TransmissionLine line) { }

    public void scheduleIslandDiscovery(@Nullable ElectricalNetwork network) {
        if(network != null && !runningDiscovery)
            islandDiscoveryQueue.add(network);
    }

    /** split a network into its connected parts (upstream runIslandDiscoveryFor, without transmission-line coupling) */
    private void runIslandDiscoveryFor(ElectricalNetwork network) {
        if(!subnetworks.contains(network))
            return;
        var visited = new HashSet<IElectricNode>();
        var islands = new ArrayList<Set<INetworkElement>>();

        var queue = new ArrayList<INode>(network.getNodes());
        queue.addAll(network.getLeafs());
        while(!queue.isEmpty()) {
            var node = queue.remove(0);
            if(!(node instanceof IElectricNode enode))
                continue;
            if(!visited.add(enode))
                continue;
            Set<INetworkElement> island = null;
            for(var other : islands) {
                if(other.contains(node)) { island = other; break; }
            }
            if(island == null) {
                island = new HashSet<>();
                islands.add(island);
            }
            island.add(enode);
            List<INetworkElement> touching = new ArrayList<>(globalGraph.getWires(enode));
            touching.addAll(globalGraph.getCouplings(enode));
            for(var element : touching) {
                Collection<IElectricNode> coupled = element instanceof AbstractElectricWire wire ? wire.coupledNodes()
                        : ((ICouplingNode) element).coupledNodes();
                for(var otherNode : coupled) {
                    if(otherNode == node)
                        continue;
                    island.add(otherNode);
                    queue.add(otherNode);
                    for(var otherIsland : islands) {
                        if(otherIsland == island)
                            continue;
                        if(otherIsland.contains(otherNode)) {
                            otherIsland.addAll(island);
                            islands.remove(island);
                            island = otherIsland;
                            break;
                        }
                    }
                }
                island.add(element);
            }
        }

        if(islands.size() <= 1)
            return;

        for(var island : islands) {
            var islandNetwork = newNetwork();
            islandNetwork.fromElements(island);
        }
        network.clear();
        subnetworks.remove(network);
        network.cleanup();
    }

    public void preTick() {
        runningDiscovery = true;
        for(var network : islandDiscoveryQueue) {
            runIslandDiscoveryFor(network);
        }
        islandDiscoveryQueue.clear();
        runningDiscovery = false;

        perf.start();
        int multiTick = ModdedConfigs.server().electricity.solver.multiTicks.get();
        var iter = subnetworks.iterator();
        while (iter.hasNext()) {
            var network = iter.next();
            if (network.isEmpty()) {
                iter.remove();
                network.cleanup();
                continue;
            }
            network.prepare(multiTick);
        }
        for(int i = 0; i < multiTick; ++i) {
            for(var network : subnetworks) {
                network.singleTick();
            }
        }
        perf.end();
    }

    public void postTick() {
        if(world.isRemote)
            return;
        tickWires();
        tickStringLights();
        // Synchronize state with clients (upstream: every 5 ticks, level of detail by distance)
        if(syncTicks % 5 == 0) {
            boolean useDoubles = ModdedConfigs.common().syncWithDoubles.get();
            for(var player : world.playerEntities) {
                if(!(player instanceof EntityPlayerMP mp))
                    continue;
                var packet = new StatePacket(useDoubles);
                for(var b : behaviours) {
                    var pos = b.getPos();
                    double d = Math.abs(pos.getX() - player.posX) + Math.abs(pos.getY() - player.posY) + Math.abs(pos.getZ() - player.posZ);
                    if(d > 160)
                        continue;
                    int lod = (int) (d / 16) + 1;
                    if((syncTicks / 5) % lod != 0)
                        continue;
                    if(!b.shouldSync())
                        continue;
                    packet.add(b);
                }
                for(var w : wires.values()) {
                    if(w.wire == null && w.temperature <= ThermalBehaviour.STANDARD_TEMPERATURE + 1)
                        continue;
                    var p = w.endpoint1.getPos();
                    double d = Math.abs(p.getX() - player.posX) + Math.abs(p.getZ() - player.posZ);
                    if(d < 128)
                        packet.addWire(w);
                }
                if(!packet.isEmpty())
                    PGNet.CHANNEL.sendTo(packet, mp);
            }
        }
        ++syncTicks;
    }

    /** string lights (upstream StringLightCordEntity#tick): filament temperature from the bulb power, glow, light blocks, burn-out */
    private void tickStringLights() {
        List<WireConnection> burned = null;
        for(var w : wires.values()) {
            if(!w.isStringLight()) continue;
            int bulbs = Math.max(w.itemCount, 1);
            float p = w.load1 == null || w.load2 == null ? 0 : (float) ((w.load1.power() + w.load2.power()) / bulbs);
            w.filament += (p - 3.5f / 1800 * w.filament) * 0.05f / 0.0005f;
            if(w.filament < 20) w.filament = 20;
            float x = Math.max(0, Math.min(1, (w.filament - 600f) / (1400f - 600f)));
            w.glow = x * x;
            if(w.filament > 1800) {
                if(burned == null) burned = new ArrayList<>();
                burned.add(w);
                continue;
            }
            if((world.getTotalWorldTime() + w.id) % 5 == 0) {
                if(w.glow > 0.75f && !w.lit) setStringLightBlocks(w, true);
                else if(w.glow <= 0.75f && w.lit) setStringLightBlocks(w, false);
            }
        }
        if(burned != null)
            for(var w : burned) {
                Vec3d a = w.endpoint1.getExactPosition(world);
                world.playSound(null, a.x, a.y, a.z, net.minecraft.init.SoundEvents.BLOCK_GLASS_BREAK, net.minecraft.util.SoundCategory.BLOCKS, 0.5f, 1.6f);
                PGNet.sendToDimension(WirePacket.burn(w.id), world.provider.getDimension());
                removeWire(w, false);
            }
    }

    /** the invisible light blocks along a lit string light (upstream setLightBlocks) */
    public void setStringLightBlocks(WireConnection w, boolean on) {
        w.lit = on;
        var block = org.patryk3211.powergrid.collections.PGRegistry.block("string_light_block");
        if(block == null) return;
        Vec3d a = w.endpoint1.getExactPosition(world), b = w.endpoint2.getExactPosition(world);
        Vec3d d = b.subtract(a);
        int count = (int) (d.length() / 0.9f) + 1;
        for(int i = 0; i < count; i++) {
            var p = new net.minecraft.util.math.BlockPos(a.add(d.scale((i + 1f) / count)).add(0, -0.4, 0));
            if(!world.isBlockLoaded(p, false)) continue;
            var cur = world.getBlockState(p).getBlock();
            if(on && cur == net.minecraft.init.Blocks.AIR) world.setBlockState(p, block.getDefaultState(), 3);
            else if(!on && cur == block) world.setBlockToAir(p);
        }
    }

    /** wire heating (upstream BaseWireEntity#temperatureUpdate): I^2 R in, dissipation out, burns when too hot */
    private void tickWires() {
        if(!ModdedConfigs.server().electricity.wireOverheating.get())
            return;
        List<WireConnection> burned = null;
        for(var w : wires.values()) {
            if(w.wire == null && w.temperature <= ThermalBehaviour.STANDARD_TEMPERATURE + 0.01f)
                continue;
            double I = w.current();
            float energy = (float) (I * I * w.resistance() / 20f);
            float ambient = ThermalBehaviour.getAmbientTemperature(world, w.endpoint1.getPos());
            float dissipation = w.type.dissipationFactor() * w.itemCount;
            energy -= dissipation * (w.temperature - ambient) / 20f;
            float mass = w.type.thermalMass * Math.max(1, w.itemCount);
            w.temperature += energy / mass;
            if(w.temperature < ambient && energy <= 0) w.temperature = ambient;
            float overheat = 175f;
            if(w.temperature > overheat && energy > 0) {
                if(++w.overheatTicks >= ThermalBehaviour.OVERHEAT_TICKS) {
                    if(burned == null) burned = new ArrayList<>();
                    burned.add(w);
                }
            } else if(energy <= 0) {
                w.overheatTicks = 0;
                if(w.temperature > overheat + 10) w.temperature = overheat + 10;
            }
        }
        if(burned != null) {
            for(var w : burned) {
                PowerGrid.LOGGER.info("Wire {} burned (current {} A)", w, w.current());
                Vec3d a = w.endpoint1.getExactPosition(world);
                PGNet.sendToDimension(WirePacket.burn(w.id), world.provider.getDimension());
                world.playSound(null, a.x, a.y, a.z, net.minecraft.init.SoundEvents.BLOCK_FIRE_EXTINGUISH, net.minecraft.util.SoundCategory.BLOCKS, 0.6f, 1.2f);
                removeWire(w, false);
            }
        }
    }

    public ElectricalNetwork newNetwork() {
        var cSolver = ModdedConfigs.server().electricity.solver;
        var backend = cSolver.solverBackend.get();
        if(!backend.isSupported())
            backend = CSolver.SolverBackend.JAVA;
        var network = new GraphedElectricalNetwork(globalGraph, true, backend::create);
        network.maxIterations = hooks -> hooks
                ? cSolver.solverComplexMaxIterations.get()
                : cSolver.solverSimpleMaxIterations.get();
        var rA = cSolver.solverAbsolutePrecision.get();
        var rR = cSolver.solverRelativePrecision.get();
        var rM = cSolver.solverAbsoluteMinimumPrecision.get();
        var sA = cSolver.solverMaxSearchAlpha.get();
        network.setPrecision(rA, rR, rM, sA);
        network.bjtSmoothAlpha = cSolver.bjtLimAlpha.getF();
        network.diodeSmoothAlpha = cSolver.diodeLimAlpha.getF();
        network.triodeLimCathode = cSolver.triodeLimCathode.getF();
        network.triodeLimAnode = cSolver.triodeLimAnode.getF();
        network.triodeLimGrid = cSolver.triodeLimGrid.getF();
        subnetworks.add(network);
        return network;
    }

    public void add(IWireEndpoint endpoint) {
        var node = endpoint.getNode(world);
        if(node == null)
            return;
        globalGraph.addNode(node);
        globalExternalNodes.put(endpoint, node);
    }

    public int connectionCount(IWireEndpoint endpoint) {
        var node = endpoint.getNode(world);
        return node == null ? 0 : globalGraph.connectionCount(node);
    }

    public void putInNetwork(@Nonnull IWireEndpoint endpoint) {
        var node = endpoint.getNode(world);
        if(node == null)
            return;
        add(endpoint);
        if(node.getNetwork() == null)
            endpoint.joinNetwork(world, newNetwork());
    }

    @Nullable
    public ElectricalNetwork prepareForConnection(IWireEndpoint endpoint1, IWireEndpoint endpoint2) {
        var node1 = endpoint1.getNode(world);
        var node2 = endpoint2.getNode(world);

        if(node1 == node2)
            return null;
        if(node1 == null || node2 == null)
            return null;

        add(endpoint1);
        add(endpoint2);

        var net1 = node1.getNetwork();
        var net2 = node2.getNetwork();

        // Put both nodes into the same network.
        ElectricalNetwork network;
        if(net1 == null && net2 == null) {
            network = newNetwork();
            endpoint1.joinNetwork(world, network);
            endpoint2.joinNetwork(world, network);
        } else if(net1 == null) {
            network = net2;
            endpoint1.joinNetwork(world, network);
        } else if(net2 == null) {
            network = net1;
            endpoint2.joinNetwork(world, network);
        } else if(net1 != net2) {
            if(net1.size() >= net2.size()) {
                network = net1;
                network.merge(net2);
            } else {
                network = net2;
                network.merge(net1);
            }
        } else {
            network = net1;
        }

        return network;
    }

    /** an ElectricWire between two endpoints whose nodes exist (upstream makeSimpleWire) */
    @Nullable
    public ElectricWire makeSimpleWire(IWireEndpoint endpoint1, IWireEndpoint endpoint2, float resistance) {
        var network = prepareForConnection(endpoint1, endpoint2);
        if(network == null)
            return null;

        var node1 = endpoint1.getNode(world);
        var node2 = endpoint2.getNode(world);

        var wire = new ElectricWire(resistance, node1, node2);
        network.addWire(wire);
        return wire;
    }

    /** a wire between an endpoint and a free node (device connectors, sockets) */
    @Nullable
    public ElectricWire makeSimpleWire(IWireEndpoint endpoint1, ElectricNode node2, float resistance) {
        var node1 = endpoint1.getNode(world);
        if(node1 == null || node1 == node2)
            return null;
        add(endpoint1);
        globalGraph.addNode(node2);
        var net1 = node1.getNetwork();
        var net2 = node2.getNetwork();
        ElectricalNetwork network;
        if(net1 == null && net2 == null) {
            network = newNetwork();
            endpoint1.joinNetwork(world, network);
            network.addNode(node2);
        } else if(net1 == null) {
            network = net2;
            endpoint1.joinNetwork(world, network);
        } else if(net2 == null) {
            network = net1;
            network.addNode(node2);
        } else if(net1 != net2) {
            network = net1;
            network.merge(net2);
        } else {
            network = net1;
        }
        var wire = new ElectricWire(resistance, node1, node2);
        network.addWire(wire);
        return wire;
    }

    // ------------------------------------------------------------------ node holders (electric block entities)
    /** wires on a node's own endpoint plus the alias endpoints its device declares (multi-block parts, connectors) */
    public Collection<WireConnection> wiresOf(ElectricBehaviour behaviour, int index, OwnedFloatingNode node) {
        var own = wiresAt(node.endpoint);
        if(!(behaviour.element() instanceof org.patryk3211.powergrid.electricity.base.IEndpointAliases aliases))
            return own;
        var all = new ArrayList<WireConnection>(own);
        for(var e : aliases.aliasEndpoints(index))
            for(var w : wiresAt(e)) if(!all.contains(w)) all.add(w);
        return all;
    }

    public void nodeHolderAdded(ElectricBehaviour behaviour) {
        behaviours.add(behaviour);
        for(OwnedFloatingNode node : behaviour.getExternalNodes()) {
            var old = globalExternalNodes.put(node.endpoint, node);
            if(old != null && old != node) {
                // stale node of the same endpoint (block re-created): drop it
                for(var w : wiresAt(node.endpoint)) deactivate(w);
                scheduleIslandDiscovery(old.getNetwork());
                old.remove();
            }
        }
        if(world.isRemote)
            return;
        var nodes = behaviour.getExternalNodes();
        for(int i = 0; i < nodes.size(); i++) {
            for(var w : new ArrayList<>(wiresOf(behaviour, i, nodes.get(i))))
                activate(w);
        }
    }

    public void nodeHolderUnloaded(ElectricBehaviour behaviour) {
        behaviours.remove(behaviour);
        var nodes = behaviour.getExternalNodes();
        for(int i = 0; i < nodes.size(); i++) {
            var node = nodes.get(i);
            for(var w : wiresOf(behaviour, i, node))
                deactivate(w);
            if(globalExternalNodes.get(node.endpoint) == node)
                globalExternalNodes.remove(node.endpoint);
            scheduleIslandDiscovery(node.getNetwork());
            node.remove();
            if(node.getNetwork() == null)
                globalGraph.removeNode(node);
        }
    }

    public void nodeHolderRemoved(ElectricBehaviour behaviour) {
        if(!world.isRemote) {
            var nodes = behaviour.getExternalNodes();
            for(int i = 0; i < nodes.size(); i++) {
                for(var w : new ArrayList<>(wiresOf(behaviour, i, nodes.get(i))))
                    removeWire(w, true);
            }
        }
        nodeHolderUnloaded(behaviour);
    }

    @Nullable
    public ElectricBehaviour behaviourAt(net.minecraft.util.math.BlockPos pos) {
        var te = world.isBlockLoaded(pos, false) ? world.getTileEntity(pos) : null;
        return org.patryk3211.powergrid.base.BlockEntityBehaviour.get(te, ElectricBehaviour.TYPE);
    }
}
