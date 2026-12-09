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
package org.patryk3211.powergrid.circuits.schematic;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import javax.annotation.Nonnull;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.components.Component;
import org.patryk3211.powergrid.circuits.components.ComponentRegistry;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.PropertyEntry;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.INode;
import org.patryk3211.powergrid.circuits.network.UpdateComponentBiPacket;
import org.patryk3211.powergrid.circuits.CircuitUtil;
import org.patryk3211.powergrid.network.PGNet;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.patryk3211.powergrid.circuits.schematic.CircuitLayer.GRID_TO_GRID_SCALE;

public class PlacedComponent {
    public final Component component;
    public final int x;
    public final int y;
    public final UUID uuid;
    private final List<PropertyEntry<?>> properties = new ArrayList<>();

    private Supplier<World> worldSupplier;
    private BlockPos pos;

    public final List<INode> nodes = new ArrayList<>();
    public final List<AbstractElectricWire> wires = new ArrayList<>();

    public Object customData;
    public boolean destroyed;

    public PlacedComponent(NBTTagCompound tag, int version) {
        this(get(tag.getString("Id")), tag.getInteger("X"), tag.getInteger("Y"), tag.hasKey("UUID") ? tag.getUniqueId("UUID") : null);
        if(CircuitSchematic.VERSION != version)
            component.dataFixup(tag, version);
        var propertyMap = tag.getCompoundTag("Properties");
        for(var entry : properties) {
            entry.read(propertyMap);
        }
    }

    public PlacedComponent(PlacedComponent placed) {
        this(placed.component, placed.x, placed.y, placed.uuid);
        this.worldSupplier = placed.worldSupplier;
        this.pos = placed.pos;
        this.destroyed = placed.destroyed;
        this.customData = placed.customData;
        for(var property : properties) {
            property.setValueRaw(placed.get(property.property));
        }
    }

    public PlacedComponent(PlacedComponent placed, int x, int y) {
        this(placed.component, x, y, UUID.randomUUID());
        this.worldSupplier = placed.worldSupplier;
        for(var property : properties) {
            property.setValueRaw(placed.get(property.property));
        }
    }

    private static Component get(String id) {
        if ("powergrid:electron_tube".equals(id))
            id = "powergrid:triode";
        return ComponentRegistry.get(new ResourceLocation(id));
    }

    public PlacedComponent(Component component, int x, int y, UUID uuid) {
        this.component = component;
        this.x = x;
        this.y = y;
        this.uuid = uuid == null ? UUID.randomUUID() : uuid;
        for(var property : component.getProperties()) {
            properties.add(PropertyEntry.makeFor(property, this));
        }
    }

    public void withWorld(Supplier<World> worldSupplier, BlockPos pos) {
        this.worldSupplier = worldSupplier;
        this.pos = pos;
    }

    public World getWorld() {
        return worldSupplier.get();
    }

    public boolean isClient() {
        return getWorld().isRemote;
    }

    public void onClientWorld(Supplier<Consumer<World>> callback) {
        var world = getWorld();
        if(world.isRemote)
            callback.get().accept(world);
    }

    public void onServerWorld(Supplier<Consumer<World>> callback) {
        var world = getWorld();
        if(!world.isRemote)
            callback.get().accept(world);
    }

    public NBTTagCompound serializeNbt() {
        var tag = new NBTTagCompound();

        var id = ComponentRegistry.getId(component);
        tag.setString("Id", id.toString());
        tag.setInteger("X", x);
        tag.setInteger("Y", y);
        tag.setUniqueId("UUID", uuid);

        if(!properties.isEmpty()) {
            var propertyMap = new NBTTagCompound();
            for(var entry : properties) {
                entry.write(propertyMap);
            }
            tag.setTag("Properties", propertyMap);
        }

        return tag;
    }

    public NBTBase serializeSafeNbt() {
        var tag = new NBTTagCompound();

        var id = ComponentRegistry.getId(component);
        tag.setString("Id", id.toString());
        tag.setInteger("X", x);
        tag.setInteger("Y", y);

        if(!properties.isEmpty()) {
            var propertyMap = new NBTTagCompound();
            for(var entry : properties) {
                if(entry.property.isUnsafe())
                    continue;
                entry.write(propertyMap);
            }
            tag.setTag("Properties", propertyMap);
        }

        return tag;
    }

    public ComponentFootprint footprint() {
        return component.footprint(this);
    }

    public boolean canPlace(int x, int y) {
        return component.canPlace(this, x, y);
    }

    public boolean tick() {
        return component.tick(this);
    }

    public void stateUpdated() {
        component.stateUpdated(this);
    }

    public void notifyClients(ComponentProperty<?> property) {
        onServerWorld(() -> world -> {
            var circuit = (CircuitBoardBlockEntity) world.getTileEntity(pos);
            if(circuit == null)
                return;
            CircuitUtil.sendToTracking(new UpdateComponentBiPacket.ToClient(circuit, this, property.id()), circuit);
        });
    }

    public void notifyClients(ResourceLocation propertyId) {
        onServerWorld(() -> world -> {
            var circuit = (CircuitBoardBlockEntity) world.getTileEntity(pos);
            if(circuit == null)
                return;
            CircuitUtil.sendToTracking(new UpdateComponentBiPacket.ToClient(circuit, this, propertyId), circuit);
        });
    }

    public <T> T get(ComponentProperty<T> property) {
        for(var entry : properties) {
            if(entry.property == property)
                return (T) entry.get();
        }
        throw new IllegalArgumentException("Placed components doesn't have the requested property");
    }

    public boolean has(ComponentProperty<?> property) {
        for(var entry : properties) {
            if(entry.property == property)
                return true;
        }
        return false;
    }

    public PropertyEntry<?> getEntry(ResourceLocation id) {
        for(var entry : properties) {
            if(entry.property.id().equals(id)) {
                return entry;
            }
        }
        throw new IllegalArgumentException("Placed components doesn't have the requested property");
    }

    public <T> PropertyEntry<T> getEntry(ComponentProperty<T> property) {
        for(var entry : properties) {
            if(entry.property == property)
                return (PropertyEntry<T>) entry;
        }
        throw new IllegalArgumentException("Placed components doesn't have the requested property");
    }

    public <T> void set(ComponentProperty<T> property, T value) {
        for(var entry : properties) {
            if(entry.property == property) {
                entry.setValueRaw(value);
                return;
            }
        }
        throw new IllegalArgumentException("Placed components doesn't have the requested property");
    }

    public String getString(ComponentProperty<?> property) {
        for(var entry : properties) {
            if(entry.property == property)
                return entry.stringValue();
        }
        throw new IllegalArgumentException("Placed components doesn't have the requested property");
    }

    public void setString(ComponentProperty<?> property, String value) {
        for(var entry : properties) {
            if(entry.property == property) {
                entry.setValue(value);
                return;
            }
        }
        throw new IllegalArgumentException("Placed components doesn't have the requested property");
    }

    public boolean intersects(int x, int y, int width, int height) {
        var footprint = footprint();
        return this.x < x + width && this.x + footprint.getWidth() > x &&
                this.y < y + height && this.y + footprint.getHeight() > y;
    }

    public boolean intersects32(int x, int y, int width, int height) {
        var footprint = footprint();
        return this.x * GRID_TO_GRID_SCALE < x + width && this.x * GRID_TO_GRID_SCALE + footprint.getWidth() * GRID_TO_GRID_SCALE > x &&
                this.y * GRID_TO_GRID_SCALE < y + height && this.y * GRID_TO_GRID_SCALE + footprint.getHeight() * GRID_TO_GRID_SCALE > y;
    }

    public void add(INode node) {
        nodes.add(node);
    }

    public void add(AbstractElectricWire wire) {
        wires.add(wire);
    }

    public UUID getUUID() {
        return uuid;
    }

    public BlockPos getPos() {
        return pos;
    }

    public @Nonnull Vec3d getExactPos() {
        var pos = new Vec3d((x + 0.5f) / 16f, 2 / 16f, (y + 0.5f) / 16f);
        var state = getWorld().getBlockState(this.pos);
        pos = CircuitUtil.rotateCentered(pos, CircuitBoardBlock.getAngleX(state), EnumFacing.Axis.X);
        pos = CircuitUtil.rotateCentered(pos, CircuitBoardBlock.getAngleY(state), EnumFacing.Axis.Y);
        return pos.add(this.pos.getX(), this.pos.getY(), this.pos.getZ());
    }

    public <T> T data() {
        return (T) customData;
    }

    public <T> Optional<T> data(Class<T> type) {
        if(type.isInstance(customData)) {
            return Optional.of((T) customData);
        }
        return Optional.empty();
    }
}
