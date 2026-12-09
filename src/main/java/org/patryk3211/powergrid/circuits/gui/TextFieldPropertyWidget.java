/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Keyboard;
import org.patryk3211.powergrid.circuits.components.properties.PropertyEntry;
import org.patryk3211.powergrid.circuits.gui.widget.EditBox;

import static org.patryk3211.powergrid.circuits.gui.ComponentPropertiesWidget.PROPERTIES;

public class TextFieldPropertyWidget<T, P extends PropertyEntry<T>> extends PropertyWidget<T, P> {
    private final EditBox widget;
    private final Runnable changeMadeCallback;

    public TextFieldPropertyWidget(FontRenderer textRenderer, int x, int y, P property, Runnable changeMadeCallback) {
        super(textRenderer, x, y, property);
        this.changeMadeCallback = changeMadeCallback;
        widget = new EditBox(textRenderer, x + 8, y + 6, 46, 12);
        widget.setValue(property.stringValue());
        widget.setTextColor(-1);
        widget.setTextColorUneditable(-1);
        widget.setBordered(false);
        widget.setMaxLength(20);
        widget.setEditable(true);
    }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        ctx.blit(PROPERTIES, getX(), getY(), 0, 57, 60, 20);
        widget.render(ctx, mouseX, mouseY, partialTicks);
    }

    public void acceptInput() {
        if (!String.valueOf(property.get()).equals(widget.getValue())) {
            changeMadeCallback.run();
        }
        property.setValue(widget.getValue());
        widget.setFocused(false);
        widget.setValue(property.stringValue());
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return widget.isMouseOver(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var clicked = widget.mouseClicked(mouseX, mouseY, button);
        if(widget.isFocused() && !clicked) {
            acceptInput();
        }
        setFocused(clicked);
        return clicked;
    }

    @Override
    public boolean keyTyped(char c, int keyCode) {
        if(!widget.isFocused())
            return false;
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            acceptInput();
            return true;
        }
        return widget.keyTyped(c, keyCode);
    }

    @Override
    public void tick() {
        widget.tick();
    }

    @Override
    public void setFocused(boolean newFocused) {
        if (widget.isFocused() && !newFocused) {
            acceptInput();
        }
        widget.setFocused(newFocused);
        super.setFocused(newFocused);
    }
}
