/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * includes upstream utility.EditableScrollBox (a text box whose value can also be scrolled through a list).
 */
package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.gui.widget.EditBox;
import org.patryk3211.powergrid.utility.Lang;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** file name box of the circuit file dialog: type a name, or scroll through the saved circuits/*.nbt files */
public class CircuitFileBox extends EditBox {
    private int tick;
    protected final List<String> options = new ArrayList<>();
    protected int selectedIndex = -1;
    private static final ITextComponent TITLE = Lang.translateDirect("gui.circuit_designer.files");

    public CircuitFileBox(FontRenderer font, int x, int y, int width, int height) {
        super(font, x, y, width, height);
        setTextColor(-1);
        setBordered(false);
        setEditable(true);
        refreshFiles();
        onChanged();
    }

    @Override
    public void tick() {
        super.tick();
        if(tick++ >= 20) {
            refreshFiles();
            tick = 0;
        }
    }

    protected void onChanged() {
        if(selectedIndex >= 0 && selectedIndex < options.size())
            setValue(options.get(selectedIndex));
        updateTooltip();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if(!isMouseOver(mouseX, mouseY))
            return false;
        int step = (int) -Math.signum(delta) * (net.minecraft.client.gui.GuiScreen.isShiftKeyDown() ? 5 : 1);
        int prior = selectedIndex;
        selectedIndex += step;
        clamp();
        if(prior != selectedIndex)
            onChanged();
        return prior != selectedIndex;
    }

    protected void clamp() {
        if(selectedIndex < 0)
            selectedIndex = 0;
        if(selectedIndex >= options.size())
            selectedIndex = options.size() - 1;
    }

    protected void updateTooltip() {
        toolTip.clear();
        toolTip.add(new TextComponentString(TextFormatting.GOLD + TITLE.getFormattedText()));
        int min = Math.max(Math.min(options.size() - 16, selectedIndex - 7), 0);
        int max = Math.min(Math.max(16, selectedIndex + 8), options.size());
        if(min > 0) toolTip.add(new TextComponentString(TextFormatting.GRAY + "> ..."));
        for(int i = min; i < max; i++)
            toolTip.add(new TextComponentString((i == selectedIndex ? TextFormatting.WHITE + "-> " : TextFormatting.GRAY + "> ") + options.get(i)));
        if(max < options.size()) toolTip.add(new TextComponentString(TextFormatting.GRAY + "> ..."));
        toolTip.add(new TextComponentString(TextFormatting.DARK_GRAY + "" + TextFormatting.ITALIC + Lang.translate("gui.edit_scroll_box.scroll").string()));
    }

    private void refreshFiles() {
        try {
            Files.createDirectories(Paths.get("circuits"));
        } catch (IOException e) {
            PowerGrid.LOGGER.error("Failed to create a folder", e);
        }
        options.clear();
        try (var stream = Files.list(Paths.get("circuits/"))) {
            stream.filter(f -> !Files.isDirectory(f) && f.getFileName().toString().endsWith(".nbt"))
                    .forEach(path -> options.add(path.getFileName().toString()));
        } catch (NoSuchFileException e) {
            // No circuits saved yet
        } catch (IOException e) {
            PowerGrid.LOGGER.error("Exception when loading circuit schematics", e);
        }
        options.sort(String.CASE_INSENSITIVE_ORDER);
        int prev = selectedIndex;
        if(!options.isEmpty() || selectedIndex >= 0) clamp();
        if(prev != selectedIndex)
            onChanged();
        updateTooltip();
    }
}
