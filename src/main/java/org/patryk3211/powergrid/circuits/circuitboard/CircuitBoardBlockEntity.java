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
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy).
 */
package org.patryk3211.powergrid.circuits.circuitboard;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.circuits.CircuitUtil;
import org.patryk3211.powergrid.circuits.components.Component;
import org.patryk3211.powergrid.circuits.components.IComponentGoggleInformation;
import org.patryk3211.powergrid.circuits.components.IInteractableComponent;
import org.patryk3211.powergrid.circuits.components.ViaComponent;
import org.patryk3211.powergrid.circuits.components.properties.Orientation;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.ISchematicHolder;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.*;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Stream;

import static org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock.HORIZONTAL_FACING;
import static org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock.ROTATION;
import static org.patryk3211.powergrid.circuits.components.ViaComponent.EDGE_CONNECTIONS;
import static org.patryk3211.powergrid.circuits.components.ViaComponent.VERTICAL_PASSTHROUGH;

public class CircuitBoardBlockEntity extends ElectricBlockEntity implements IElectric, IHaveGoggleInformation, ISchematicHolder, ElectricBehaviour.SyncAppender {
    private CircuitSchematic schematic = new CircuitSchematic();
    private BakedCircuit baked;
    private final Map<Class<?>, Collection<PlacedComponent>> componentCache = new HashMap<>();
    private final Map<CircuitBoardBlockEntity, List<ElectricWire>> edgeViadWires = new HashMap<>();
    private final Map<CircuitBoardBlockEntity, List<ElectricWire>> backViadWires = new HashMap<>();

    private final Map<Object, Float> coolingAir = new HashMap<>();
    private final Map<Object, java.util.function.BooleanSupplier> coolingAlive = new HashMap<>();
    public float totalCoolingFactorMultiplier = 1.0f;

    /** client: the static board quads, rebuilt when the schematic / damage changes (upstream CircuitBoardModelQuads) */
    @Nullable
    public Object quads;

    private VoxelShape shapeCache = null;
    private int angleXCache = 0;
    private int angleYCache = 0;
    private int terminalCountCache = 0;
    private int interactableCountCache = 0;

    private IBlockState state() {
        var s = getBlockState();
        return s == null ? world.getBlockState(pos) : s;
    }

    /**
     * Get the shape of this circuit board (cached while the orientation and the shaped components stay the same).
     */
    public VoxelShape getShape(IBlockState state, VoxelShape baseShape) {
        int x = CircuitBoardBlock.getAngleX(state);
        int y = CircuitBoardBlock.getAngleY(state);
        VoxelShape newShape = baseShape;

        int terminalCount = terminalCount();
        int interactableCount = getComponents(IInteractableComponent.class).size();

        if (shapeCache == null || angleXCache != x || angleYCache != y ||
                terminalCountCache != terminalCount || interactableCountCache != interactableCount) {
            for (int i = 0; i < terminalCount; i++) {
                var terminal = terminal(state, i);
                if(terminal instanceof TerminalBoundingBox tbb)
                    newShape = tbb.getShape().or(newShape);
            }
            for (var placed : getComponents(IInteractableComponent.class)) {
                var dynamic = (IInteractableComponent) placed.component;
                newShape = CircuitBoardBlock.rotate(dynamic.getShape(placed), x, y).or(newShape);
            }
            shapeCache = newShape;
            angleXCache = x;
            angleYCache = y;
            terminalCountCache = terminalCount;
            interactableCountCache = interactableCount;
        } else {
            newShape = shapeCache;
        }
        return newShape;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        electricBehaviour.setSyncAppender(this);
    }

    @Override
    public void setSchematic(CircuitSchematic schematic) {
        if(world.isRemote)
            return;
        if(schematic == null) {
            world.destroyBlock(pos, false);
            return;
        }
        this.schematic = new CircuitSchematic(schematic);
        bakeCircuit();
        notifyUpdate();
    }

    public void setAdditionalData(NBTTagCompound tag) {
        if(baked == null)
            return;
        baked.read(tag, false);
        if(!world.isRemote)
            notifyUpdate();
    }

    @Nullable
    private FloatingNode getViaAt(EnumFacing sideIn, int edgePosition, Orientation edgeOut) {
        if(baked == null)
            return null;
        var orientation = CircuitBoardBlock.getOrientation(state(), sideIn);
        if(orientation == null)
            return null;
        if(((edgeOut.isX() && orientation.isX()) || (edgeOut.isY() && orientation.isY())) == (edgeOut.positive() == orientation.positive())) {
            edgePosition = 15 - edgePosition;
        }
        for(var placed : getComponents(ViaComponent.class)) {
            if (!placed.get(EDGE_CONNECTIONS))
                continue;
            var match = switch(orientation) {
                case UP -> placed.x == edgePosition && placed.y == 0;
                case DOWN -> placed.x == edgePosition && placed.y == 15;
                case LEFT -> placed.x == 0 && placed.y == edgePosition;
                case RIGHT -> placed.x == 15 && placed.y == edgePosition;
            };
            if(match)
                return baked.getNode(new CircuitSchematic.Node(placed, 0));
        }
        return null;
    }

    private FloatingNode getHeaderAt(int[] position) {
        if (baked == null)
            return null;
        for(var placed : getComponents(ViaComponent.class)) {
            if(!placed.get(VERTICAL_PASSTHROUGH))
                continue;
            if(placed.x == position[0] && placed.y == position[1])
                return baked.getNode(new CircuitSchematic.Node(placed, 0));
        }
        return null;
    }

    private ElectricalNetwork unifyNetwork(ElectricBehaviour eb1, IElectricNode node1, ElectricBehaviour eb2, IElectricNode node2) {
        var net1 = node1.getNetwork();
        var net2 = node2.getNetwork();
        ElectricalNetwork network;
        if(net1 == null && net2 == null) {
            network = GlobalElectricNetworks.getWorldNetworks(world).newNetwork();
            eb1.tracedAdd(network, node1);
            eb2.tracedAdd(network, node2);
        } else if(net1 == null) {
            network = net2;
            eb1.tracedAdd(net2, node1);
        } else if(net2 == null) {
            network = net1;
            eb2.tracedAdd(net1, node2);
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

    private ElectricWire makeWire(ElectricBehaviour eb2, IElectricNode outNode, IElectricNode hereNode) {
        var wire = new ElectricWire(0.002f, outNode, hereNode);
        if(!world.isRemote && !electricBehaviour.isPaused() && !eb2.isPaused()) {
            var network = unifyNetwork(electricBehaviour, hereNode, eb2, outNode);
            network.addWire(wire);
        }
        return wire;
    }

    private void processViaOrientation(@Nonnull CircuitBoardBlockEntity be, Orientation expectedOrientation, PlacedComponent placed, Orientation edge, int position) {
        if(edge != expectedOrientation)
            return;
        var dir = CircuitBoardBlock.getDirection(state(), edge);
        var viaNode = be.getViaAt(dir.getOpposite(), position, edge);
        var thisViaNode = baked.getNode(new CircuitSchematic.Node(placed, 0));
        if(viaNode == null || thisViaNode == null)
            return;
        var wire = makeWire(be.electricBehaviour, viaNode, thisViaNode);
        edgeViadWires.computeIfAbsent(be, $ -> new ArrayList<>()).add(wire);
        be.edgeViadWires.computeIfAbsent(this, $ -> new ArrayList<>()).add(wire);
    }

    private void processHeader(@Nonnull CircuitBoardBlockEntity be, PlacedComponent placed, int[] positions) {
        var headerNode = be.getHeaderAt(positions);
        var thisHeaderNode = baked.getNode(new CircuitSchematic.Node(placed, 0));
        if(headerNode == null || thisHeaderNode == null)
            return;
        var wire = makeWire(be.electricBehaviour, headerNode, thisHeaderNode);
        backViadWires.computeIfAbsent(be, $ -> new ArrayList<>()).add(wire);
        be.backViadWires.computeIfAbsent(this, $ -> new ArrayList<>()).add(wire);
    }

    private void processNeighbor(@Nonnull CircuitBoardBlockEntity be, Orientation expectedOrientation) {
        for(var placed : getComponents(ViaComponent.class)) {
            if (!placed.get(EDGE_CONNECTIONS))
                continue;
            // This must also take corners into account (a via on two edges)
            if(placed.x == 0)
                processViaOrientation(be, expectedOrientation, placed, Orientation.LEFT, placed.y);
            if(placed.y == 0)
                processViaOrientation(be, expectedOrientation, placed, Orientation.UP, placed.x);
            if(placed.x == 15)
                processViaOrientation(be, expectedOrientation, placed, Orientation.RIGHT, placed.y);
            if(placed.y == 15)
                processViaOrientation(be, expectedOrientation, placed, Orientation.DOWN, placed.x);
        }
    }

    private void processBehind(@Nonnull CircuitBoardBlockEntity be, EnumFacing dir) {
        for (var placed : getComponents(ViaComponent.class)) {
            if(!placed.get(VERTICAL_PASSTHROUGH))
                continue;
            var neighborFacing = be.state().getValue(HORIZONTAL_FACING);
            var facing = this.state().getValue(HORIZONTAL_FACING);
            if (dir == EnumFacing.UP) {
                if(neighborFacing == facing)
                    processHeader(be, placed, new int[]{Mth.abs(placed.x - 15), placed.y});
                if(neighborFacing == facing.getOpposite())
                    processHeader(be, placed, new int[]{placed.x, Mth.abs(placed.y - 15)});
                if(neighborFacing == facing.rotateY())
                    processHeader(be, placed, new int[]{placed.y, placed.x});
                if(neighborFacing == facing.rotateYCCW())
                    processHeader(be, placed, new int[]{Mth.abs(placed.y - 15), Mth.abs(placed.x - 15)});
            } else if(dir == EnumFacing.DOWN) {
                if(neighborFacing == facing)
                    processHeader(be, placed, new int[]{Mth.abs(placed.x - 15), placed.y});
                if(neighborFacing == facing.getOpposite())
                    processHeader(be, placed, new int[]{placed.x, Mth.abs(placed.y - 15)});
                if(neighborFacing == facing.rotateY())
                    processHeader(be, placed, new int[]{Mth.abs(placed.y - 15), Mth.abs(placed.x - 15)});
                if(neighborFacing == facing.rotateYCCW())
                    processHeader(be, placed, new int[]{placed.y, placed.x});
            } else if (this.state().getValue(ROTATION) == 1 && be.state().getValue(ROTATION) == 1) {
                if(neighborFacing == facing.getOpposite())
                    processHeader(be, placed, new int[]{Mth.abs(placed.x - 15), placed.y});
            }
        }
    }

    private void disconnectViad() {
        for(var entry : edgeViadWires.entrySet()) {
            entry.getKey().edgeViadWires.remove(this);
            entry.getValue().forEach(ElectricWire::remove);
        }
        edgeViadWires.clear();
        for(var entry : backViadWires.entrySet()) {
            entry.getKey().backViadWires.remove(this);
            entry.getValue().forEach(ElectricWire::remove);
        }
        backViadWires.clear();
    }

    private void bakeCircuit() {
        componentCache.clear();
        shapeCache = null;
        disconnectViad();
        baked = BakedCircuit.from(schematic, this);
        for(var placed : schematic.components()) {
            placed.withWorld(this::getLevel, pos);
        }
        if(world != null && !world.isRemote) {
            // upstream breakConnections: wires hanging on terminals that no longer exist are dropped
            var nets = GlobalElectricNetworks.getWorldNetworks(world);
            int count = baked.externalNodes.size();
            for(int i = count; i < electricBehaviour.getExternalNodes().size(); i++) {
                for(var w : new ArrayList<>(nets.wiresAt(new BlockWireEndpoint(pos, i))))
                    nets.removeWire(w, true);
            }
        }
        electricBehaviour.rebuildCircuit(true);
        if(world != null) {
            if(world.isRemote)
                Component.modelChanged(pos);
            edgeConnect();
        }
    }

    protected void edgeConnect() {
        disconnectViad();
        if(baked == null || world == null)
            return;
        var state = state();
        for(var orientation : Orientation.values()) {
            var dir = CircuitBoardBlock.getDirection(state, orientation);
            if(!(world.getTileEntity(pos.offset(dir)) instanceof CircuitBoardBlockEntity be) || be.baked == null)
                continue;
            var neighborState = be.state();
            if(state.getValue(ROTATION) == 1) {
                if(neighborState.getValue(ROTATION) == 1 &&
                        state.getValue(HORIZONTAL_FACING) == neighborState.getValue(HORIZONTAL_FACING))
                    processNeighbor(be, orientation);
            } else if(state.getValue(ROTATION).equals(neighborState.getValue(ROTATION))) {
                processNeighbor(be, orientation);
            }
        }
        if (state.getValue(ROTATION) == 1) {
            var dir = state.getValue(HORIZONTAL_FACING);
            if(world.getTileEntity(pos.offset(dir)) instanceof CircuitBoardBlockEntity be && be.baked != null) {
                var neighborState = be.state();
                if(neighborState.getValue(ROTATION) == 1 && neighborState.getValue(HORIZONTAL_FACING) == dir.getOpposite())
                    processBehind(be, dir);
            }
        } else if (state.getValue(ROTATION) == 0 || state.getValue(ROTATION) == 2) {
            var dir = state.getValue(ROTATION) == 0 ? EnumFacing.DOWN : EnumFacing.UP;
            var rotation = state.getValue(ROTATION);
            if(world.getTileEntity(pos.offset(dir)) instanceof CircuitBoardBlockEntity be && be.baked != null) {
                var beRot = be.state().getValue(ROTATION);
                if (beRot == 0 && rotation == 2 || beRot == 2 && rotation == 0)
                    processBehind(be, dir);
            }
        }
    }

    @Override
    public void initialize() {
        super.initialize();
        edgeConnect();
    }

    @Override
    public void initializeClient() {
        super.initializeClient();
        edgeConnect();
    }

    @Override
    public void tick() {
        super.tick();
        var iter = coolingAir.entrySet().iterator();
        while(iter.hasNext()) {
            var entry = iter.next();
            var alive = coolingAlive.get(entry.getKey());
            if(alive == null || !alive.getAsBoolean()) {
                totalCoolingFactorMultiplier -= entry.getValue();
                coolingAlive.remove(entry.getKey());
                iter.remove();
            }
        }
        if(baked != null) {
            baked.tick();
            if(!world.isRemote)
                markDirty();
        }
    }

    @Override
    public void paused() {
        for(var entry : edgeViadWires.entrySet()) {
            var other = entry.getKey().electricBehaviour;
            if(!other.isPaused()) {
                // First paused, must remove shared wires.
                entry.getValue().forEach(ElectricWire::remove);
            }
        }
    }

    @Override
    public void unpaused() {
        if(world == null || world.isRemote)
            return;
        for(var entry : edgeViadWires.entrySet()) {
            var other = entry.getKey().electricBehaviour;
            if(!other.isPaused()) {
                // Both are unpaused, can add shared wires.
                for(var wire : entry.getValue()) {
                    var node1 = wire.getNode1();
                    var node2 = wire.getNode2();
                    ElectricalNetwork network;
                    if(electricBehaviour.getInternalNodes().contains(node1)) {
                        network = unifyNetwork(electricBehaviour, node1, other, node2);
                    } else {
                        network = unifyNetwork(electricBehaviour, node2, other, node1);
                    }
                    network.addWire(wire);
                }
            }
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        tag.setTag("Schematic", schematic.serializeNbt());
        if(baked != null)
            baked.write(tag);
        super.write(tag, clientPacket);
    }

    /** item NBT when broken (upstream loot table copy_nbt: Schematic + Thermal) */
    public void writeDropData(NBTTagCompound tag) {
        tag.setTag("Schematic", schematic.serializeSafeNbt());
        if(baked != null)
            baked.write(tag);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        if(!tag.hasKey("Schematic")) {
            super.read(tag, clientPacket);
            return;
        }
        super.read(tag, clientPacket);
        if(!clientPacket || tag.getBoolean("Rebuild") || baked == null || !world.isRemote) {
            schematic.deserializeNbt(tag.getCompoundTag("Schematic"));
            bakeCircuit();
        } else {
            // a client update can carry a new schematic (editor saves)
            var incoming = tag.getCompoundTag("Schematic");
            if(!incoming.equals(schematic.serializeNbt())) {
                schematic.deserializeNbt(incoming);
                bakeCircuit();
            }
        }
        if(baked != null)
            baked.read(tag, clientPacket);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        if(baked != null)
            builder.setTo(baked);
    }

    @Override
    public int terminalCount() {
        return baked == null ? 0 : baked.externalNodes.size();
    }

    @Override
    public ITerminalPlacement terminal(IBlockState state, int index) {
        if(baked == null)
            return null;
        if(index < 0 || index >= baked.terminals.size())
            return null;
        var terminal = baked.terminals.get(index);
        return terminal
                .rotateAroundX(-CircuitBoardBlock.getAngleX(state))
                .rotateAroundY(-CircuitBoardBlock.getAngleY(state));
    }

    @Override
    public CircuitSchematic getSchematic() {
        return schematic;
    }

    @Override
    @Nonnull
    public String getSchematicName() {
        var name = schematic.getName();
        return name == null ? "missing" : name;
    }

    @Override
    public void setSchematicName(String name) {
        schematic.setName(name);
        notifyUpdate();
    }

    public <T> Collection<PlacedComponent> getComponents(Class<T> ofClass) {
        if(componentCache.containsKey(ofClass))
            return componentCache.get(ofClass);
        var components = new ArrayList<PlacedComponent>();
        for(var placed : schematic.components()) {
            if(ofClass.isInstance(placed.component))
                components.add(placed);
        }
        componentCache.put(ofClass, components);
        return components;
    }

    public Stream<PlacedComponent> getComponentsStream() {
        return schematic.components().stream();
    }

    @Nullable
    public <T> PlacedComponent getComponent(Class<T> ofClass, int x, int y) {
        for(var placed : getComponents(ofClass)) {
            if(placed.x != x && placed.y != y) continue;
            return placed;
        }
        return null;
    }

    @Nullable
    public <T> PlacedComponent getComponent(Class<T> ofClass, UUID uuid) {
        for(var placed : getComponents(ofClass)) {
            if(uuid.equals(placed.uuid)) return placed;
        }
        return null;
    }

    @Override
    public void remove() {
        disconnectViad();
        super.remove();
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(baked == null)
            return false;
        boolean hasInfo = false;
        if(baked.isDamaged()) {
            Lang.translate("gui.damage_header").forGoggles(tooltip);
            Lang.translate("gui.circuit_board.damage_body").style(TextFormatting.GRAY).forGoggles(tooltip);
            if(PowerGrid.proxy.clientWorld() != null && clientCreative())
                Lang.translate("gui.circuit_board.damage_creative_repair").style(TextFormatting.DARK_GRAY).forGoggles(tooltip);
            hasInfo = true;
        }
        var hit = clientHit();
        if(hit != null) {
            var hitLocalPos = hit.subtract(pos.getX(), pos.getY(), pos.getZ());
            hitLocalPos = CircuitUtil.rotateCentered(hitLocalPos, -CircuitBoardBlock.getAngleY(state()), EnumFacing.Axis.Y);
            hitLocalPos = CircuitUtil.rotateCentered(hitLocalPos, -CircuitBoardBlock.getAngleX(state()), EnumFacing.Axis.X);
            for(var placed : getComponents(IComponentGoggleInformation.class)) {
                if(hitLocalPos.x * 16 >= placed.x && hitLocalPos.z * 16 >= placed.y &&
                        hitLocalPos.x * 16 < placed.x + placed.footprint().getWidth() &&
                        hitLocalPos.z * 16 < placed.y + placed.footprint().getHeight()) {
                    var info = (IComponentGoggleInformation) placed.component;
                    if (info.addToGoggleTooltip(placed, tooltip, isPlayerSneaking))
                        hasInfo = true;
                }
            }
        }
        return hasInfo;
    }

    @SideOnly(Side.CLIENT)
    private static boolean clientCreative() {
        return Minecraft.getMinecraft().player != null && Minecraft.getMinecraft().player.isCreative();
    }

    @Nullable
    private static Vec3d clientHit() {
        return PowerGrid.proxy.clientWorld() == null ? null : ClientHit.get();
    }

    @SideOnly(Side.CLIENT)
    private static final class ClientHit {
        static Vec3d get() {
            RayTraceResult r = Minecraft.getMinecraft().objectMouseOver;
            return r == null ? null : r.hitVec;
        }
    }

    public BakedCircuit getBaked() {
        return baked;
    }

    public void addCoolingMultiplier(Object current, float value, java.util.function.BooleanSupplier alive) {
        var currentValue = coolingAir.get(current);
        if(currentValue != null) {
            totalCoolingFactorMultiplier -= currentValue;
            if (totalCoolingFactorMultiplier < 1)
                totalCoolingFactorMultiplier = 1;
        }
        coolingAir.put(current, value);
        coolingAlive.put(current, alive);
        totalCoolingFactorMultiplier += value;
    }

    public void removeCoolingMultiplier(Object current) {
        var currentValue = coolingAir.remove(current);
        coolingAlive.remove(current);
        if(currentValue != null)
            totalCoolingFactorMultiplier -= currentValue;
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(pos);
    }

    public void repairBroken() {
        if(baked != null && baked.isDamaged()) {
            // This repairs all components
            bakeCircuit();
            notifyUpdate();
        }
    }

    @Override
    public void writeToSync(PacketBuffer buffer) {
        if(baked == null)
            return;
        for(var unit : baked.thermalUnits) {
            buffer.writeFloat(unit.getTemperature());
        }
    }

    @Override
    public void readFromSync(PacketBuffer buffer) {
        if(baked == null)
            return;
        for(var unit : baked.thermalUnits) {
            if(buffer.readableBytes() < 4) return;
            unit.setTemperature(buffer.readFloat());
        }
    }
}
