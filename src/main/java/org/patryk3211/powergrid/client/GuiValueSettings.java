package org.patryk3211.powergrid.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.network.ValuePacket;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

/**
 * Value settings for a block, drawn like Create 6's value settings board (own drawing): title tab, one track per setting
 * with milestone ticks and a cursor; drag / click the track, mouse wheel (shift = x10), < > step by 1.
 */
@SideOnly(Side.CLIENT)
public class GuiValueSettings extends GuiScreen {
    private final BlockPos pos;
    private final List<ScrollValueBehaviour> values;
    private final int[] current;
    private static final int[] STEPS = {-100, -10, -1, 1, 10, 100};

    public GuiValueSettings(BlockPos pos, List<ScrollValueBehaviour> values) {
        this.pos = pos;
        this.values = values;
        this.current = new int[values.size()];
        for(int i = 0; i < values.size(); i++) current[i] = values.get(i).getValue();
    }

    // Create-style value settings board (own drawing, no copied art): dark board, brass title tab, a track with
    // milestone ticks and a cursor per setting; drag / click the track, scroll over it (shift = x10), < > step by 1
    private static final int W = 220, ROW = 34, BOARD = 0xE0221B16, EDGE = 0xFF8A6A3E, BRASS = 0xFFD6A855, BRASS_D = 0xFF9C7433,
            TRACK = 0xFF3B3129, TICK = 0xFF6E5B45, TEXT = 0xFFEEDFC0;
    private int dragging = -1;

    private int top() { return height / 2 - (values.size() * ROW + 26) / 2; }
    private int left() { return width / 2 - W / 2; }
    private int trackX0() { return left() + 22; }
    private int trackX1() { return left() + W - 22; }
    private int rowY(int r) { return top() + 18 + r * ROW; }

    @Override
    public void initGui() { buttonList.clear(); }

    private void set(int row, int v) {
        var b = values.get(row);
        v = Math.max(b.getMin(), Math.min(b.getMax(), v));
        if(v == current[row]) return;
        current[row] = v;
        PGNet.CHANNEL.sendToServer(new ValuePacket(pos, row, v));
    }

    private void setFromMouse(int row, int mx) {
        var b = values.get(row);
        double f = Math.max(0, Math.min(1, (mx - trackX0()) / (double) (trackX1() - trackX0())));
        set(row, (int) Math.round(b.getMin() + f * (b.getMax() - b.getMin())));
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) throws java.io.IOException {
        super.mouseClicked(mx, my, button);
        for(int r = 0; r < values.size(); r++) {
            int y = rowY(r) + 14;
            if(my >= y - 4 && my <= y + 8) {
                if(mx >= left() + 6 && mx < trackX0() - 4) { set(r, current[r] - (isShiftKeyDown() ? 10 : 1)); return; }
                if(mx > trackX1() + 4 && mx <= left() + W - 6) { set(r, current[r] + (isShiftKeyDown() ? 10 : 1)); return; }
                if(mx >= trackX0() && mx <= trackX1()) { dragging = r; setFromMouse(r, mx); return; }
            }
        }
        if(my > rowY(values.size()) && my < rowY(values.size()) + 14 && Math.abs(mx - width / 2) < 30) mc.displayGuiScreen(null);
    }

    @Override
    protected void mouseClickMove(int mx, int my, int button, long time) { if(dragging >= 0) setFromMouse(dragging, mx); }

    @Override
    protected void mouseReleased(int mx, int my, int state) { dragging = -1; }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if(wheel == 0) return;
        int my = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        int row = (my - rowY(0) + 4) / ROW;
        if(row < 0 || row >= values.size()) return;
        set(row, current[row] + Integer.signum(wheel) * (isShiftKeyDown() ? 10 : 1));
    }

    private void box(int x0, int y0, int x1, int y1, int fill, int edge) {
        drawRect(x0, y0, x1, y1, edge);
        drawRect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int l = left(), t = top(), h = values.size() * ROW + 26;
        box(l, t, l + W, t + h, BOARD, EDGE);
        var name = mc.world.getBlockState(pos).getBlock().getLocalizedName();
        int tw = fontRenderer.getStringWidth(name) + 12;
        box(width / 2 - tw / 2, t - 7, width / 2 + tw / 2, t + 7, BRASS_D, BRASS);
        drawCenteredString(fontRenderer, name, width / 2, t - 3, 0xFF2A1E10);
        for(int r = 0; r < values.size(); r++) {
            var b = values.get(r);
            int y = rowY(r);
            String unit = b.getUnit() == null ? "" : " " + Lang.translate(b.getUnit()).string();
            fontRenderer.drawString(b.label.getUnformattedText(), l + 8, y, TEXT);
            String v = b.format(current[r]) + unit;
            fontRenderer.drawString(v, l + W - 8 - fontRenderer.getStringWidth(v), y, BRASS);
            int ty = y + 14, x0 = trackX0(), x1 = trackX1();
            drawRect(x0, ty, x1, ty + 4, TRACK);
            int span = Math.max(1, b.getMax() - b.getMin());
            for(int k = 0; k <= 10; k++) { int tx = x0 + (x1 - x0) * k / 10; drawRect(tx, ty - (k % 5 == 0 ? 3 : 1), tx + 1, ty + 5, TICK); }
            int cx = x0 + (int) ((x1 - x0) * (current[r] - b.getMin()) / (double) span);
            box(cx - 3, ty - 4, cx + 4, ty + 8, BRASS, 0xFF3A2A14);
            boolean hl = mouseY >= ty - 4 && mouseY <= ty + 8;
            fontRenderer.drawString("<", l + 9, ty - 2, hl && mouseX < x0 ? BRASS : TEXT);
            fontRenderer.drawString(">", l + W - 13, ty - 2, hl && mouseX > x1 ? BRASS : TEXT);
        }
        int dy = rowY(values.size());
        boolean over = mouseY > dy && mouseY < dy + 14 && Math.abs(mouseX - width / 2) < 30;
        box(width / 2 - 30, dy, width / 2 + 30, dy + 13, over ? BRASS_D : TRACK, BRASS);
        drawCenteredString(fontRenderer, Lang.translate("gui.value_settings.done").string(), width / 2, dy + 3, TEXT);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
