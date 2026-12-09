/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.gui.FontRenderer;
import org.patryk3211.powergrid.circuits.components.properties.EnumProperty;
import org.patryk3211.powergrid.circuits.components.properties.PropertyEntry;
import org.patryk3211.powergrid.circuits.gui.widget.SelectionScrollInput;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.patryk3211.powergrid.circuits.gui.ComponentPropertiesWidget.PROPERTIES;

/** Create SelectionScrollInput over the enum values (click / right click / scroll) */
public class EnumPropertyWidget<T extends Enum<?>, P extends PropertyEntry<T>> extends PropertyWidget<T, P> {
    private final SelectionScrollInput widget;
    private final List<T> values;

    @SuppressWarnings("unchecked")
    public EnumPropertyWidget(FontRenderer textRenderer, int x, int y, P property, Class<T> clazz) {
        super(textRenderer, x, y, property);
        widget = new SelectionScrollInput(x + 4, y + 1, 52, 18);
        widget.label(x + 8, y + 6, 46);
        var enumProp = (EnumProperty<? extends T>) property.property;
        this.values = Arrays.asList(enumProp.allValues());
        List<String> options = new ArrayList<>();
        int current = 0;
        for (int i = 0; i < values.size(); i++) {
            options.add(property.property.toString(values.get(i)));
            if(property.get() == values.get(i))
                current = i;
        }
        widget.forOptions(options);
        widget.calling(i -> property.setValueRaw(values.get(i)));
        widget.setState(current);
    }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        ctx.blit(PROPERTIES, getX(), getY(), 0, 57, 60, 20);
        widget.render(ctx, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return widget.isMouseOver(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var clicked = widget.mouseClicked(mouseX, mouseY, button);
        setFocused(clicked);
        return clicked;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return widget.mouseScrolled(mouseX, mouseY, delta);
    }
}
