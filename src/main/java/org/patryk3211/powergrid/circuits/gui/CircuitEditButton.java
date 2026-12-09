/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.gui;

import org.patryk3211.powergrid.circuits.gui.widget.AbstractSimiWidget;

/** the schematic preview on the table screen: click to open the editor */
public class CircuitEditButton extends AbstractSimiWidget {
    private Runnable callback;

    public CircuitEditButton(int x, int y, int w, int h) {
        super(x, y, w, h);
    }

    public CircuitEditButton withCallback(Runnable r) { callback = r; return this; }

    @Override
    public void onClick(double mx, double my) {
        if(callback != null) callback.run();
    }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        if(isHovered) {
            ctx.hLine(getX() - 1, getX() + width, getY() - 1, 0xFFFFFFFF);
            ctx.vLine(getX() - 1, getY() - 1, getY() + height + 1, 0xFFFFFFFF);
            ctx.hLine(getX(), getX() + width, getY() + height, 0xFF888888);
            ctx.vLine(getX() + width, getY() - 1, getY() + height + 1, 0xFF888888);
        }
    }
}
