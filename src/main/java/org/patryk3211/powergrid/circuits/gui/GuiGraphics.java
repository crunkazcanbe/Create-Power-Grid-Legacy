package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 1.20 GuiGraphics stand-in on 1.12 Gui / GlStateManager, so the circuit editor screens port almost line by line. */
@SideOnly(Side.CLIENT)
public final class GuiGraphics {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final PoseStack pose = new PoseStack();

    public static final class PoseStack {
        public void pushPose() { GlStateManager.pushMatrix(); }
        public void popPose() { GlStateManager.popMatrix(); }
        public void translate(double x, double y, double z) { GlStateManager.translate(x, y, z); }
        public void scale(float x, float y, float z) { GlStateManager.scale(x, y, z); }
    }

    public PoseStack pose() { return pose; }

    public int guiWidth() { return new net.minecraft.client.gui.ScaledResolution(mc).getScaledWidth(); }
    public int guiHeight() { return new net.minecraft.client.gui.ScaledResolution(mc).getScaledHeight(); }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        Gui.drawRect(x1, y1, x2, y2, color);
        GlStateManager.color(1, 1, 1, 1);
    }

    public void hLine(int x1, int x2, int y, int color) {
        if (x2 < x1) { int t = x1; x1 = x2; x2 = t; }
        fill(x1, y, x2 + 1, y + 1, color);
    }

    public void vLine(int x, int y1, int y2, int color) {
        if (y2 < y1) { int t = y1; y1 = y2; y2 = t; }
        fill(x, y1 + 1, x + 1, y2, color);
    }

    public void renderOutline(int x, int y, int w, int h, int color) {
        fill(x, y, x + w, y + 1, color);
        fill(x, y + h - 1, x + w, y + h, color);
        fill(x, y + 1, x + 1, y + h - 1, color);
        fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    public void fillGradient(int x1, int y1, int x2, int y2, int c1, int c2) {
        GuiUtils.drawGradientRect(0, x1, y1, x2, y2, c1, c2);
    }

    private void bind(ResourceLocation tex) {
        mc.getTextureManager().bindTexture(tex);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1, 1, 1, 1);
    }

    /** 256x256 texture */
    public void blit(ResourceLocation tex, int x, int y, int u, int v, int w, int h) {
        blit(tex, x, y, u, v, w, h, 256, 256);
    }

    public void blit(ResourceLocation tex, int x, int y, float u, float v, int w, int h, int texW, int texH) {
        bind(tex);
        Gui.drawModalRectWithCustomSizedTexture(x, y, u, v, w, h, texW, texH);
    }

    /** tile the (u, v, uw, vh) region over (x, y, w, h) */
    public void blitRepeating(ResourceLocation tex, int x, int y, int w, int h, int u, int v, int uw, int vh) {
        bind(tex);
        for (int dx = 0; dx < w; dx += uw)
            for (int dy = 0; dy < h; dy += vh)
                Gui.drawModalRectWithCustomSizedTexture(x + dx, y + dy, u, v, Math.min(uw, w - dx), Math.min(vh, h - dy), 256, 256);
    }

    public int drawString(FontRenderer font, String text, int x, int y, int color) { return drawString(font, text, x, y, color, true); }
    public int drawString(FontRenderer font, ITextComponent text, int x, int y, int color) { return drawString(font, text.getFormattedText(), x, y, color, true); }
    public int drawString(FontRenderer font, ITextComponent text, int x, int y, int color, boolean shadow) { return drawString(font, text.getFormattedText(), x, y, color, shadow); }

    public int drawString(FontRenderer font, String text, int x, int y, int color, boolean shadow) {
        if ((color & 0xFC000000) == 0) color |= 0xFF000000;
        int r = font.drawString(text, x, y, color, shadow);
        GlStateManager.color(1, 1, 1, 1);
        return r;
    }

    public void drawCenteredString(FontRenderer font, String text, int x, int y, int color) {
        drawString(font, text, x - font.getStringWidth(text) / 2, y, color, true);
    }

    public void drawCenteredString(FontRenderer font, ITextComponent text, int x, int y, int color) {
        drawCenteredString(font, text.getFormattedText(), x, y, color);
    }

    public void renderItem(ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty()) return;
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.enableDepth();
        mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
    }

    public void renderTooltip(FontRenderer font, ITextComponent text, int x, int y) {
        renderComponentTooltip(font, Collections.singletonList(text), x, y);
    }

    public void renderComponentTooltip(FontRenderer font, List<ITextComponent> lines, int x, int y) {
        List<String> l = new ArrayList<>();
        for (ITextComponent c : lines) l.add(c.getFormattedText());
        renderTooltipStrings(font, l, x, y);
    }

    public void renderTooltipStrings(FontRenderer font, List<String> lines, int x, int y) {
        GuiUtils.drawHoveringText(lines, x, y, guiWidth(), guiHeight(), -1, font);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        var sr = new net.minecraft.client.gui.ScaledResolution(mc);
        int f = sr.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x1 * f, mc.displayHeight - y2 * f, (x2 - x1) * f, (y2 - y1) * f);
    }

    public void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }
}
