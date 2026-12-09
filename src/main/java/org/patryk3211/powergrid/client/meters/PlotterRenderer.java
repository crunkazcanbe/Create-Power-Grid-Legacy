/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.client.meters;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import nl.melonstudios.create.tesr.TESRKineticBase;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.kinetics.plotter.PlotterBlock;
import org.patryk3211.powergrid.kinetics.plotter.PlotterBlockEntity;

/** shaft, recording pointer, viewer glass, paper and the recorded trace (upstream PlotterRenderer) */
@SideOnly(Side.CLIENT)
public class PlotterRenderer extends TESRKineticBase<PlotterBlockEntity> {
    public static final float TIME_SPAN = 9.5f / 16;
    public static final float VOLTAGE_SPAN = 11.5f / 16;
    private static final Vec3d GRAPH_ORIGIN = new Vec3d(8.0 / 16.0, 16.2 / 16.0, 13.0 / 16.0);
    private static final float GRAPH_ROTATION_X = -112.5f;

    public static final String POINTER = PGRender.partial("plotter_pointer", "powergrid:block/plotter/pointer");
    public static final String PAPER = PGRender.partial("plotter_paper", "powergrid:block/plotter/paper");
    public static final String VIEWER = PGRender.partial("plotter_viewer", "powergrid:block/plotter/viewer");

    /** world position of a point on the chart (t 0..1 along time, v -1..1) */
    public static Vec3d graphPoint(float t, float v, BlockPos pos, EnumFacing facing) {
        double a = Math.toRadians(GRAPH_ROTATION_X);
        double lx = v * VOLTAGE_SPAN * 0.5f, ly = t * TIME_SPAN;
        Vec3d out = new Vec3d(lx + GRAPH_ORIGIN.x, ly * Math.cos(a) + GRAPH_ORIGIN.y, ly * Math.sin(a) + GRAPH_ORIGIN.z);
        out = switch(facing) {
            case SOUTH -> new Vec3d(1 - out.x, out.y, 1 - out.z);
            case EAST -> new Vec3d(1 - out.z, out.y, out.x);
            case WEST -> new Vec3d(out.z, out.y, 1 - out.x);
            default -> out;
        };
        return out.add(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    protected void render(PlotterBlockEntity be, float pt, float alpha) {
        var state = be.getWorld().getBlockState(be.getPos());
        if(!(state.getBlock() instanceof PlotterBlock block)) return;
        var facing = state.getValue(PlotterBlock.HORIZONTAL_FACING);
        spinShaft(be, pt, block.getRotationAxis(state));

        var world = be.getWorld();
        var pos = be.getPos();
        GlStateManager.pushMatrix();
        PGRender.rotateCentered(CRTRenderer.horizontalAngle(facing), EnumFacing.Axis.Y);
        GlStateManager.translate((be.prevHeadPosition + (be.headPosition - be.prevHeadPosition) * pt) * VOLTAGE_SPAN * 0.5f, 0, 0);
        PGRender.draw(POINTER, world, pos);
        GlStateManager.popMatrix();

        GlStateManager.pushMatrix();
        PGRender.rotateCentered(CRTRenderer.horizontalAngle(facing), EnumFacing.Axis.Y);
        PGRender.draw(VIEWER, world, pos);
        GlStateManager.popMatrix();

        // ponytail: static paper; upstream scrolls the paper texture with the shaft (sprite shift), add a UV-shifted quad if wanted
        GlStateManager.pushMatrix();
        PGRender.rotateCentered(CRTRenderer.horizontalAngle(facing.getOpposite()), EnumFacing.Axis.Y);
        GlStateManager.translate(0, 1 / 64f, 0);
        PGRender.draw(PAPER, world, pos);
        GlStateManager.popMatrix();

        // the trace
        GlStateManager.pushMatrix();
        GlStateManager.translate(.5, .5, .5);
        GlStateManager.rotate((float) Math.toDegrees(0.5f * Math.PI * (2 - facing.getHorizontalIndex())), 0, 1, 0);
        GlStateManager.translate(-.5, -.5, -.5);
        GlStateManager.translate(GRAPH_ORIGIN.x, GRAPH_ORIGIN.y, GRAPH_ORIGIN.z);
        GlStateManager.rotate(GRAPH_ROTATION_X, 1, 0, 0);
        GlStateManager.scale(VOLTAGE_SPAN * 0.5f, TIME_SPAN, 1);
        int len = be.sampleBuffer.length;
        if(be.getAnimationSpeed() != 0 && len > 0)
            GlStateManager.translate(0, -1.0f / len * pt, 0);
        float[] c = be.color.getColorComponentValues();
        float r = (c[0] * 160 + 16) / 255f, g = (c[1] * 160 + 16) / 255f, b = (c[2] * 160 + 16) / 255f;
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        float yPrev = 0;
        for(int i = 0; i < len; ++i) {
            float y = Math.max(-1, Math.min(1, be.sampleBuffer[(be.head + i) % len]));
            if(i == 0) {
                yPrev = y;
                continue;
            }
            float height = Math.max(1.0f / len, 0.0025f);
            float x2 = (float) i / len;
            float x1 = x2 - height;
            float thickness = 1 / 32f + Math.abs(y - yPrev) * 0.5f;
            float yMid = (yPrev + y) * 0.5f;
            y = yPrev = yMid;
            buf.pos(yPrev - thickness, x1, 0).color(r, g, b, 1f).endVertex();
            buf.pos(yPrev + thickness, x1, 0).color(r, g, b, 1f).endVertex();
            buf.pos(y + thickness, x2, 0).color(r, g, b, 1f).endVertex();
            buf.pos(y - thickness, x2, 0).color(r, g, b, 1f).endVertex();
            yPrev = y;
        }
        tes.draw();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
        rebindTex();
    }
}
