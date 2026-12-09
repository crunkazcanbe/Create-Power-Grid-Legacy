package org.patryk3211.powergrid.client.lights;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.electricity.sparkgap.SparkGapBlock;
import org.patryk3211.powergrid.electricity.sparkgap.SparkGapBlockEntity;

import java.util.Random;

/** upstream SparkGapRenderer (two arms moved apart by the setting) + the arc (upstream ZapParticle) drawn as a jagged line */
@SideOnly(Side.CLIENT)
public class SparkGapRenderer extends TileEntitySpecialRenderer<SparkGapBlockEntity> {
    private final Random rand = new Random();

    @Override
    public void render(SparkGapBlockEntity te, double x, double y, double z, float pt, int destroyStage, float alpha) {
        var state = te.getBlockState();
        if(state == null || !(state.getBlock() instanceof SparkGapBlock) || te.setting == null)
            return;
        boolean axisX = state.getValue(SparkGapBlock.HORIZONTAL_AXIS) == EnumFacing.Axis.X;
        float offset = te.setting.getValue() / 18f * (1.5f / 18f);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        if(axisX) PGRender.rotateCentered(0, 90);
        for(int i = 0; i < 2; i++) {
            GlStateManager.pushMatrix();
            if(i == 1) PGRender.rotateCentered(0, 180);
            GlStateManager.translate(0, 0, -offset);
            PGRender.draw("spark_gap/arm", te.getWorld(), te.getPos());
            GlStateManager.popMatrix();
        }
        if(te.isSparking()) {
            double z0 = 7.5 / 16 - offset, z1 = 8.5 / 16 + offset, yy = 6 / 16.0;
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            GlStateManager.glLineWidth(3f);
            Tessellator t = Tessellator.getInstance();
            BufferBuilder b = t.getBuffer();
            b.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            int seg = 5;
            for(int s = 0; s <= seg; s++) {
                double f = (double) s / seg;
                double j = s == 0 || s == seg ? 0 : (rand.nextDouble() - .5) * .06;
                b.pos(.5 + j, yy + (s == 0 || s == seg ? 0 : (rand.nextDouble() - .5) * .06), z0 + (z1 - z0) * f).color(0.7f, 0.85f, 1f, 1f).endVertex();
            }
            t.draw();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.enableTexture2D();
        }
        GlStateManager.popMatrix();
    }
}
