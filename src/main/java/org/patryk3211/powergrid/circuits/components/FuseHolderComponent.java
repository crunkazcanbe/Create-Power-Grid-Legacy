package org.patryk3211.powergrid.circuits.components;

import com.google.common.collect.ImmutableCollection;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumActionResult;
import net.minecraft.entity.player.EntityPlayer;
import org.patryk3211.powergrid.utility.VoxelShape;
import javax.annotation.Nonnull;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.EnumProperty;
import org.patryk3211.powergrid.circuits.components.properties.FloatProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.circuits.compat.FuseState;
import org.patryk3211.powergrid.circuits.compat.Sparks;
import org.patryk3211.powergrid.electricity.sim.special.FuseSwitchWire;

import java.util.Collection;
import java.util.List;

public class FuseHolderComponent extends OrientableComponent implements IInteractableComponent, IGoggleLabel {
    public static final EnumProperty<FuseState> STATE = new EnumProperty<>(PowerGrid.MOD_ID, "fuse_state", FuseState.class).hidden().unsafe().cast();
    public static final EnumProperty<FuseState> PREV_STATE = new EnumProperty<>(PowerGrid.MOD_ID, "fuse_state_prev", FuseState.class).hidden().unsafe().cast();
    public static final FloatProperty MAX_CURRENT = new FloatProperty(PowerGrid.MOD_ID, "current_fuse_max", 10, 1, 20);

    public FuseHolderComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(STATE, PREV_STATE, MAX_CURRENT);
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
        var fuseWire = new FuseSwitchWire(0.05f, builder.terminalNode(0), builder.terminalNode(1), placed.get(STATE) == FuseState.CLOSED, placed.get(MAX_CURRENT));
        builder.add(fuseWire);
        placed.add(fuseWire);
    }

    @Override
    public VoxelShape getShape(@Nonnull PlacedComponent placed) {
        return IInteractableComponent.extrudedFootprint(placed, 3 / 16f);
    }

    @Override
    public boolean tick(@Nonnull PlacedComponent placed) {
        if(placed.wires.isEmpty() || placed.isClient())
            return true;

        var fuseWire = (FuseSwitchWire) placed.wires.get(0);
        if (fuseWire.wasBlown()) {
            placed.set(STATE, FuseState.BLOWN);
            placed.notifyClients(STATE);
            stateUpdated(placed);
        }

        return true;
    }

    @Override
    public void stateUpdated(@Nonnull PlacedComponent placed) {
        super.stateUpdated(placed);
        if (placed.wires.isEmpty())
            return;
        ((FuseSwitchWire) placed.wires.get(0)).setState(placed.get(STATE) == FuseState.CLOSED);
        placed.onClientWorld(() -> world -> {
            modelChanged(placed.getPos());
            if (placed.get(STATE) == FuseState.BLOWN && placed.get(PREV_STATE) == FuseState.CLOSED) {
                var pos = placed.getPos();
                ModdedSoundEvents.FUSE_POPS.playAt(world, pos, 1.0f, 1.0f, false);
                var localPos = placed.getExactPos();
                Sparks.explodeParticles(world, localPos.x, localPos.y, localPos.z, EnumFacing.UP, 5);
            }
        });
        placed.set(PREV_STATE, placed.get(STATE));
    }

    public boolean resetFuse(PlacedComponent placed) {
        if (placed.get(STATE) == FuseState.OPEN) {
            placed.set(STATE, FuseState.CLOSED);
            placed.onServerWorld(() -> world -> {
                placed.notifyClients(STATE);
                stateUpdated(placed);
                ModdedSoundEvents.FUSE_INSTALL.playOnServer(world, placed.getPos());
            });
            return true;
        }
        return false;
    }

    public boolean removeBlown(PlacedComponent placed) {
        if(placed.get(STATE) == FuseState.BLOWN) {
            placed.set(STATE, FuseState.OPEN);
            placed.onServerWorld(() -> world -> {
                placed.notifyClients(STATE);
                stateUpdated(placed);
            });
            return true;
        }
        return false;
    }

    @Override
    public EnumActionResult use(CircuitBoardBlockEntity be, PlacedComponent component, EntityPlayer player) {
        var stack = player.getHeldItem(EnumHand.MAIN_HAND);
        if(stack.getItem().getRegistryName() != null && stack.getItem().getRegistryName().toString().equals("powergrid:iron_wire")) {   // fuse_resetting tag = iron wire
            if(resetFuse(component)) {
                if(!player.isCreative())
                    stack.shrink(1);
                be.markDirty();
                return EnumActionResult.SUCCESS;
            }
        } else if(stack.isEmpty()) {
            if(removeBlown(component)) {
                be.markDirty();
                return EnumActionResult.SUCCESS;
            }
        }
        return EnumActionResult.FAIL;
    }
    
    @Override
    public @Nonnull ResourceLocation getModelId(@Nonnull PlacedComponent component) {
        return switch (component.get(STATE)) {
            case OPEN -> PowerGrid.asResource("fuse");
            case BLOWN -> PowerGrid.asResource("fuse_blown");
            case CLOSED -> PowerGrid.asResource("fuse_on");
        };
    }

    @Override
    public @Nonnull Collection<ResourceLocation> requestedModels() {
        return com.google.common.collect.ImmutableList.of(
                PowerGrid.asResource("fuse"),
                PowerGrid.asResource("fuse_blown"),
                PowerGrid.asResource("fuse_on")
        );
    }


}
