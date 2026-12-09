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
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy): wires are world data (WireConnection) instead of
 * entities, so the connection bookkeeping lives in WorldNetworks; sync goes through StatePacket.
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.network.PacketBuffer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import org.patryk3211.powergrid.base.BehaviourType;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.*;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

public class ElectricBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<ElectricBehaviour> TYPE = new BehaviourType<>("electric");

    private final IElectricEntity element;

    // Order of these lists should be the same on server and client.
    private final List<INode> internalNodes = new ArrayList<>();
    private final List<OwnedFloatingNode> externalNodes = new ArrayList<>();
    private final List<AbstractElectricWire> internalWires = new ArrayList<>();

    private byte rebuildOnClient = 0;
    private boolean removed = false;
    private boolean paused = true;
    private boolean reducedSync = false;
    private boolean added = false;
    public int inhibitSyncCount = 0;

    @Nullable
    private SyncAppender syncAppender;

    public <T extends ISmartTile & IElectricEntity> ElectricBehaviour(T be) {
        this(be, true);
    }

    protected <T extends ISmartTile & IElectricEntity> ElectricBehaviour(T be, boolean buildCircuit) {
        super(be);
        this.element = be;
        if(buildCircuit) {
            var builder = new IElectricEntity.CircuitBuilder(getPos(), externalNodes, internalNodes, internalWires);
            element.buildCircuit(builder);
        }
    }

    public IElectricEntity element() {
        return element;
    }

    public void reducedSync() {
        reducedSync = true;
    }

    public void joinNetwork(@Nonnull ElectricalNetwork network, int externalIndex) {
        if(externalIndex < 0 || externalIndex >= externalNodes.size())
            return;
        var node = externalNodes.get(externalIndex);
        tracedAdd(network, node);
    }

    public void tracedAdd(ElectricalNetwork network, IElectricNode node) {
        addOrMerge(node, network);
        var list = new LinkedList<INode>();
        list.add(node);
        tracedAdd(list);
    }

    public void rebuildCircuit(boolean rebuildExternal) {
        var builder = new IElectricEntity.CircuitBuilder(getPos(), externalNodes, internalNodes, internalWires);
        var networkList = new ArrayList<ElectricalNetwork>();
        for(var n : externalNodes) networkList.add(n.getNetwork());
        var world = getWorld();
        if(rebuildExternal && world != null && added)
            GlobalElectricNetworks.nodeHolderUnloaded(this);
        builder.rebuildExternal(rebuildExternal);
        if(paused)
            builder.paused();
        builder.clear();
        element.buildCircuit(builder);
        if(!rebuildExternal) {
            // Make sure external (and internal) nodes are in the correct networks.
            for(int i = 0; i < networkList.size(); ++i) {
                if(networkList.get(i) == null)
                    continue;
                joinNetwork(networkList.get(i), i);
            }
        } else if(world != null && added) {
            GlobalElectricNetworks.nodeHolderAdded(this);
            if(!paused)
                tracedAdd(new LinkedList<>(externalNodes));
        }

        if(world != null && !world.isRemote)
            rebuildOnClient = rebuildExternal ? (byte) 2 : (byte) 1;
    }

    public List<INode> getInternalNodes() {
        return internalNodes;
    }

    public List<OwnedFloatingNode> getExternalNodes() {
        return externalNodes;
    }

    public List<AbstractElectricWire> getInternalWires() {
        return internalWires;
    }

    public void pause() {
        if(!paused) {
            paused = true;
            element.paused();
            internalWires.forEach(AbstractElectricWire::remove);
            // Remove nodes in reverse order.
            for(int i = internalNodes.size() - 1; i >= 0; --i) {
                var node = internalNodes.get(i);
                node.remove();
            }
        }
    }

    private static void addOrMerge(IElectricNode node, ElectricalNetwork network) {
        if(node.getNetwork() == network)
            return;
        if(node.getNetwork() == null) {
            network.addNode(node);
            return;
        }
        network.merge(node.getNetwork());
    }

    public void tracedAdd(List<INode> scanNodes) {
        if(paused)
            return;
        var handled = new HashSet<INetworkElement>();
        while(!scanNodes.isEmpty()) {
            var node = scanNodes.remove(0);
            var network = node.getNetwork();
            if(network == null)
                continue;
            handled.add(node);
            for(var wire : internalWires) {
                if(wire.coupledNodes().contains(node)) {
                    // Wire connects here
                    if(handled.add(wire)) {
                        wire.coupledNodes().forEach(other -> {
                            addOrMerge(other, network);
                            if(handled.add(other))
                                scanNodes.add(other);
                        });
                        network.addWire(wire);
                    }
                }
            }
            for(var inode : internalNodes) {
                if(!(inode instanceof ICouplingNode coupling))
                    continue;
                if(coupling.coupledNodes().contains(node)) {
                    if(handled.add(coupling)) {
                        coupling.coupledNodes().forEach(other -> {
                            addOrMerge(other, network);
                            if(handled.add(other))
                                scanNodes.add(other);
                        });
                        network.addNode(coupling);
                    }
                }
            }
        }
    }

    public void unpause() {
        if(paused) {
            paused = false;
            // External nodes weren't removed so they don't have to be added.
            if(hasInternals()) {
                tracedAdd(new LinkedList<>(externalNodes));
                element.unpaused();
            }
        }
    }

    @Override
    public void unload() {
        if(!removed && added) {
            pause();
            GlobalElectricNetworks.nodeHolderUnloaded(this);
            added = false;
        }
    }

    @Override
    public void remove() {
        if(removed)
            return;
        pause();
        if(added)
            GlobalElectricNetworks.nodeHolderRemoved(this);
        removed = true;
        added = false;
    }

    @Override
    public void initialize() {
        super.initialize();
        if(!added) {
            added = true;
            GlobalElectricNetworks.nodeHolderAdded(this);
        }
        unpause();
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Nullable
    public OwnedFloatingNode getTerminal(int index) {
        if(index < 0 || index >= externalNodes.size())
            return null;
        return externalNodes.get(index);
    }

    public boolean hasTerminal(int terminal) {
        return terminal >= 0 && terminal < externalNodes.size() && externalNodes.get(terminal) != null;
    }

    public boolean isAdded() {
        return added;
    }

    @Override
    public void read(NBTTagCompound nbt, boolean clientPacket) {
        super.read(nbt, clientPacket);
        if(clientPacket) {
            var level = nbt.getByte("Rebuild");
            if(level > 0)
                rebuildCircuit(level > 1);
            if(nbt.hasKey("Nodes")) {
                var list = nbt.getTagList("Nodes", Constants.NBT.TAG_FLOAT);
                int index = 0;
                for(var node : externalNodes) {
                    if(index < list.tagCount())
                        node.setStateValue(list.getFloatAt(index++) * 0.5f + node.getStateValue() * 0.5f);
                }
                for(var node : internalNodes) {
                    if(index < list.tagCount())
                        node.setStateValue(list.getFloatAt(index++) * 0.5f + node.getStateValue() * 0.5f);
                }
            }
        }
    }

    @Override
    public void write(NBTTagCompound nbt, boolean clientPacket) {
        super.write(nbt, clientPacket);
        if(clientPacket) {
            if(rebuildOnClient != 0) {
                nbt.setByte("Rebuild", rebuildOnClient);
                rebuildOnClient = 0;
            }
            var list = new NBTTagList();
            for(var node : externalNodes) {
                list.appendTag(new NBTTagFloat((float) node.getStateValue()));
            }
            for(var node : internalNodes) {
                list.appendTag(new NBTTagFloat((float) node.getStateValue()));
            }
            nbt.setTag("Nodes", list);
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(paused && !removed)
            unpause();
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean hasInternals() {
        return !internalNodes.isEmpty() || !internalWires.isEmpty();
    }

    public static void writeToBuffer(PacketBuffer buffer, double value, boolean useDoubles) {
        if(useDoubles) {
            buffer.writeDouble(value);
        } else {
            buffer.writeFloat((float) value);
        }
    }

    public static double readFromBuffer(PacketBuffer buffer, boolean useDoubles) {
        if(useDoubles) {
            return buffer.readDouble();
        } else {
            return buffer.readFloat();
        }
    }

    public void writeToSync(PacketBuffer buffer, boolean useDoubles) {
        var thermal = blockEntity.getBehaviour(ThermalBehaviour.TYPE);
        if(thermal != null) {
            buffer.writeFloat(thermal.getTemperature());
        }
        for (var node : externalNodes) {
            writeToBuffer(buffer, node.getStateValue(), useDoubles);
        }
        if(!reducedSync) {
            for (var node : internalNodes) {
                writeToBuffer(buffer, node.getStateValue(), useDoubles);
            }
            for (var wire : internalWires) {
                if (wire instanceof SwitchedWire switched)
                    buffer.writeBoolean(switched.getState());
            }
        }
        if(syncAppender != null)
            syncAppender.writeToSync(buffer);
    }

    public void readFromSync(PacketBuffer buffer, boolean useDoubles) {
        var thermal = blockEntity.getBehaviour(ThermalBehaviour.TYPE);
        if(thermal != null) {
            thermal.setTemperature(buffer.readFloat());
        }
        for (var node : externalNodes) {
            node.setStateValue(readFromBuffer(buffer, useDoubles));
        }
        if(!reducedSync) {
            for (var node : internalNodes) {
                node.setStateValue(readFromBuffer(buffer, useDoubles));
            }
            for (var wire : internalWires) {
                if (wire instanceof SwitchedWire switched)
                    switched.setState(buffer.readBoolean());
            }
        }
        if(syncAppender != null)
            syncAppender.readFromSync(buffer);
    }

    public boolean shouldSync() {
        if(inhibitSyncCount > 0) {
            --inhibitSyncCount;
            return false;
        }
        return true;
    }

    public void setSyncAppender(@Nullable SyncAppender syncAppender) {
        this.syncAppender = syncAppender;
    }

    @Override
    public String toString() {
        return String.format("ElectricBehaviour(be=%s)", blockEntity.describe());
    }

    public interface SyncAppender {
        void writeToSync(PacketBuffer buffer);
        void readFromSync(PacketBuffer buffer);
    }

    public static final class CompoundAppender implements SyncAppender {
        private final SyncAppender[] appenders;

        private CompoundAppender(SyncAppender[] appenders) {
            this.appenders = appenders;
        }

        public static CompoundAppender of(SyncAppender... appenders) {
            return new CompoundAppender(appenders);
        }

        @Override
        public void writeToSync(PacketBuffer buffer) {
            for(var a : appenders) {
                a.writeToSync(buffer);
            }
        }

        @Override
        public void readFromSync(PacketBuffer buffer) {
            for(var a : appenders) {
                a.readFromSync(buffer);
            }
        }
    }
}
