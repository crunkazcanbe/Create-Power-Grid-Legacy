/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.gui.FontRenderer;
import org.patryk3211.powergrid.circuits.components.properties.PropertyEntry;

import static org.patryk3211.powergrid.circuits.gui.ComponentPropertiesWidget.PROPERTIES;

public class ConstantPropertyWidget<T> extends PropertyWidget<T, PropertyEntry<T>> {
    protected ConstantPropertyWidget(FontRenderer textRenderer, int x, int y, PropertyEntry<T> property) {
        super(textRenderer, x, y, property);
    }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        int x = getX();
        int y = getY();
        ctx.blit(PROPERTIES, x, y, 0, 99, 60, 20);
        var text = property.stringValue();
        int len = textRenderer.getStringWidth(text);
        ctx.drawString(textRenderer, text, x + 60 - len - 8, y + 6, 0xFF404040, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }
}
