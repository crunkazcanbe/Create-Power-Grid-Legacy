/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.client.meters;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.electricity.gauge.EnergyMeterBlockEntity;
import org.patryk3211.powergrid.electricity.gauge.EnergyMeterInteractionPacket;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

import java.util.Arrays;

/** Energy meter readout: five rotating counter dials + 0.1 dial, Wh / kWh switch, reset (upstream EnergyMeterScreen). */
@SideOnly(Side.CLIENT)
public class EnergyMeterScreen extends GuiScreen {
    private static final ResourceLocation BACKGROUND = new ResourceLocation("powergrid", "textures/gui/energy_meter.png");
    private static final int WIDTH = 246, HEIGHT = 98;

    private final EnergyMeterBlockEntity meter;
    private final ItemStack stack;
    private int left, top;

    public EnergyMeterScreen(EnergyMeterBlockEntity meter) {
        this.meter = meter;
        this.stack = new ItemStack(meter.getBlockType());
    }

    @Override
    public void initGui() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        buttonList.clear();
        buttonList.add(new GuiButton(0, left + 7, top + 73, 18, 18, "Wh"));
        buttonList.add(new GuiButton(1, left + 25, top + 73, 18, 18, "k"));
        buttonList.add(new GuiButton(2, left + 185, top + 73, 18, 18, "↺"));
        buttonList.add(new GuiButton(3, left + 213, top + 73, 18, 18, "✔"));
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        switch(b.id) {
            case 0 -> PGNet.CHANNEL.sendToServer(new EnergyMeterInteractionPacket(EnergyMeterInteractionPacket.Action.PRECISION_WH, meter.getPos()));
            case 1 -> PGNet.CHANNEL.sendToServer(new EnergyMeterInteractionPacket(EnergyMeterInteractionPacket.Action.PRECISION_KWH, meter.getPos()));
            case 2 -> PGNet.CHANNEL.sendToServer(new EnergyMeterInteractionPacket(EnergyMeterInteractionPacket.Action.ZERO, meter.getPos()));
            default -> mc.displayGuiScreen(null);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float pt) {
        drawDefaultBackground();
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(BACKGROUND);
        drawTexturedModalRect(left, top, 0, 0, WIDTH, HEIGHT);
        drawCenteredString(fontRenderer, stack.getDisplayName(), left + (WIDTH - 8) / 2, top + 3, 0xFFFFFF);

        int x = 0;
        for(int i = 10000; i >= 1; i /= 10) {
            float angle = getDialAngle(meter.energy, meter.lastEnergy, i, pt);
            GlStateManager.pushMatrix();
            GlStateManager.translate(left + 31 + x + 1.5f, top + 35 + 5.5f, 0);
            GlStateManager.rotate((float) Math.toDegrees(angle), 0, 0, 1);
            GlStateManager.translate(-1.5f, -5.5f, 0);
            mc.getTextureManager().bindTexture(BACKGROUND);
            drawTexturedModalRect(0, 0, 21, 101, 3, 8);
            GlStateManager.popMatrix();
            x += 40;
        }
        GlStateManager.pushMatrix();
        float angle = getDialAngle(meter.energy, meter.lastEnergy, 0.1, pt);
        GlStateManager.translate(left + 217 + 0.5f, top + 53 + 3.5f, 0);
        GlStateManager.rotate((float) Math.toDegrees(angle), 0, 0, 1);
        GlStateManager.translate(-0.5f, -3.5f, 0);
        drawTexturedModalRect(0, 0, 25, 103, 1, 4);
        GlStateManager.popMatrix();

        int indicatorOffset = meter.measurementPrecision ? 9 : 27;
        drawTexturedModalRect(left + indicatorOffset, top + 69, 4, 104, 15, 4);

        super.drawScreen(mouseX, mouseY, pt);

        GlStateManager.pushMatrix();
        GlStateManager.translate(left + 244, top + 65, 0);
        GlStateManager.scale(2, 2, 1);
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack, 0, 0);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();

        if(mouseX >= left + 11 && mouseX < left + 229 && mouseY >= top + 21 && mouseY < top + 64) {
            double processed = Math.round(meter.energy * 10) / 10.0 % 100000;
            drawHoveringText(Arrays.asList(
                    Lang.translate("gui.energy_meter.measured").style(TextFormatting.GRAY).string(),
                    TextFormatting.AQUA + " " + NumberFormats.formatConstant(processed) + (meter.measurementPrecision ? " " : " k") + Unit.ENERGY.string()
            ), mouseX, mouseY);
        } else for(GuiButton b : buttonList) {
            if(b.isMouseOver() && b.id < 3) {
                String key = b.id == 0 ? "gui.energy_meter.wh" : b.id == 1 ? "gui.energy_meter.kwh" : "gui.energy_meter.reset";
                drawHoveringText(Lang.translate(key).string(), mouseX, mouseY);
            }
        }
    }

    /** radians */
    public static float getDialAngle(double energy, double lastEnergy, double multiplier, double partialTick) {
        float rotation = (float) ((energy / multiplier / 10) % 1);
        float prevRotation = (float) ((lastEnergy / multiplier / 10) % 1);
        if(energy > lastEnergy && rotation < prevRotation) rotation += 1;
        if(energy < lastEnergy && rotation > prevRotation) rotation -= 1;
        return (float) (prevRotation * Math.PI * 2 + (rotation * Math.PI * 2 - prevRotation * Math.PI * 2) * partialTick);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
