/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.client.meters;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.patryk3211.powergrid.electricity.info.customdisplay.CustomDisplayBehaviour;
import org.patryk3211.powergrid.electricity.info.customdisplay.SetCustomDisplayPacket;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import java.io.IOException;

/** Formula / unit / prefix editor for meter readouts (upstream CustomDisplayScreen, gui/custom_display.png). */
@SideOnly(Side.CLIENT)
public class CustomDisplayScreen extends GuiScreen {
    private static final ResourceLocation TEXTURE = new ResourceLocation("powergrid", "textures/gui/custom_display.png");
    private static final int WIDTH = 180, HEIGHT = 107;

    private final BlockPos pos;
    private final ItemStack stack;
    private String expression;
    private Unit unit;
    private String unitStr;
    private boolean prefixes;

    private GuiTextField equationField, unitField;
    private int left, top;

    public CustomDisplayScreen(BlockPos pos, CustomDisplayBehaviour b, ItemStack stack) {
        this.pos = pos;
        this.stack = stack;
        this.expression = b.getEquation();
        this.unit = b.getUnit();
        this.unitStr = b.unitStr;
        this.prefixes = b.usesPrefixes();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        equationField = new GuiTextField(0, fontRenderer, left + 42, top + 31, 114, 9);
        equationField.setEnableBackgroundDrawing(false);
        equationField.setMaxStringLength(100);
        equationField.setText(expression);
        equationField.setFocused(true);
        unitField = new GuiTextField(1, fontRenderer, left + 42, top + 53, 76, 9);
        unitField.setEnableBackgroundDrawing(false);
        unitField.setMaxStringLength(SetCustomDisplayPacket.MAX_UNIT_STR_LENGTH);
        unitField.setText(unit != null ? unit.string() : unitStr == null ? "" : unitStr);
        buttonList.clear();
        buttonList.add(new GuiButton(1, left + 120, top + 50, 16, 14, "▶"));
        buttonList.add(new GuiButton(2, left + 139, top + 48, 18, 18, "k"));
        buttonList.add(new GuiButton(3, left + 147, top + 83, 18, 18, "✔"));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if(button.id == 1) {   // cycle through the standard units
            int next = unit == null ? 0 : (unit.ordinal() + 1) % Unit.values().length;
            unit = Unit.values()[next];
            unitStr = null;
            unitField.setText(unit.string());
        } else if(button.id == 2) {
            prefixes = !prefixes;
        } else if(button.id == 3) {
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if(key == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(null); return; }
        if(equationField.textboxKeyTyped(c, key)) { expression = equationField.getText(); return; }
        if(unitField.textboxKeyTyped(c, key)) {
            unit = null;
            for(Unit u : Unit.values()) if(u.string().equals(unitField.getText())) unit = u;
            unitStr = unit == null ? unitField.getText() : null;
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) throws IOException {
        super.mouseClicked(mx, my, button);
        equationField.mouseClicked(mx, my, button);
        unitField.mouseClicked(mx, my, button);
    }

    @Override
    public void updateScreen() {
        equationField.updateCursorCounter();
        unitField.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(TEXTURE);
        drawTexturedModalRect(left, top, 0, 0, WIDTH, HEIGHT);
        drawCenteredString(fontRenderer, Lang.translate("gui.custom_display.title").string(), left + WIDTH / 2, top + 3, 0xFFFFFF);
        equationField.drawTextBox();
        unitField.drawTextBox();
        super.drawScreen(mouseX, mouseY, partialTicks);
        if(prefixes) drawRect(left + 139, top + 66, left + 157, top + 69, 0xFF40C040);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left + 180, top + 75, 0);
        GlStateManager.scale(2, 2, 1);
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack, 0, 0);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
        if(mouseX >= left + 15 && mouseX < left + 33 && mouseY >= top + 26 && mouseY < top + 44)
            drawHoveringText(Lang.translate("gui.custom_display.expr").string(), mouseX, mouseY);
        else if(mouseX >= left + 15 && mouseX < left + 33 && mouseY >= top + 48 && mouseY < top + 66)
            drawHoveringText(Lang.translate("gui.custom_display.unit").string(), mouseX, mouseY);
        else if(mouseX >= left + 139 && mouseX < left + 157 && mouseY >= top + 48 && mouseY < top + 66)
            drawHoveringText(Lang.translate("gui.custom_display.prefix").string(), mouseX, mouseY);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        PGNet.CHANNEL.sendToServer(new SetCustomDisplayPacket(pos, expression, prefixes, unit, unitStr));
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
