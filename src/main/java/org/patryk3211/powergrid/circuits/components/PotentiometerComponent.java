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

import org.patryk3211.powergrid.circuits.client.CRender;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import com.google.common.collect.ImmutableCollection;
import net.minecraft.util.text.ITextComponent;
import org.patryk3211.powergrid.utility.Mth;
import net.minecraft.util.EnumActionResult;
import net.minecraft.entity.player.EntityPlayer;
import org.patryk3211.powergrid.utility.VoxelShape;
import javax.annotation.Nonnull;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.FloatProperty;
import org.patryk3211.powergrid.circuits.components.properties.IntProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

public class PotentiometerComponent extends OrientableComponent implements IInteractableComponent, IRenderedComponent, IGoggleLabel {
    public static final FloatProperty RESISTANCE = new FloatProperty(PowerGrid.MOD_ID, "potentiometer_resistance", 1000, 100, 100000);
    public static final IntProperty VALUE = new IntProperty(PowerGrid.MOD_ID, "potentiometer_value", 50, 0, 100);

    @SideOnly(Side.CLIENT)

    public PotentiometerComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(RESISTANCE, VALUE, LABEL, power(25));
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
        var R = placed.get(RESISTANCE);
        // Remap setting to prevent infinite conductance.
        var V = Mth.map(placed.get(VALUE) / 100.0f, 0, 1, 0.01f, 0.99f);
        var wire1 = builder.connect(R * V, builder.terminalNode(0), builder.terminalNode(1));
        var wire2 = builder.connect(R * (1 - V), builder.terminalNode(1), builder.terminalNode(2));

        placed.add(wire1);
        placed.add(wire2);

        thermals.builder()
                .setMaxPower(25, 125)
                .setThermalMass(0.005f)
                .addHeatSource(wire1)
                .addHeatSource(wire2);
    }

    @Override
    public VoxelShape getShape(@Nonnull PlacedComponent placed) {
        return IInteractableComponent.extrudedFootprint(placed, 3 / 16f);
    }

    @Override
    public EnumActionResult use(CircuitBoardBlockEntity be, PlacedComponent component, EntityPlayer player) {
        // 1.12: Create's value settings board -> right-click steps the knob +10 %, sneak + right-click -10 %
        if(!player.world.isRemote) {
            int value = component.get(VALUE) + (player.isSneaking() ? -10 : 10);
            component.set(VALUE, Math.max(0, Math.min(100, value)));
            component.stateUpdated();
            component.notifyClients(VALUE);
            be.markDirty();
            player.sendStatusMessage(new net.minecraft.util.text.TextComponentString(component.get(VALUE) + " %"), true);
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public void stateUpdated(@Nonnull PlacedComponent placed) {
        if(placed.wires.isEmpty())
            return;

        var R = placed.get(RESISTANCE);
        // Remap setting to prevent infinite conductance.
        var V = Mth.map(placed.get(VALUE) / 100.0f, 0, 1, 0.01f, 0.99f);
        var wire1 = (ElectricWire) placed.wires.get(0);
        var wire2 = (ElectricWire) placed.wires.get(1);

        wire1.setResistance(R * V);
        wire2.setResistance(R * (1 - V));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void render(CircuitBoardBlockEntity be, PlacedComponent placed, float partialTicks, org.patryk3211.powergrid.circuits.gui.GuiGraphics.PoseStack ms, Object bufferSource, int light, int overlay) {
        var buffer = CRender.partial(CRender.POTENTIOMETER_KNOB);
        var angle = 135 - 135 * 2 * (placed.get(VALUE) / 100.0f);
        buffer
                .translate(2.5 / 16, 0, 2.5 / 16)
                .rotateYDegrees(angle)
                .translate(-2.5 / 16, 0, -2.5 / 16)
                .light(light)
                .render();
    }
}
