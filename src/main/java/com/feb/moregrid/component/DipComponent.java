/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 */
package com.feb.moregrid.component;

import com.feb.moregrid.MoreGrid;
import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.ResourceLocation;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.IGoggleLabel;
import org.patryk3211.powergrid.circuits.components.IInteractableComponent;
import org.patryk3211.powergrid.circuits.components.OrientableComponent;
import org.patryk3211.powergrid.circuits.components.properties.BooleanProperty;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nonnull;
import java.util.Collection;

/** A tiny 1x2 switch, rated for only 1 A. */
public final class DipComponent extends OrientableComponent implements IInteractableComponent, IGoggleLabel {
    public static final BooleanProperty STATE = new BooleanProperty(MoreGrid.MOD_ID, "dip_state");

    public DipComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(STATE);
        properties.add(LABEL);
        properties.add(current(1));
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
        var wire = builder.connectSwitch(0.1f, builder.terminalNode(0), builder.terminalNode(1), placed.get(STATE));
        placed.add(wire);
        thermals.builder()
                .setMaxCurrent(1, 0.1f, 150)
                .setThermalMass(0.005f)
                .addHeatSource(wire);
    }

    @Override
    public VoxelShape getShape(@Nonnull PlacedComponent placed) {
        return IInteractableComponent.extrudedFootprint(placed, 0.4f / 16f);
    }

    @Override
    public EnumActionResult use(CircuitBoardBlockEntity be, PlacedComponent placed, EntityPlayer player) {
        var newState = !placed.get(STATE);
        placed.set(STATE, newState);
        if (be.getWorld().isRemote) {
            org.patryk3211.powergrid.circuits.components.Component.modelChanged(be.getPos());
        } else {
            if (newState) ModdedSoundEvents.MICROSWITCH_ON.playOnServer(be.getWorld(), be.getPos());
            else ModdedSoundEvents.MICROSWITCH_OFF.playOnServer(be.getWorld(), be.getPos());
            placed.notifyClients(STATE);
            stateUpdated(placed);
        }
        be.markDirty();
        return EnumActionResult.SUCCESS;
    }

    @Override
    public void stateUpdated(@Nonnull PlacedComponent placed) {
        super.stateUpdated(placed);
        if (placed.wires.isEmpty()) return;
        ((SwitchedWire) placed.wires.get(0)).setState(placed.get(STATE));
        placed.onClientWorld(() -> world -> modelChanged(placed.getPos()));
    }

    @Override
    public @Nonnull ResourceLocation getModelId(@Nonnull PlacedComponent component) {
        return new ResourceLocation(MoreGrid.MOD_ID, component.get(STATE) ? "dip_on" : "dip");
    }

    @Override
    public @Nonnull Collection<ResourceLocation> requestedModels() {
        return ImmutableList.of(new ResourceLocation(MoreGrid.MOD_ID, "dip"), new ResourceLocation(MoreGrid.MOD_ID, "dip_on"));
    }
}
