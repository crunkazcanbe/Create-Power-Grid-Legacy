/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.gui.FontRenderer;
import org.patryk3211.powergrid.circuits.components.properties.PropertyEntry;
import org.patryk3211.powergrid.circuits.gui.widget.Icon;
import org.patryk3211.powergrid.circuits.gui.widget.IconButton;

import static org.patryk3211.powergrid.circuits.gui.ComponentPropertiesWidget.PROPERTIES;

public class BooleanPropertyWidget extends PropertyWidget<Boolean, PropertyEntry<Boolean>> {
    private final Runnable changeMadeCallback;

    protected BooleanPropertyWidget(FontRenderer textRenderer, int x, int y, PropertyEntry<Boolean> property, Runnable changeMadeCallback) {
        super(textRenderer, x, y, property);
        this.changeMadeCallback = changeMadeCallback;
    }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        int x = getX();
        int y = getY();
        ctx.blit(PROPERTIES, x, y, 0, 78, 60, 20);
        if(property.get()) {
            ctx.blit(PROPERTIES, x + 48, y + 1, 60, 79, 6, 18);
        }
        isHovered = mouseX >= x + 29 && mouseY >= y + 1 && mouseX < x + 29 + 18 && mouseY < y + 1 + 18;
        ctx.blit(IconButton.WIDGETS, x + 29, y + 1, isHovered ? 18 : 0, 0, 18, 18);
        Icon.I_TOGGLE.render(ctx, x + 30, y + 2);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = getX();
        int y = getY();
        if(mouseX >= x + 29 && mouseY >= y + 1 && mouseX < x + 29 + 18 && mouseY < y + 1 + 18) {
            property.set(!property.get());
            changeMadeCallback.run();
            return true;
        }
        return false;
    }
}
