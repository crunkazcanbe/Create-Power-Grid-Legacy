package org.patryk3211.powergrid.client.groups;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.client.*;
import org.patryk3211.powergrid.circuits.components.ComponentModels;
import org.patryk3211.powergrid.circuits.editor.*;
import org.patryk3211.powergrid.network.PGGui;

/** client side of the Circuits group: board / table renderers, component models, editor screens, editor keys */
@SideOnly(Side.CLIENT)
public final class CircuitsClient {
    private CircuitsClient() {}

    public static void preInit() {
        CRender.init();
        ComponentModels.registerAll();
        new CircuitDesignTableRenderer();   // registers the glow partial
        MinecraftForge.EVENT_BUS.register(new CircuitBoardRenderer.Sprites());
    }

    @SuppressWarnings("unchecked")
    public static void init() {
        CircuitKeys.register();
        ClientRegistry.bindTileEntitySpecialRenderer(CircuitBoardBlockEntity.class, new CircuitBoardRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(CircuitDesignTableBlockEntity.class, new CircuitDesignTableRenderer());
        PGGui.registerClient(CircuitDesignTableBlockEntity.GUI_MAIN, (p, w, pos) -> w.getTileEntity(pos) instanceof CircuitDesignTableBlockEntity be
                ? new CircuitDesignTableScreen(new CircuitContainer<>(p, be, CircuitContainer.Kind.TABLE)) : null);
        PGGui.registerClient(CircuitDesignTableBlockEntity.GUI_EDIT, (p, w, pos) -> w.getTileEntity(pos) instanceof CircuitDesignTableBlockEntity be
                ? new CircuitDesignTableEditScreen(new CircuitContainer<>(p, be, CircuitContainer.Kind.EDIT)) : null);
        PGGui.registerClient(CircuitDesignTableBlockEntity.GUI_LOAD, (p, w, pos) -> w.getTileEntity(pos) instanceof CircuitDesignTableBlockEntity be
                ? new CircuitDesignTableLoadScreen(new CircuitContainer<>(p, be, CircuitContainer.Kind.LOAD)) : null);
        PGGui.registerClient(CircuitBoardBlock.GUI_EDIT, (p, w, pos) -> w.getTileEntity(pos) instanceof CircuitBoardBlockEntity be
                ? new CircuitDesignTableEditScreen(new CircuitContainer<>(p, be, CircuitContainer.Kind.EDIT)) : null);
    }
}
