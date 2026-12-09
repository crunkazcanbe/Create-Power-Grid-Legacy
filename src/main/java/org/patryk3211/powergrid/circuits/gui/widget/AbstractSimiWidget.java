package org.patryk3211.powergrid.circuits.gui.widget;

import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** 1.20 AbstractWidget / catnip AbstractSimiWidget stand-in (LWJGL 2 key codes). */
@SideOnly(Side.CLIENT)
public abstract class AbstractSimiWidget {
    protected int x, y, width, height;
    public boolean visible = true, active = true;
    protected boolean isHovered;
    private boolean focused;
    protected final List<ITextComponent> toolTip = new ArrayList<>();

    protected AbstractSimiWidget(int x, int y, int width, int height) {
        this.x = x; this.y = y; this.width = width; this.height = height;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public void setX(int x) { this.x = x; }
    public void setY(int y) { this.y = y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public void setWidth(int w) { this.width = w; }

    public void render(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        if (!visible) return;
        isHovered = isMouseOver(mouseX, mouseY);
        doRender(ctx, mouseX, mouseY, partialTicks);
    }

    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {}

    public boolean isMouseOver(double mx, double my) {
        return visible && mx >= x && my >= y && mx < x + width && my < y + height;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (active && visible && isMouseOver(mx, my)) {
            onClick(mx, my);
            return true;
        }
        return false;
    }

    public void onClick(double mx, double my) {}
    public boolean mouseReleased(double mx, double my, int button) { return false; }
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) { return false; }
    public boolean mouseScrolled(double mx, double my, double delta) { return false; }
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) { return false; }
    public boolean charTyped(char c, int modifiers) { return false; }

    /** a 1.12 key event: key code + typed char */
    public boolean keyTyped(char c, int keyCode) {
        return keyPressed(keyCode, 0, 0) || (c >= ' ' && charTyped(c, 0));
    }

    public void tick() {}
    public void setFocused(boolean f) { focused = f; }
    public boolean isFocused() { return focused; }

    public List<ITextComponent> getToolTip() { return toolTip; }
    public void setToolTip(ITextComponent t) { toolTip.clear(); toolTip.add(t); }
}
