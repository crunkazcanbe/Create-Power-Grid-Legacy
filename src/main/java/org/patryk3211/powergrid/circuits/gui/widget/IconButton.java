package org.patryk3211.powergrid.circuits.gui.widget;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;

/** Create's IconButton: 18x18 button frame (Create widgets.png, MIT) with an icon */
@SideOnly(Side.CLIENT)
public class IconButton extends AbstractSimiWidget {
    public static final ResourceLocation WIDGETS = new ResourceLocation("powergrid", "textures/gui/create_widgets.png");
    protected Icon icon;
    private Runnable callback;
    public boolean green;

    public IconButton(int x, int y, Icon icon) {
        super(x, y, 18, 18);
        this.icon = icon;
    }

    public IconButton withCallback(Runnable r) { this.callback = r; return this; }
    public void setIcon(Icon icon) { this.icon = icon; }

    @Override
    protected void doRender(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        int u = !active ? 90 : green ? 72 : isHovered ? 18 : 0;   // BUTTON_DISABLED, BUTTON_GREEN, BUTTON_HOVER, BUTTON
        ctx.blit(WIDGETS, x, y, u, 0, 18, 18);
        icon.render(ctx, x + 1, y + 1);
    }

    @Override
    public void onClick(double mx, double my) {
        if (callback != null) callback.run();
    }
}
