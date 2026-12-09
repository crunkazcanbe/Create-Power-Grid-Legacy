package org.patryk3211.powergrid.collections.groups;

import net.minecraft.item.Item;
import net.minecraftforge.fml.relauncher.Side;
import org.patryk3211.powergrid.circuits.CircuitItems;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardItem;
import org.patryk3211.powergrid.circuits.circuitboard.IncompleteCircuitItem;
import org.patryk3211.powergrid.circuits.components.Components;
import org.patryk3211.powergrid.circuits.editor.CircuitContainer;
import org.patryk3211.powergrid.circuits.editor.CircuitDesignTableBlock;
import org.patryk3211.powergrid.circuits.editor.CircuitDesignTableBlockEntity;
import org.patryk3211.powergrid.circuits.network.ChangeScreenC2SPacket;
import org.patryk3211.powergrid.circuits.network.SaveSchematicC2SPacket;
import org.patryk3211.powergrid.circuits.network.UpdateComponentBiPacket;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematicItem;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.network.PGGui;
import org.patryk3211.powergrid.network.PGNet;

import static org.patryk3211.powergrid.collections.PGRegistry.*;

/** registration of the Circuits group: circuit design table, circuit boards, component items, schematics */
public final class CircuitsGroup {
    private CircuitsGroup() {}

    /** component items that are plain ingredients (upstream ModdedItems ingredient(...)) */
    private static final String[] COMPONENT_ITEMS = {
            "pins", "relay", "relay_dpdt", "resistor", "redstone_relay", "diode", "vfet", "bjt_npn", "bjt_pnp", "capacitor",
            "potentiometer", "triode", "pentode", "thyratron", "regulator_tube", "neon_bulb", "barretter_tube", "varistor"
    };

    public static void init() {
        Components.register();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new org.patryk3211.powergrid.circuits.CircuitRecipes());

        CircuitItems.CIRCUIT_DESIGN_TABLE = block("circuit_design_table", new CircuitDesignTableBlock());
        tile(CircuitDesignTableBlockEntity.class, "circuit_design_table");
        BlockValues.resistance("circuit_design_table", 480);
        BlockValues.maxPower("circuit_design_table", 50, 0.5f);

        var board = new CircuitBoardBlock();
        CircuitItems.CIRCUIT_BOARD = block("circuit_board", board, false);
        item("circuit_board", new CircuitBoardItem(board));
        tile(CircuitBoardBlockEntity.class, "circuit_board");

        CircuitItems.CIRCUIT_SCHEMATIC = item("circuit_schematic", new CircuitSchematicItem());
        CircuitItems.EMPTY_CIRCUIT = item("empty_circuit", new Item());
        CircuitItems.UNETCHED_CIRCUIT = item("unetched_circuit", new Item());
        CircuitItems.INCOMPLETE_UNETCHED_CIRCUIT = item("incomplete_unetched_circuit", new Item().setMaxStackSize(1));
        CircuitItems.INCOMPLETE_CIRCUIT = item("incomplete_circuit", new IncompleteCircuitItem());
        for(String id : COMPONENT_ITEMS)
            item(id, new Item());
        CircuitItems.PINS = item("pins");

        PGNet.add(UpdateComponentBiPacket.Handler.class, UpdateComponentBiPacket.class, Side.SERVER);
        PGNet.add(UpdateComponentBiPacket.ClientHandler.class, UpdateComponentBiPacket.ToClient.class, Side.CLIENT);
        PGNet.add(SaveSchematicC2SPacket.Handler.class, SaveSchematicC2SPacket.class, Side.SERVER);
        PGNet.add(ChangeScreenC2SPacket.Handler.class, ChangeScreenC2SPacket.class, Side.SERVER);

        PGGui.register(CircuitDesignTableBlockEntity.GUI_MAIN, (p, w, pos) -> w.getTileEntity(pos) instanceof CircuitDesignTableBlockEntity be
                ? new CircuitContainer<>(p, be, CircuitContainer.Kind.TABLE) : null, null);
        PGGui.register(CircuitDesignTableBlockEntity.GUI_EDIT, (p, w, pos) -> w.getTileEntity(pos) instanceof CircuitDesignTableBlockEntity be
                ? new CircuitContainer<>(p, be, CircuitContainer.Kind.EDIT) : null, null);
        PGGui.register(CircuitDesignTableBlockEntity.GUI_LOAD, (p, w, pos) -> w.getTileEntity(pos) instanceof CircuitDesignTableBlockEntity be
                ? new CircuitContainer<>(p, be, CircuitContainer.Kind.LOAD) : null, null);
        PGGui.register(CircuitBoardBlock.GUI_EDIT, (p, w, pos) -> p.isCreative() && w.getTileEntity(pos) instanceof CircuitBoardBlockEntity be
                ? new CircuitContainer<>(p, be, CircuitContainer.Kind.EDIT) : null, null);
    }
}
