package org.patryk3211.powergrid.client.groups;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;
import org.patryk3211.powergrid.electricity.transformer.TransformerWindingPacket;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;

/**
 * Choose how many turns the next coil gets (capped by what the core still holds). Upstream opens Create's value
 * settings board for this; drawn here like our GuiValueSettings board: brass title tab, one "Turns" track with ticks
 * and a cursor, drag / click / scroll (shift x10), < > step by 1, Done winds the coil.
 */
@SideOnly(Side.CLIENT)
public class TransformerWindingScreen extends GuiScreen {
    private static final int W = 220, H = 60, BOARD = 0xE0221B16, EDGE = 0xFF8A6A3E, BRASS = 0xFFD6A855, BRASS_D = 0xFF9C7433,
            TRACK = 0xFF3B3129, TICK = 0xFF6E5B45, TEXT = 0xFFEEDFC0;
    private final EnumHand hand;
    private final int cap;
    private int turns;
    private boolean dragging;

    public TransformerWindingScreen(int maxTurns, EnumHand hand, int current, int primaryTurns) {
        this.hand = hand;
        this.cap = Math.max(1, maxTurns - primaryTurns);
        this.turns = Math.max(1, Math.min(cap, current));
    }

    private int l() { return width / 2 - W / 2; }
    private int t() { return height / 2 - H / 2; }
    private int x0() { return l() + 22; }
    private int x1() { return l() + W - 22; }
    private int ty() { return t() + 32; }
    private int dy() { return t() + H + 4; }
    private void set(int v) { turns = Math.max(1, Math.min(cap, v)); }
    private void fromMouse(int mx) { set((int) Math.round(1 + Math.max(0, Math.min(1, (mx - x0()) / (double) (x1() - x0()))) * (cap - 1))); }

    private void done() {
        PGNet.CHANNEL.sendToServer(new TransformerWindingPacket(turns, hand));
        mc.displayGuiScreen(null);
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) throws java.io.IOException {
        super.mouseClicked(mx, my, button);
        int y = ty();
        if (my >= y - 4 && my <= y + 8) {
            if (mx >= l() + 6 && mx < x0() - 4) { set(turns - (isShiftKeyDown() ? 10 : 1)); return; }
            if (mx > x1() + 4 && mx <= l() + W - 6) { set(turns + (isShiftKeyDown() ? 10 : 1)); return; }
            if (mx >= x0() && mx <= x1()) { dragging = true; fromMouse(mx); return; }
        }
        if (my > dy() && my < dy() + 14 && Math.abs(mx - width / 2) < 30) done();
    }

    @Override protected void mouseClickMove(int mx, int my, int button, long time) { if (dragging) fromMouse(mx); }
    @Override protected void mouseReleased(int mx, int my, int state) { dragging = false; }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int w = Mouse.getEventDWheel();
        if (w != 0) set(turns + Integer.signum(w) * (isShiftKeyDown() ? 10 : 1));
    }

    @Override
    protected void keyTyped(char c, int key) throws java.io.IOException {
        if (key == org.lwjgl.input.Keyboard.KEY_RETURN) { done(); return; }
        super.keyTyped(c, key);
    }

    private void box(int a, int b, int c, int d, int fill, int edge) { drawRect(a, b, c, d, edge); drawRect(a + 1, b + 1, c - 1, d - 1, fill); }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int l = l(), t = t();
        box(l, t, l + W, t + H, BOARD, EDGE);
        String name = mc.objectMouseOver != null && mc.objectMouseOver.getBlockPos() != null
                ? mc.world.getBlockState(mc.objectMouseOver.getBlockPos()).getBlock().getLocalizedName() : "Transformer";
        int tw = fontRenderer.getStringWidth(name) + 12;
        box(width / 2 - tw / 2, t - 7, width / 2 + tw / 2, t + 7, BRASS_D, BRASS);
        drawCenteredString(fontRenderer, name, width / 2, t - 3, 0xFF2A1E10);
        fontRenderer.drawString(Lang.translate("gui.transformer.turns").string(), l + 8, t + 18, TEXT);
        String v = turns + " / " + cap;
        fontRenderer.drawString(v, l + W - 8 - fontRenderer.getStringWidth(v), t + 18, BRASS);
        int ty = ty(), x0 = x0(), x1 = x1();
        drawRect(x0, ty, x1, ty + 4, TRACK);
        for (int k = 0; k <= 10; k++) { int tx = x0 + (x1 - x0) * k / 10; drawRect(tx, ty - (k % 5 == 0 ? 3 : 1), tx + 1, ty + 5, TICK); }
        int cx = x0 + (int) ((x1 - x0) * (turns - 1) / (double) Math.max(1, cap - 1));
        box(cx - 3, ty - 4, cx + 4, ty + 8, BRASS, 0xFF3A2A14);
        boolean hl = mouseY >= ty - 4 && mouseY <= ty + 8;
        fontRenderer.drawString("<", l + 9, ty - 2, hl && mouseX < x0 ? BRASS : TEXT);
        fontRenderer.drawString(">", l + W - 13, ty - 2, hl && mouseX > x1 ? BRASS : TEXT);
        int dy = dy();
        boolean over = mouseY > dy && mouseY < dy + 14 && Math.abs(mouseX - width / 2) < 30;
        box(width / 2 - 30, dy, width / 2 + 30, dy + 13, over ? BRASS_D : TRACK, BRASS);
        drawCenteredString(fontRenderer, Lang.translate("gui.value_settings.done").string(), width / 2, dy + 3, TEXT);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override public boolean doesGuiPauseGame() { return false; }
}
