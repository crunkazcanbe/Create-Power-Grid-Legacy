package org.patryk3211.powergrid.circuits.gui.widget;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Create's SelectionScrollInput: pick one of the options (click = next, right click = previous, mouse wheel) */
@SideOnly(Side.CLIENT)
public class SelectionScrollInput extends AbstractSimiWidget {
    private final List<String> options = new ArrayList<>();
    private int state;
    private Consumer<Integer> callback;
    private int textX, textY, textWidth;

    public SelectionScrollInput(int x, int y, int w, int h) { super(x, y, w, h); }

    public SelectionScrollInput forOptions(List<String> o) { options.clear(); options.addAll(o); return this; }
    public SelectionScrollInput calling(Consumer<Integer> c) { callback = c; return this; }
    public SelectionScrollInput label(int tx, int ty, int tw) { textX = tx; textY = ty; textWidth = tw; return this; }
    public void setState(int s) { state = s; }
    public int getState() { return state; }

    private void change(int d) {
        if (options.isEmpty()) return;
        state = Math.floorMod(state + d, options.size());
        if (callback != null) callback.accept(state);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!isMouseOver(mx, my)) return false;
        change(button == 1 ? -1 : 1);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!isMouseOver(mx, my)) return false;
        change(delta > 0 ? -1 : 1);
        return true;
    }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        if (options.isEmpty()) return;
        var font = Minecraft.getMinecraft().fontRenderer;
        String s = font.trimStringToWidth(options.get(state), textWidth);
        ctx.drawString(font, s, textX, textY, 0xFFFFFF, true);
    }
}
