/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 * Port: upstream opens Create's value settings board (one "Position" row, one step per detent, live selection while the
 * cursor moves, spring-return detents fall back when the board closes). Create Legacy+ has no such board, so it is drawn
 * here the way Power Grid Legacy draws its value boards (GuiValueSettings): brass title tab, track with a tick per detent,
 * cursor; the position under the mouse is switched to live; releasing the use button (or a click / Esc) closes it.
 */
package com.feb.moregrid.component.rotary;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.network.UpdateComponentBiPacket;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.network.PGNet;

@SideOnly(Side.CLIENT)
public final class RotarySwitchScreen extends GuiScreen {
    private static final int W = 220, H = 62, BOARD = 0xE0221B16, EDGE = 0xFF8A6A3E, BRASS = 0xFFD6A855, BRASS_D = 0xFF9C7433,
            TRACK = 0xFF3B3129, TICK = 0xFF6E5B45, TEXT = 0xFFEEDFC0;

    private final CircuitBoardBlockEntity be;
    private final PlacedComponent placed;
    private final boolean openedWithUseHeld;
    private int lastValue;
    private boolean cursorSettled;

    RotarySwitchScreen(CircuitBoardBlockEntity be, PlacedComponent placed) {
        this.be = be;
        this.placed = placed;
        this.lastValue = RotarySwitchComponent.position(placed);
        this.openedWithUseHeld = Mouse.isButtonDown(1);
    }

    private int detents() { return placed.get(RotarySwitchComponent.LAYOUT).detents(); }
    private int left() { return width / 2 - W / 2; }
    private int top() { return height / 2 - H / 2; }
    private int x0() { return left() + 26; }
    private int x1() { return left() + W - 26; }

    private int detentX(int d) {
        int n = detents();
        return n <= 1 ? (x0() + x1()) / 2 : x0() + (x1() - x0()) * d / (n - 1);
    }

    private int closestDetent(int mx) {
        int best = 0;
        for (int d = 1; d < detents(); d++)
            if (Math.abs(detentX(d) - mx) < Math.abs(detentX(best) - mx)) best = d;
        return best;
    }

    private void box(int x0, int y0, int x1, int y1, int fill, int edge) {
        drawRect(x0, y0, x1, y1, edge);
        drawRect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int hovered = closestDetent(mouseX);
        if (!cursorSettled) {
            cursorSettled = hovered == lastValue;
        } else if (hovered != lastValue) {
            lastValue = hovered;
            select(be, placed, hovered);
        }

        int l = left(), t = top();
        box(l, t, l + W, t + H, BOARD, EDGE);
        String title = I18n.format("moregrid.gui.rotary_switch.title");
        int tw = fontRenderer.getStringWidth(title) + 12;
        box(width / 2 - tw / 2, t - 7, width / 2 + tw / 2, t + 7, BRASS_D, BRASS);
        drawCenteredString(fontRenderer, title, width / 2, t - 3, 0xFF2A1E10);

        int y = t + 12;
        fontRenderer.drawString(I18n.format("moregrid.gui.rotary_switch.position"), l + 8, y, TEXT);
        int current = RotarySwitchComponent.position(placed);
        String v = RotarySwitchComponent.positionName(placed, current);
        fontRenderer.drawString(v, l + W - 8 - fontRenderer.getStringWidth(v), y, BRASS);

        int ty = y + 16;
        drawRect(x0(), ty, x1(), ty + 4, TRACK);
        for (int d = 0; d < detents(); d++) {
            int tx = detentX(d);
            drawRect(tx, ty - 3, tx + 1, ty + 7, TICK);
            String name = RotarySwitchComponent.positionName(placed, d);
            drawCenteredString(fontRenderer, name, tx, ty + 10, d == current ? BRASS : TEXT);
        }
        int cx = detentX(current);
        box(cx - 3, ty - 4, cx + 4, ty + 8, BRASS, 0xFF3A2A14);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void updateScreen() {
        if (openedWithUseHeld && !Mouse.isButtonDown(1)) mc.displayGuiScreen(null);
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        mc.displayGuiScreen(null);
    }

    @Override
    public void onGuiClosed() {
        int current = RotarySwitchComponent.position(placed);
        select(be, placed, placed.get(RotarySwitchComponent.LAYOUT).springReturn(current));
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    private static void select(CircuitBoardBlockEntity be, PlacedComponent placed, int detent) {
        if (RotarySwitchComponent.position(placed) == detent) {
            return;
        }
        placed.set(RotarySwitchComponent.POSITION, detent);
        placed.stateUpdated();
        PGNet.CHANNEL.sendToServer(new UpdateComponentBiPacket(be, placed, RotarySwitchComponent.POSITION));
    }
}
