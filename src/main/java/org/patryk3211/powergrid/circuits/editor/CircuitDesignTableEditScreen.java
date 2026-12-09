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
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy): the circuit editor on a 1.12 GuiContainer.
 */
package org.patryk3211.powergrid.circuits.editor;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.patryk3211.powergrid.circuits.client.CircuitKeys;
import org.patryk3211.powergrid.circuits.components.ComponentRegistry;
import org.patryk3211.powergrid.circuits.gui.CircuitEditWidget;
import org.patryk3211.powergrid.circuits.gui.ComponentPropertiesWidget;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;
import org.patryk3211.powergrid.circuits.gui.PGContainerScreen;
import org.patryk3211.powergrid.circuits.gui.widget.EditBox;
import org.patryk3211.powergrid.circuits.gui.widget.Icon;
import org.patryk3211.powergrid.circuits.gui.widget.IconButton;
import org.patryk3211.powergrid.circuits.network.ChangeScreenC2SPacket;
import org.patryk3211.powergrid.circuits.network.SaveSchematicC2SPacket;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematicRender;
import org.patryk3211.powergrid.circuits.schematic.ISchematicHolder;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;
import java.util.UUID;

import static org.patryk3211.powergrid.circuits.schematic.CircuitLayer.GRID_SIZE;
import static org.patryk3211.powergrid.circuits.schematic.CircuitLayer.GRID_TO_GRID_SCALE;
import static org.patryk3211.powergrid.circuits.schematic.CircuitSchematicRender.*;

@SideOnly(Side.CLIENT)
public class CircuitDesignTableEditScreen extends PGContainerScreen<CircuitContainer<? extends TileEntity>> {
    private static final ResourceLocation BACKGROUND = new ResourceLocation("powergrid", "textures/gui/circuit_design_table_edit.png");
    private static final int WIDTH = 182;
    private static final int HEIGHT = 160;

    public static final int CIRCUIT_SCALE = 8;
    public static final int TRACE_PADDING = 1;

    public final int activeFrontTraceColor = (ModdedConfigs.client().Circuit.traceAlphaTop.get() << 24) |
            (ModdedConfigs.client().Circuit.traceRedTop.get() << 16) |
            (ModdedConfigs.client().Circuit.traceGreenTop.get() << 8) |
            (ModdedConfigs.client().Circuit.traceBlueTop.get());
    public final int activeBackTraceColor = (ModdedConfigs.client().Circuit.traceAlphaBottom.get() << 24) |
            (ModdedConfigs.client().Circuit.traceRedBottom.get() << 16) |
            (ModdedConfigs.client().Circuit.traceGreenBottom.get() << 8) |
            (ModdedConfigs.client().Circuit.traceBlueBottom.get());
    public final int FrontTraceColor = (ModdedConfigs.client().Circuit.traceAlphaTopBehind.get() << 24) |
            (ModdedConfigs.client().Circuit.traceRedTop.get() << 16) |
            (ModdedConfigs.client().Circuit.traceGreenTop.get() << 8) |
            (ModdedConfigs.client().Circuit.traceBlueTop.get());
    public final int BackTraceColor = (ModdedConfigs.client().Circuit.traceAlphaBottomBehind.get() << 24) |
            (ModdedConfigs.client().Circuit.traceRedBottom.get() << 16) |
            (ModdedConfigs.client().Circuit.traceGreenBottom.get() << 8) |
            (ModdedConfigs.client().Circuit.traceBlueBottom.get());

    private static final ITextComponent TOOLTIP_SAVE = Lang.translateDirect("gui.circuit_designer.save");
    private static final ITextComponent TOOLTIP_DISCARD = Lang.translateDirect("gui.circuit_designer.discard");
    private static final ITextComponent TOOLTIP_PLACEABLE = Lang.translate("gui.circuit_designer.placeable")
            .style(TextFormatting.DARK_GREEN).style(TextFormatting.ITALIC).component();
    private static final ITextComponent TEXT_SAVING = Lang.translateDirect("gui.circuit_designer.saving");
    private static final ITextComponent TEXT_NOT_SAVED = Lang.translateDirect("gui.circuit_designer.not_saved");

    private final CircuitSchematic schematic;
    private final ISchematicHolder holder;

    private Tool currentTool = Tool.SELECT;
    private PlacedComponent currentComponent = null;
    private Slot selectedSlot = null;
    private PlacedComponent selectedComponent = null;

    private CircuitEditWidget editWidget;
    private boolean backLayer = false;

    private EditBox nameField;
    private IconButton layerBtn;

    private ComponentPropertiesWidget propertiesWidget;
    private boolean changed = false;

    private boolean saving = false;
    private int unsavedPopupTimeout = 0;

    public CircuitDesignTableEditScreen(CircuitContainer<? extends TileEntity> container) {
        super(container, Lang.translateDirect("gui.circuit_designer.title"));
        this.holder = (ISchematicHolder) container.contentHolder;
        // For the editor we take a copy since the underlying circuit can change
        // when packets are received, and we don't want to deal with that here.
        schematic = new CircuitSchematic(holder.getSchematic());
    }

    private static void playSound(ModdedSoundEvents.SoundEntry sound) {
        net.minecraft.client.Minecraft.getMinecraft().getSoundHandler().playSound(
                PositionedSoundRecord.getMasterRecord(sound.event, sound.pitch));
    }

    public void save() {
        PGNet.CHANNEL.sendToServer(new SaveSchematicC2SPacket(menu.contentHolder, nameField.getValue(), schematic));
        if(menu.contentHolder instanceof CircuitDesignTableBlockEntity) {
            holder.setSchematic(schematic);
            saving = true;
        } else {
            onClose();
        }
    }

    public void discard() {
        if(menu.contentHolder instanceof CircuitDesignTableBlockEntity table) {
            PGNet.CHANNEL.sendToServer(new ChangeScreenC2SPacket(table, 0));
        } else {
            onClose();
        }
    }

    protected void flipLayer() {
        backLayer = !backLayer;
        layerBtn.setIcon(backLayer ? Icon.I_LAYER_BACK : Icon.I_LAYER_FRONT);
    }

    @Override
    protected void init0() {
        setWindowSize(WIDTH, HEIGHT + 4 + PLAYER_INVENTORY_HEIGHT);
        setWindowOffset(11, 0);
    }

    @Override
    protected void init() {
        editWidget = new CircuitEditWidget(fontRenderer, schematic, guiLeft + 13 - 11, guiTop + 22, GRID_SIZE * CIRCUIT_SCALE, GRID_SIZE * CIRCUIT_SCALE);
        propertiesWidget = new ComponentPropertiesWidget(fontRenderer, guiLeft - 15, guiTop + 12);

        nameField = new EditBox(fontRenderer, guiLeft + 4 - 11, guiTop + 3, 148, 9);
        nameField.setValue(holder.getSchematicName());
        nameField.setTextColor(-1);
        nameField.setTextColorUneditable(-1);
        nameField.setBordered(false);
        nameField.setMaxLength(35);
        nameField.setEditable(true);

        selectedComponent = null;
        currentComponent = null;
        selectedSlot = null;

        final var BUTTONS_X = guiLeft + 154 - 11;
        var acceptBtn = new IconButton(BUTTONS_X, guiTop + 43, Icon.I_CONFIRM);
        var cancelBtn = new IconButton(BUTTONS_X, guiTop + 63, Icon.I_CANCEL);
        var connectBtn = new IconButton(BUTTONS_X, guiTop + 83, Icon.I_CONNECT);
        var deleteBtn = new IconButton(BUTTONS_X, guiTop + 101, Icon.I_TRASH);
        var selectBtn = new IconButton(BUTTONS_X, guiTop + 119, Icon.I_TARGET);
        layerBtn = new IconButton(BUTTONS_X, guiTop + 139, Icon.I_LAYER_FRONT);

        acceptBtn.setToolTip(TOOLTIP_SAVE);
        cancelBtn.setToolTip(TOOLTIP_DISCARD);
        connectBtn.setToolTip(Lang.translateDirect("gui.circuit_designer.connect", CircuitKeys.bound(CircuitKeys.PLACE_TRACE)));
        deleteBtn.setToolTip(Lang.translateDirect("gui.circuit_designer.delete", CircuitKeys.bound(CircuitKeys.DELETE_AREA)));
        selectBtn.setToolTip(Lang.translateDirect("gui.circuit_designer.select", CircuitKeys.bound(CircuitKeys.PICK_COMPONENT)));
        layerBtn.setToolTip(Lang.translateDirect("gui.circuit_designer.layer", CircuitKeys.bound(CircuitKeys.SWITCH_LAYER)));

        acceptBtn.withCallback(this::save);
        cancelBtn.withCallback(this::discard);
        connectBtn.withCallback(() -> toolSelect(Tool.CONNECT));
        deleteBtn.withCallback(() -> toolSelect(Tool.DELETE));
        selectBtn.withCallback(() -> toolSelect(Tool.SELECT));
        layerBtn.withCallback(this::flipLayer);

        editWidget.setSelectionCancelledCallback(() -> toolSelect(Tool.SELECT));
        toolSelect(Tool.SELECT);

        addRenderableWidget(nameField);
        addRenderableWidget(editWidget);
        addRenderableWidget(propertiesWidget);
        addRenderableWidget(acceptBtn);
        addRenderableWidget(cancelBtn);
        addRenderableWidget(connectBtn);
        addRenderableWidget(deleteBtn);
        addRenderableWidget(selectBtn);
        addRenderableWidget(layerBtn);
    }

    @Override
    public List<String> getItemToolTip(ItemStack stack) {
        var lines = super.getItemToolTip(stack);
        if(ComponentRegistry.getComponent(stack) != null)
            lines.add(TOOLTIP_PLACEABLE.getFormattedText());
        return lines;
    }

    private void recordChange() {
        this.changed = true;
    }

    private void toolSelect(Tool tool) {
        if(currentComponent != null) {
            currentComponent = null;
            selectedSlot = null;
            editWidget.stopComponentPlacement();
        }
        if(selectedComponent != null) {
            propertiesWidget.setComponent(null);
            selectedComponent = null;
        }
        currentTool = tool;
        switch(tool) {
            case CONNECT -> editWidget.requestSelection(CircuitEditWidget.SelectMode.LINE, 0x80FFFFFF, this::placeTrace);
            case DELETE -> editWidget.requestSelection(CircuitEditWidget.SelectMode.AREA, 0x80FF8080, this::deleteArea);
            case SELECT -> editWidget.requestSelection(CircuitEditWidget.SelectMode.POINT, 0x80FFFFFF, this::selectComponent);
        }
    }

    private void toolSelect(Slot slot) {
        if(slot == null || !slot.getHasStack()) return;
        var component = ComponentRegistry.getComponent(slot.getStack());
        if(component == null)
            return;
        editWidget.cancelSelection();
        if(selectedComponent != null) {
            selectedComponent = null;
            propertiesWidget.setComponent(null);
        }
        var placed = new PlacedComponent(component, 0, 0, UUID.randomUUID());
        component.initFromItem(placed, slot.getStack());
        editWidget.componentPlacement(placed, this::placeComponent);
        currentComponent = placed;
        selectedSlot = slot;
    }

    private CircuitEditWidget.SelectionResult placeTrace(int x1, int y1, int x2, int y2, int clickX, int clickY) {
        var layer = backLayer ? schematic.back() : schematic.front();
        boolean isTrace = layer.hasTrace(clickX, clickY);

        if (x1 == x2 && y1 == y2) {
            // Don't allow single-cell traces (ones that don't connect to anything)
            playSound(ModdedSoundEvents.UI_PLACE_TRACE);
            return CircuitEditWidget.SelectionResult.BEGIN_NEW;
        }
        if (x1 == x2) {
            layer.addVerticalLine(x1, y1, y2);
        } else {
            layer.addHorizontalLine(y1, x1, x2);
        }
        changed = true;
        playSound(ModdedSoundEvents.UI_PLACE_TRACE);
        if((schematic.isPad(clickX, clickY) || isTrace) ^ GuiScreen.isShiftKeyDown()) // Invert (XOR) if shifting
            return CircuitEditWidget.SelectionResult.BEGIN_NEW;
        return CircuitEditWidget.SelectionResult.CONTINUE;
    }

    public CircuitEditWidget.SelectionResult deleteArea(int x1, int y1, int x2, int y2, int clickX, int clickY) {
        var layer = backLayer ? schematic.back() : schematic.front();
        layer.clear(x1, y1, x2, y2);
        playSound(ModdedSoundEvents.UI_DELETE_AREA);
        changed = true;
        return CircuitEditWidget.SelectionResult.BEGIN_NEW;
    }

    public CircuitEditWidget.SelectionResult selectComponent(int x1, int y1, int x2, int y2, int clickX, int clickY) {
        var placed = schematic.getComponent(x1 / GRID_TO_GRID_SCALE, y1 / GRID_TO_GRID_SCALE);
        if(placed == null) {
            playSound(ModdedSoundEvents.UI_FAIL);
            return CircuitEditWidget.SelectionResult.IGNORE;
        }
        selectedComponent = placed;
        propertiesWidget.setComponent(selectedComponent, this::recordChange);
        playSound(ModdedSoundEvents.UI_SELECT_COMPONENT);
        return CircuitEditWidget.SelectionResult.BEGIN_NEW;
    }

    public void placeComponent(int x, int y) {
        if(schematic.canPlace(currentComponent, x, y)) {
            playSound(ModdedSoundEvents.UI_PLACE_COMPONENT);
            schematic.placeComponent(currentComponent, x, y);
            changed = true;
        } else {
            playSound(ModdedSoundEvents.UI_FAIL);
        }
    }

    @Override
    protected void renderBg(GuiGraphics ctx, float delta, int mouseX, int mouseY) {
        int bgX = getLeftOfCentered(WIDTH);
        int invY = guiTop + HEIGHT + 4;
        renderPlayerInventory(ctx, bgX + WIDTH - PLAYER_INVENTORY_WIDTH, invY);

        for(var slot : menu.inventorySlots) {
            if(!slot.getHasStack())
                continue;
            if(slot == selectedSlot) {
                ctx.blit(BACKGROUND, guiLeft + slot.xPos - 1, guiTop + slot.yPos - 1, 232, 18, 18, 18);
                continue;
            }
            if(ComponentRegistry.getComponent(slot.getStack()) == null)
                continue;
            ctx.blit(BACKGROUND, guiLeft + slot.xPos - 1, guiTop + slot.yPos - 1, 232, 0, 18, 18);
        }

        ctx.blit(BACKGROUND, bgX, guiTop, 0, 0, WIDTH, HEIGHT);

        int bpX = bgX + 13, bpY = guiTop + 22;
        if(ModdedConfigs.client().Circuit.HighContrastTraces.get()) {
            CircuitSchematicRender.renderLayer(schematic.back(), ctx, bpX, bpY, CIRCUIT_SCALE, backLayer ? activeBackTraceColor : BackTraceColor);
            CircuitSchematicRender.renderLayer(schematic.front(), ctx, bpX, bpY, CIRCUIT_SCALE, backLayer ? FrontTraceColor : activeFrontTraceColor);
        } else {
            CircuitSchematicRender.renderLayer(schematic.back(), ctx, bpX, bpY, CIRCUIT_SCALE, backLayer ? COLOR_TRACE_FRONT : COLOR_TRACE_BACK);
            CircuitSchematicRender.renderLayer(schematic.front(), ctx, bpX, bpY, CIRCUIT_SCALE, backLayer ? COLOR_TRACE_BACK : COLOR_TRACE_FRONT);
        }
        CircuitSchematicRender.renderComponents(schematic, ctx, bpX, bpY, CIRCUIT_SCALE, mouseX, mouseY);

        if(currentTool.y > 0) {
            ctx.blit(BACKGROUND, guiLeft + 173 - 11, guiTop + currentTool.y, 250, 0, 6, 18);
        }

        if(selectedComponent != null) {
            var footprint = selectedComponent.footprint();
            ctx.renderOutline(
                    bpX + selectedComponent.x * CIRCUIT_SCALE * GRID_TO_GRID_SCALE - 1, bpY + selectedComponent.y * CIRCUIT_SCALE * GRID_TO_GRID_SCALE - 1,
                    footprint.getWidth() * CIRCUIT_SCALE * GRID_TO_GRID_SCALE + 2, footprint.getHeight() * CIRCUIT_SCALE * GRID_TO_GRID_SCALE + 2,
                    COLOR_SELECT_OUTLINE
            );
        }

        if(unsavedPopupTimeout > 0) {
            int color = 0xFF6060;
            int alpha = Math.max(5, Math.min(unsavedPopupTimeout, 20) * 255 / 20);
            color |= alpha << 24;
            ctx.drawCenteredString(fontRenderer, TEXT_NOT_SAVED, width / 2, guiTop - 12, color);
        }
    }

    @Override
    protected void containerTick() {
        if(unsavedPopupTimeout > 0)
            --unsavedPopupTimeout;
        if(menu.contentHolder instanceof CircuitDesignTableBlockEntity be) {
            if(!menu.player.isCreative() && !be.isPowered() && !saving)
                save();
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics context, int mouseX, int mouseY) {
        super.renderTooltip(context, mouseX, mouseY);

        int x = editWidget.getX(), y = editWidget.getY();
        if(mouseX < x || mouseY < y) return;
        int gridX = (mouseX - x) / CIRCUIT_SCALE;
        int gridY = (mouseY - y) / CIRCUIT_SCALE;

        for(var placed : schematic.components()) {
            var localX = gridX - placed.x * GRID_TO_GRID_SCALE;
            var localY = gridY - placed.y * GRID_TO_GRID_SCALE;
            if(localX < 0 || localY < 0)
                continue;
            var footprint = placed.footprint();
            if(localX >= footprint.getWidth() * GRID_TO_GRID_SCALE || localY >= footprint.getHeight() * GRID_TO_GRID_SCALE)
                continue;
            var tooltip = footprint.getTooltip(localX, localY);
            if(tooltip == null)
                continue;
            context.renderTooltip(this.fontRenderer, tooltip, mouseX, mouseY);
        }
    }

    @Override
    public boolean keyPressed(char typedChar, int keyCode) {
        if(keyCode == Keyboard.KEY_ESCAPE) {
            if(!changed || saving) {
                this.onClose();
            } else {
                playSound(ModdedSoundEvents.UI_FAIL);
                unsavedPopupTimeout = 60;
            }
            return true;
        }
        var focused = getFocused();
        if(focused != null && focused.keyTyped(typedChar, keyCode))
            return true;
        if(selectedComponent != null || focused instanceof EditBox && focused.isFocused())
            return true;

        // Hotbar as component quick select
        var hotbar = mc.gameSettings.keyBindsHotbar;
        for(int i = 0; i < hotbar.length; ++i) {
            if(hotbar[i].isActiveAndMatches(keyCode)) {
                toolSelect(menu.getSlot(i + 27));
                return true;
            }
        }

        if(CircuitKeys.ROTATE_COMPONENT.isActiveAndMatches(keyCode)) {
            if(currentComponent != null && currentComponent.component.rotate(currentComponent, GuiScreen.isShiftKeyDown()))
                playSound(ModdedSoundEvents.UI_COMPONENT_ROTATE);
        } else if(CircuitKeys.PLACE_TRACE.isActiveAndMatches(keyCode)) {
            toolSelect(Tool.CONNECT);
            playSound(ModdedSoundEvents.UI_PLACE_TRACE);
        } else if(CircuitKeys.DELETE_AREA.isActiveAndMatches(keyCode)) {
            toolSelect(Tool.DELETE);
            playSound(ModdedSoundEvents.UI_DELETE_AREA);
        } else if(CircuitKeys.PICK_COMPONENT.isActiveAndMatches(keyCode)) {
            toolSelect(Tool.SELECT);
            playSound(ModdedSoundEvents.UI_SELECT_COMPONENT);
        } else if(CircuitKeys.SWITCH_LAYER.isActiveAndMatches(keyCode)) {
            flipLayer();
            playSound(ModdedSoundEvents.UI_CLICK);
        }
        // Prevent closing on the inventory key
        return true;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        if(saving) {
            GlStateManager.disableDepth();
            GlStateManager.pushMatrix();
            GlStateManager.translate(0, 0, 400);
            ctx.fillGradient(0, 0, width, height, -1072689136, -804253680);
            Icon.I_CONFIG_SAVE.render(ctx, width / 2 - 8, height / 2 - 8);
            ctx.drawCenteredString(fontRenderer, TEXT_SAVING, width / 2, height / 2 + 12, -1);
            GlStateManager.popMatrix();
            GlStateManager.enableDepth();
        }
    }

    @Override
    protected void handleMouseClick(Slot slot, int slotId, int mouseButton, ClickType type) {
        // the inventory is only a component palette in the editor
        if(slot == null || !slot.getHasStack() || type != ClickType.PICKUP)
            return;
        toolSelect(slot);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(button == 1) {
            if(currentComponent == null && currentTool == Tool.SELECT) {
                int gridX = (int) ((mouseX - editWidget.getX()) / CIRCUIT_SCALE);
                int gridY = (int) ((mouseY - editWidget.getY()) / CIRCUIT_SCALE);
                if(mouseX >= editWidget.getX() && mouseY >= editWidget.getY() && gridX >= 0 && gridY >= 0 && gridX < GRID_SIZE && gridY < GRID_SIZE) {
                    schematic.removeComponents(gridX, gridY, 1, 1);
                    changed = true;
                }
            }
            if(currentComponent != null) {
                currentComponent = null;
                selectedSlot = null;
                editWidget.stopComponentPlacement();
            }
            if(selectedComponent != null) {
                selectedComponent = null;
                propertiesWidget.setComponent(null);
            }
            editWidget.cancelSelection();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private enum Tool {
        CONNECT(83),
        DELETE(101),
        SELECT(119);

        public final int y;

        Tool(int y) {
            this.y = y;
        }
    }
}
