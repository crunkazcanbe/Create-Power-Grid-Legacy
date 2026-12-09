/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * circuit file dialog (saves / loads .minecraft/circuits/*.nbt).
 */
package org.patryk3211.powergrid.circuits.editor;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.gui.CircuitFileBox;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;
import org.patryk3211.powergrid.circuits.gui.PGContainerScreen;
import org.patryk3211.powergrid.circuits.gui.widget.Icon;
import org.patryk3211.powergrid.circuits.gui.widget.IconButton;
import org.patryk3211.powergrid.circuits.network.ChangeScreenC2SPacket;
import org.patryk3211.powergrid.circuits.network.SaveSchematicC2SPacket;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.*;

@SideOnly(Side.CLIENT)
public class CircuitDesignTableLoadScreen extends PGContainerScreen<CircuitContainer<CircuitDesignTableBlockEntity>> {
    private static final ResourceLocation BACKGROUND = new ResourceLocation("powergrid", "textures/gui/circuit_design_table_load.png");
    private static final int WIDTH = 214;
    private static final int HEIGHT = 85;

    private static final ITextComponent NO_NAME = Lang.translateDirect("gui.circuit_designer.no_name");
    private static final ITextComponent CONFIRM_OVERWRITE = Lang.translateDirect("gui.circuit_designer.confirm_overwrite");
    private static final ITextComponent DOESNT_EXIST = Lang.translateDirect("gui.circuit_designer.doesnt_exist");
    private static final ITextComponent INVALID_FILE = Lang.translateDirect("gui.circuit_designer.invalid_file");
    private static final ITextComponent FILE_DIALOG = Lang.translateDirect("gui.circuit_designer.file_dialog");

    private CircuitFileBox fileNameInput;
    private ITextComponent popupText;
    private int popupTimeout;
    private boolean confirm;

    public CircuitDesignTableLoadScreen(CircuitContainer<CircuitDesignTableBlockEntity> container) {
        super(container, FILE_DIALOG);
    }

    private static void playSound(ModdedSoundEvents.SoundEntry sound) {
        net.minecraft.client.Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(sound.event, sound.pitch));
    }

    private void save() {
        if(fileNameInput.getValue().isEmpty()) {
            popup(NO_NAME);
            return;
        }
        try {
            var filename = fileNameInput.getValue();
            if (filename.endsWith(".nbt"))
                filename = filename.substring(0, filename.length() - 4);
            var file = Paths.get("circuits", filename.replaceAll("\\W+", "_") + ".nbt");
            Files.createDirectories(file.getParent());
            if(Files.exists(file) && !confirm) {
                confirm = true;
                popup(CONFIRM_OVERWRITE);
                return;
            }
            Files.deleteIfExists(file);
            try (OutputStream out = Files.newOutputStream(file, StandardOpenOption.CREATE)) {
                CompressedStreamTools.writeCompressed(this.menu.contentHolder.schematic.serializeNbt(), out);
            }
            back();
        } catch (IOException e) {
            PowerGrid.LOGGER.error("Failed to save circuit schematic", e);
        } catch (RuntimeException e) {
            popup(INVALID_FILE);
        }
        confirm = false;
    }

    private void load() {
        try {
            var file = Paths.get("circuits", fileNameInput.getValue());
            if (!file.toString().endsWith(".nbt"))
                file = Paths.get(file + ".nbt");
            if (!Files.exists(file)) {
                popup(DOESNT_EXIST);
                return;
            }
            try (InputStream in = Files.newInputStream(file, StandardOpenOption.READ)) {
                var nbt = CompressedStreamTools.readCompressed(in);
                var schematic = CircuitSchematic.fromNbt(nbt);
                var name = fileNameInput.getValue();
                if(name.endsWith(".nbt"))
                    name = name.substring(0, name.length() - 4);
                PGNet.CHANNEL.sendToServer(new SaveSchematicC2SPacket(this.menu.contentHolder, name, schematic));
            }
        } catch (IOException e) {
            PowerGrid.LOGGER.error("Failed to load circuit schematic", e);
        } catch (RuntimeException e) {
            popup(INVALID_FILE);
        }
    }

    private void back() {
        PGNet.CHANNEL.sendToServer(new ChangeScreenC2SPacket(menu.contentHolder, 0));
    }

    @Override
    protected void init0() {
        setWindowSize(WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        fileNameInput = new CircuitFileBox(fontRenderer, guiLeft + 48, guiTop + 28, 135, 10);

        var cancelBtn = new IconButton(guiLeft + 20, guiTop + 58, Icon.I_CANCEL).withCallback(this::back);
        cancelBtn.setToolTip(Lang.translateDirect("gui.circuit_designer.cancel"));
        var saveBtn = new IconButton(guiLeft + 146, guiTop + 58, Icon.I_CONFIG_SAVE).withCallback(this::save);
        saveBtn.setToolTip(Lang.translateDirect("gui.circuit_designer.file_save"));
        var loadBtn = new IconButton(guiLeft + 168, guiTop + 58, Icon.I_UPLOAD).withCallback(this::load);
        loadBtn.setToolTip(Lang.translateDirect("gui.circuit_designer.file_load"));
        var folderBtn = new IconButton(guiLeft + 20, guiTop + 23, Icon.I_OPEN_FOLDER);
        folderBtn.withCallback(() -> {
            try { java.awt.Desktop.getDesktop().open(Paths.get("circuits/").toFile()); } catch (Exception ignored) { }
        });

        addRenderableWidget(cancelBtn);
        addRenderableWidget(saveBtn);
        addRenderableWidget(loadBtn);
        addRenderableWidget(folderBtn);
        addRenderableWidget(fileNameInput);
    }

    @Override
    protected void containerTick() {
        if(popupTimeout > 0)
            --popupTimeout;
        if(!menu.player.isCreative() && !menu.contentHolder.isPowered())
            onClose();
    }

    private void popup(ITextComponent text) {
        playSound(ModdedSoundEvents.UI_FAIL);
        this.popupText = text;
        this.popupTimeout = 60;
    }

    @Override
    protected void renderBg(GuiGraphics ctx, float partialTick, int mouseX, int mouseY) {
        int bgX = getLeftOfCentered(WIDTH);
        ctx.blit(BACKGROUND, bgX, guiTop, 0, 0, WIDTH, HEIGHT);
        ctx.drawString(fontRenderer, FILE_DIALOG, guiLeft + 5, guiTop + 4, 0x404040, false);
        if(popupTimeout > 0) {
            int color = 0xFF6060;
            int alpha = Math.max(5, Math.min(popupTimeout, 20) * 255 / 20);
            color |= alpha << 24;
            ctx.drawCenteredString(fontRenderer, popupText, width / 2, guiTop - 12, color);
        }
    }

    @Override
    public boolean keyPressed(char typedChar, int keyCode) {
        var result = super.keyPressed(typedChar, keyCode);
        if(getFocused() == fileNameInput && fileNameInput.isFocused() && keyCode != org.lwjgl.input.Keyboard.KEY_ESCAPE)
            return true;
        return result;
    }
}
