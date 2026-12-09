/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.client.meters;

import net.minecraft.block.state.IBlockState;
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
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.crt.CRTBlock;
import org.patryk3211.powergrid.electricity.crt.CRTBlockEntity;

/** CRT screen: background panel + the beam trace drawn additively with fading persistence (upstream CRTRenderer). */
@SideOnly(Side.CLIENT)
public class CRTRenderer extends TileEntitySpecialRenderer<CRTBlockEntity> {
    private static final float CRT_SPAN = 7.5f / 16f;
    public static final String CRT_BACKGROUND = PGRender.partial("crt_background", "powergrid:block/crt_background");

    private static float zDepth() {
        return ModdedConfigs.client().crtZDepth.getF();
    }

    /** Flywheel AngleHelper#horizontalAngle */
    static float horizontalAngle(EnumFacing f) {
        float a = f.getHorizontalAngle();
        return f.getAxis() == EnumFacing.Axis.X ? -a : a;
    }

    private BufferBuilder buf;
    private float R, G, B;
    private float zd;

    @Override
    public void render(CRTBlockEntity be, double x, double y, double z, float pt, int destroyStage, float alpha) {
        IBlockState state = be.getWorld().getBlockState(be.getPos());
        if(!(state.getBlock() instanceof CRTBlock)) return;
        var facing = state.getValue(CRTBlock.HORIZONTAL_FACING);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.pushMatrix();
        PGRender.rotateCentered(horizontalAngle(facing.getOpposite()), EnumFacing.Axis.Y);
        PGRender.draw(CRT_BACKGROUND, be.getWorld(), be.getPos());
        GlStateManager.popMatrix();

        float[] color = be.getColor().getColorComponentValues();
        R = color[0]; G = color[1]; B = color[2];
        zd = zDepth();

        GlStateManager.translate(.5, .5, .5);
        GlStateManager.rotate((float) Math.toDegrees(0.5f * Math.PI * (2 - facing.getHorizontalIndex())), 0, 1, 0);
        GlStateManager.translate(-.5, -.5, -.5);
        GlStateManager.translate(0.5f, 0.375f, 1 / 32f + zd * 0.5f);
        GlStateManager.scale(CRT_SPAN * 0.5f, CRT_SPAN * 0.5f, 1);

        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        Tessellator tes = Tessellator.getInstance();
        buf = tes.getBuffer();
        buf.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);

        float x1 = 0, y1 = 0, b1 = 0;
        final float size = ModdedConfigs.client().crtDotSize.getF();
        final float persistence = ModdedConfigs.client().crtTracePersistence.getF();
        for(int i = 0; i < be.brightness.length - 1; ++i) {
            int i1 = (i + be.head + 1) % be.brightness.length;
            var x2 = be.xPoints[i1];
            var y2 = be.yPoints[i1];
            var b2 = be.brightness[i1] * (float) (1 - Math.exp(-i * persistence));

            var nx = x2 - x1;
            var ny = y2 - y1;
            var snx = Math.signum(nx);
            var sny = Math.signum(ny);

            if(i == 0 || (Math.abs(nx) < 1e-3f && Math.abs(ny) < 1e-3f)) {
                p(x2 - size, y2 - size, b2, i); p(x2 - size, y2 + size, b2, i); p(x2 + size, y2 + size, b2, i);
                p(x2 + size, y2 - size, b2, i); p(x2 - size, y2 - size, b2, i); p(x2 + size, y2 + size, b2, i);
            } else if(Math.abs(nx) < 1e-3f) {
                p(x2 - size, y1 + size * sny, b1, i - 1); p(x2 + size, y1 + size * sny, b1, i - 1); p(x2 + size, y2 + size * sny, b2, i);
                p(x2 - size, y2 + size * sny, b2, i); p(x2 + size, y2 + size * sny, b2, i); p(x2 - size, y1 + size * sny, b1, i - 1);
            } else if(Math.abs(ny) < 1e-3f) {
                p(x1 + size * snx, y2 - size, b1, i - 1); p(x1 + size * snx, y2 + size, b1, i - 1); p(x2 + size * snx, y2 + size, b2, i);
                p(x2 + size * snx, y2 - size, b2, i); p(x1 + size * snx, y2 - size, b1, i - 1); p(x2 + size * snx, y2 + size, b2, i);
            } else {
                var mainX1 = x1 + size * snx;
                var mainY1 = y1 + size * sny;
                var mainX2 = x2 - size * snx;
                var mainY2 = y2 - size * sny;
                var leftX1 = mainX1 - size * 2 * snx;
                var topY2 = mainY2 + size * 2 * sny;
                var bottomY1 = mainY1 - size * 2 * sny;
                var rightX2 = mainX2 + size * 2 * snx;
                var xInside = (mainX2 - mainX1) * snx < 0;
                var yInside = (mainY2 - mainY1) * sny < 0;
                if(xInside && yInside) {
                    p(leftX1, mainY1, b1, i - 1); p(mainX1, mainY1, b1, i - 1); p(mainX2, topY2, b2, i);
                    p(mainX1, mainY1, b1, i - 1); p(mainX2, topY2, b2, i); p(rightX2, topY2, b2, i);
                    p(mainX1, mainY1, b1, i - 1); p(rightX2, mainY2, b2, i); p(rightX2, topY2, b2, i);
                    p(mainX1, mainY1, b1, i - 1); p(mainX1, bottomY1, b1, i - 1); p(rightX2, mainY2, b2, i);
                } else {
                    p(x2 - size, y2 - size, b2, i); p(x2 - size, y2 + size, b2, i); p(x2 + size, y2 + size, b2, i);
                    p(x2 + size, y2 - size, b2, i); p(x2 - size, y2 - size, b2, i); p(x2 + size, y2 + size, b2, i);
                    if(yInside) {
                        p(mainX2, topY2, b2, i); p(mainX1, mainY1, b1, i - 1); p(leftX1, mainY1, b1, i - 1);
                        p(mainX2, mainY2, b2, i); p(mainX1, mainY1, b1, i - 1); p(mainX2, topY2, b2, i);
                    } else {
                        p(mainX2, topY2, b2, i); p(mainX2, mainY2, b2, i); p(leftX1, mainY1, b1, i - 1);
                        p(mainX2, mainY2, b2, i); p(mainX1, mainY1, b1, i - 1); p(leftX1, mainY1, b1, i - 1);
                    }
                    if(xInside) {
                        p(mainX1, mainY1, b1, i - 1); p(mainX2, mainY2, b2, i); p(rightX2, mainY2, b2, i);
                        p(rightX2, mainY2, b2, i); p(mainX1, mainY1, b1, i - 1); p(mainX1, bottomY1, b1, i - 1);
                    } else {
                        p(mainX1, mainY1, b1, i - 1); p(mainX2, mainY2, b2, i); p(mainX1, bottomY1, b1, i - 1);
                        p(mainX2, mainY2, b2, i); p(rightX2, mainY2, b2, i); p(mainX1, bottomY1, b1, i - 1);
                    }
                }
            }
            x1 = x2;
            y1 = y2;
            b1 = b2;
        }
        tes.draw();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private void p(float x, float y, float b, int z) {
        b = Math.min(b, 1f);
        buf.pos(x, y, -z * zd).color(R * b, G * b, B * b, 1f).endVertex();
    }
}
