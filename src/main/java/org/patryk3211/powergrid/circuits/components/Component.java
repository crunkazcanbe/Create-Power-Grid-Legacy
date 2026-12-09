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
package org.patryk3211.powergrid.circuits.components;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import org.patryk3211.powergrid.utility.Mth;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.ConstantProperty;
import org.patryk3211.powergrid.circuits.components.properties.Orientation;
import org.patryk3211.powergrid.circuits.components.properties.StringProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.Unit;

import java.util.Collection;
import java.util.List;

public abstract class Component {
    public static final StringProperty LABEL = new StringProperty(PowerGrid.MOD_ID, "label");

    public static final float BASE_Y = 2 / 16f;

    private final ComponentFootprint footprint;
    private final ImmutableList<ComponentProperty<?>> properties;

    public Component(ComponentFootprint footprint) {
        this.footprint = footprint;

        var properties = new ImmutableList.Builder<ComponentProperty<?>>();
        addProperties(properties);
        this.properties = properties.build();
    }

    static ConstantProperty c(String name, net.minecraft.util.text.ITextComponent value) {
        return new ConstantProperty(PowerGrid.MOD_ID, name, value);
    }

    public static ConstantProperty power(float value) {
        return new ConstantProperty(PowerGrid.MOD_ID, "power", Unit.POWER.formatWithPrefixes(value).component());
    }

    public static ConstantProperty current(float resistance, float power) {
        return current((float) Math.sqrt(power / resistance));
    }

    public static ConstantProperty current(float value) {
        return new ConstantProperty(PowerGrid.MOD_ID, "current", Unit.CURRENT.formatWithPrefixes(value).component());
    }

    public static ConstantProperty voltage(float value) {
        return new ConstantProperty(PowerGrid.MOD_ID, "voltage", Unit.VOLTAGE.formatWithPrefixes(value).component());
    }

    @SideOnly(Side.CLIENT)
    public static void modelChanged(BlockPos pos) {
        var level = Minecraft.getMinecraft().world;
        if(level != null && level.getTileEntity(pos) instanceof CircuitBoardBlockEntity circuit)
            circuit.quads = null;
    }

    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {

    }

    public float getPadResistance(int padIndex) {
        return 0.002f;
    }

    public boolean emitExternalTerminals() {
        return false;
    }

    public boolean isExternalNode(int nodeIndex) {
        return emitExternalTerminals();
    }

    public List<TerminalBoundingBox> terminals(@Nonnull PlacedComponent placed) {
        return com.google.common.collect.ImmutableList.of();
    }

    public abstract void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals);

    /**
     * Called every tick as long as the returned value is true
     * @param placed Placed component state
     * @return Continue ticking
     */
    public boolean tick(@Nonnull PlacedComponent placed) {
        return false;
    }

    /**
     * Called when state is updated externally
     * @param placed Placed component state
     */
    public void stateUpdated(@Nonnull PlacedComponent placed) {

    }

    public boolean rotate(@Nonnull PlacedComponent placed, boolean counterClockwise) {
        return false;
    }

    public ComponentFootprint footprint(@Nullable PlacedComponent placed) {
        return footprint;
    }

    public ImmutableList<ComponentProperty<?>> getProperties() {
        return properties;
    }

    /** copy data from the item the component is placed from (Power Chip: a chip carries its schematic) */
    public void initFromItem(@Nonnull PlacedComponent placed, @Nonnull net.minecraft.item.ItemStack stack) {
    }

    public boolean canPlace(@Nonnull PlacedComponent placed, int x, int y) {
        return true;
    }

    @Nonnull
    @SideOnly(Side.CLIENT)
    public ResourceLocation getModelId(@Nonnull PlacedComponent component) {
        return ComponentRegistry.getId(this);
    }

    @Nonnull
    @SideOnly(Side.CLIENT)
    public Collection<ResourceLocation> requestedModels() {
        return com.google.common.collect.ImmutableList.of(ComponentRegistry.getId(this));
    }

    @Nullable
    public static Orientation getEdge(@Nonnull PlacedComponent placed) {
        if(placed.x == 0)
            return Orientation.LEFT;
        if(placed.y == 0)
            return Orientation.UP;
        if(placed.x == 16 - placed.footprint().getWidth())
            return Orientation.RIGHT;
        if(placed.y == 16 - placed.footprint().getHeight())
            return Orientation.DOWN;
        return null;
    }

    public static void renderDataTick(@Nonnull PlacedComponent placed) {
        placed.data(FloatPair.class).ifPresent(data -> data.prev = data.current);
    }

    /**
     * Data fixer, handles changes between updates.
     * @param tag NBTBase to modify
     */
    public void dataFixup(@Nonnull NBTTagCompound tag, int version) {

    }

    public static class FloatPair {
        float prev, current;

        public float lerped(float partial) {
            return Mth.lerp(partial, prev, current);
        }
    }
}
