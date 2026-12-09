/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.punchcard;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;

/** Punch card editor: 16 rows x 8 bits, click a cell to punch / fill a hole, Save writes the card in the main hand. */
@SideOnly(Side.CLIENT)
public class PunchCardScreen extends GuiScreen {
    private final byte[] data;
    private static final int CELL = 10;

    public PunchCardScreen(ItemStack card) {
        this.data = PunchCardItem.data(card);
    }

    private int left() { return width / 2 - 8 * CELL / 2; }
    private int top() { return height / 2 - 16 * CELL / 2 - 10; }

    @Override
    public void initGui() {
        buttonList.clear();
        buttonList.add(new GuiButton(0, width / 2 - 41, top() + 16 * CELL + 6, 80, 20, Lang.translate("gui.punch_card.save").string()));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if(button.id == 0) {
            PGNet.CHANNEL.sendToServer(new SaveCardPacket(data.clone()));
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws java.io.IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        int col = (mouseX - left()) / CELL, row = (mouseY - top()) / CELL;
        if(mouseX >= left() && mouseY >= top() && col < 8 && row < 16) {
            data[row] ^= (byte) (1 << col);
            mc.player.playSound(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 0.3f, 1.5f);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int l = left(), t = top();
        drawRect(l - 4, t - 4, l + 8 * CELL + 4, t + 16 * CELL + 4, 0xFFE8D9A8);
        for(int r = 0; r < 16; r++)
            for(int c = 0; c < 8; c++) {
                boolean hole = (data[r] & (1 << c)) != 0;
                int x = l + c * CELL, y = t + r * CELL;
                drawRect(x + 2, y + 2, x + CELL - 2, y + CELL - 2, hole ? 0xFF2A2018 : 0xFFC9B98A);
            }
        drawCenteredString(fontRenderer, Lang.translate("gui.punch_card.title").string(), width / 2, t - 16, 0xFFFFFF);
        for(int r = 0; r < 16; r++)
            fontRenderer.drawString(String.valueOf(r), l - 18, t + r * CELL + 1, 0xAAAAAA);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
