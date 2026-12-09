package org.patryk3211.powergrid.circuits.gui.widget;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;

/** a 16x16 icon from Create's (MIT) icon atlas or Power Grid's ModIcons atlas */
@SideOnly(Side.CLIENT)
public final class Icon {
    private static final ResourceLocation CREATE = new ResourceLocation("powergrid", "textures/gui/create_icons.png");
    private static final ResourceLocation PG = new ResourceLocation("powergrid", "textures/gui/icons.png");

    public static final Icon I_TRASH = new Icon(CREATE, 1, 0, 256), I_TARGET = new Icon(CREATE, 3, 0, 256),
            I_CONFIRM = new Icon(CREATE, 0, 1, 256), I_OPEN_FOLDER = new Icon(CREATE, 2, 1, 256), I_CONFIG_SAVE = new Icon(CREATE, 3, 10, 256);
    // ModIcons (powergrid icons.png, 64x64)
    public static final Icon I_SERIES = new Icon(PG, 0, 0, 64), I_PARALLEL = new Icon(PG, 1, 0, 64), I_CONNECT = new Icon(PG, 2, 0, 64),
            I_CANCEL = new Icon(PG, 3, 0, 64), I_LAYER_FRONT = new Icon(PG, 0, 1, 64), I_LAYER_BACK = new Icon(PG, 1, 1, 64),
            I_RIGHT = new Icon(PG, 2, 1, 64), I_TOGGLE = new Icon(PG, 3, 1, 64), I_UPLOAD = new Icon(PG, 0, 2, 64);

    private final ResourceLocation tex;
    private final int u, v, size;

    private Icon(ResourceLocation tex, int x, int y, int size) { this.tex = tex; this.u = x * 16; this.v = y * 16; this.size = size; }

    public void render(GuiGraphics ctx, int x, int y) {
        ctx.blit(tex, x, y, u, v, 16, 16, size, size);
    }
}
