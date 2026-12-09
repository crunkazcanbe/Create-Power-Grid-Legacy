/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.editor;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.gui.CircuitEditButton;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;
import org.patryk3211.powergrid.circuits.gui.PGContainerScreen;
import org.patryk3211.powergrid.circuits.gui.widget.Icon;
import org.patryk3211.powergrid.circuits.gui.widget.IconButton;
import org.patryk3211.powergrid.circuits.network.ChangeScreenC2SPacket;
import org.patryk3211.powergrid.circuits.network.SaveSchematicC2SPacket;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematicRender;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;

import static org.patryk3211.powergrid.circuits.schematic.CircuitSchematicRender.COLOR_TRACE_BACK;
import static org.patryk3211.powergrid.circuits.schematic.CircuitSchematicRender.COLOR_TRACE_FRONT;

/** the design table: schematic / board slot (load), empty schematic slot + output (save), preview (click = edit) */
@SideOnly(Side.CLIENT)
public class CircuitDesignTableScreen extends PGContainerScreen<CircuitContainer<CircuitDesignTableBlockEntity>> {
    private static final ResourceLocation BACKGROUND = new ResourceLocation("powergrid", "textures/gui/circuit_design_table.png");
    private static final int WIDTH = 180;
    private static final int HEIGHT = 92;
    public static final int SCALE = 4;

    private static final ITextComponent TOOLTIP_EDIT = Lang.translateDirect("gui.circuit_designer.edit");

    public CircuitDesignTableScreen(CircuitContainer<CircuitDesignTableBlockEntity> container) {
        super(container, Lang.translateDirect("gui.circuit_designer.title"));
    }

    @Override
    protected void init0() {
        setWindowSize(WIDTH, HEIGHT + 4 + PLAYER_INVENTORY_HEIGHT);
        setWindowOffset(11, 0);
    }

    @Override
    protected void init() {
        var confirmButton = new IconButton(guiLeft + 116 - windowXOffset, guiTop + 66, Icon.I_CONFIRM);
        var loadButton = new IconButton(guiLeft + 15 - windowXOffset, guiTop + 65, Icon.I_RIGHT);
        var openButton = new IconButton(guiLeft + 15 - windowXOffset, guiTop + 21, Icon.I_OPEN_FOLDER);
        var editButton = new CircuitEditButton(guiLeft + 42 - windowXOffset, guiTop + 18, 68, 68);

        var be = menu.contentHolder;
        confirmButton.withCallback(() -> PGNet.CHANNEL.sendToServer(new SaveSchematicC2SPacket(be, false)));
        loadButton.withCallback(() -> PGNet.CHANNEL.sendToServer(new SaveSchematicC2SPacket(be, true)));
        openButton.withCallback(() -> PGNet.CHANNEL.sendToServer(new ChangeScreenC2SPacket(be, 2)));
        editButton.withCallback(() -> PGNet.CHANNEL.sendToServer(new ChangeScreenC2SPacket(be, 1)));
        editButton.setToolTip(TOOLTIP_EDIT);
        confirmButton.setToolTip(Lang.translateDirect("gui.circuit_designer.save_to_item"));
        loadButton.setToolTip(Lang.translateDirect("gui.circuit_designer.load_from_item"));
        openButton.setToolTip(Lang.translateDirect("gui.circuit_designer.file_dialog"));

        addRenderableWidget(confirmButton);
        addRenderableWidget(loadButton);
        addRenderableWidget(editButton);
        addRenderableWidget(openButton);
    }

    @Override
    protected void renderBg(GuiGraphics ctx, float delta, int mouseX, int mouseY) {
        var schematic = menu.contentHolder.getSchematic();
        int bgX = getLeftOfCentered(WIDTH);
        int invY = guiTop + HEIGHT + 4;
        renderPlayerInventory(ctx, bgX + 2, invY);

        ctx.blit(BACKGROUND, bgX, guiTop, 0, 0, WIDTH, HEIGHT);

        int x = guiLeft + 44 - 11;
        int y = guiTop + 20;
        CircuitSchematicRender.renderLayer(schematic.front(), ctx, x, y, SCALE, COLOR_TRACE_FRONT);
        CircuitSchematicRender.renderLayer(schematic.back(), ctx, x, y, SCALE, COLOR_TRACE_BACK);
        CircuitSchematicRender.renderComponents(schematic, ctx, guiLeft + 44 - 11, guiTop + 20, SCALE);

        ctx.drawCenteredString(fontRenderer, title, guiLeft + (WIDTH - 8) / 2, guiTop + 3, 0xFFFFFF);
    }

    @Override
    protected void containerTick() {
        if(!menu.player.isCreative() && !menu.contentHolder.isPowered())
            onClose();
    }
}
