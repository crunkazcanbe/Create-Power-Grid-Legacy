/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.gui.FontRenderer;
import org.patryk3211.powergrid.circuits.components.properties.PropertyEntry;
import org.patryk3211.powergrid.circuits.gui.widget.AbstractSimiWidget;

public abstract class PropertyWidget<T, P extends PropertyEntry<T>> extends AbstractSimiWidget {
    protected final FontRenderer textRenderer;
    protected final P property;

    protected PropertyWidget(FontRenderer textRenderer, int x, int y, P property) {
        super(x, y, 60, 20);
        this.textRenderer = textRenderer;
        this.property = property;
    }
}
