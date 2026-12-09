package org.patryk3211.powergrid.circuits.gui.widget;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;

/** 1.20 EditBox on a 1.12 GuiTextField */
@SideOnly(Side.CLIENT)
public class EditBox extends AbstractSimiWidget {
    private final GuiTextField field;

    public EditBox(FontRenderer font, int x, int y, int w, int h) {
        super(x, y, w, h);
        field = new GuiTextField(0, font, x, y, w, h);
    }

    public void setValue(String s) { field.setText(s); }
    public String getValue() { return field.getText(); }
    public void setTextColor(int c) { field.setTextColor(c); }
    public void setTextColorUneditable(int c) { field.setDisabledTextColour(c); }
    public void setBordered(boolean b) { field.setEnableBackgroundDrawing(b); }
    public void setMaxLength(int n) { field.setMaxStringLength(n); }
    public void setEditable(boolean e) { field.setEnabled(e); }

    @Override public void setX(int x) { super.setX(x); field.x = x; }
    @Override public void setY(int y) { super.setY(y); field.y = y; }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        field.x = x; field.y = y;
        field.drawTextBox();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        boolean over = isMouseOver(mx, my);
        field.mouseClicked((int) mx, (int) my, button);
        setFocused(over);
        return over;
    }

    @Override
    public boolean keyTyped(char c, int keyCode) {
        return isFocused() && field.textboxKeyTyped(c, keyCode);
    }

    @Override public void tick() { field.updateCursorCounter(); }

    @Override
    public void setFocused(boolean f) {
        super.setFocused(f);
        field.setFocused(f);
    }
}
