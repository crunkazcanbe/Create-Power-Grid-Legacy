/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream HangingWireRenderer (entity renderer) drawn for the world's wire list in RenderWorldLastEvent, plus
 * WirePreview (the wire hanging from the first terminal to the cursor) and the terminal outlines.
 */
package org.patryk3211.powergrid.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.wire.*;

import java.util.HashMap;
import java.util.Map;

@SideOnly(Side.CLIENT)
public final class WireRenderer {
    private static final Map<String, ResourceLocation> TEX = new HashMap<>();

    static ResourceLocation tex(WireType t) {
        return TEX.computeIfAbsent(t.texture, ResourceLocation::new);
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        Entity view = mc.getRenderViewEntity();
        if(world == null || view == null)
            return;
        float pt = e.getPartialTicks();
        double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt;
        double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt;
        double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt;
        var nets = GlobalElectricNetworks.getWorldNetworks(world);

        GlStateManager.pushMatrix();
        GlStateManager.translate(-cx, -cy, -cz);
        GlStateManager.disableCull();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        mc.entityRenderer.enableLightmap();
        double maxD = mc.gameSettings.renderDistanceChunks * 16;
        boolean fancy = mc.gameSettings.fancyGraphics;
        for(WireConnection w : nets.wires.values()) {
            if(w.curve == null || w.origin == null || (world.getTotalWorldTime() + w.id) % 40 == 0)
                w.updateCurve(world);
            double dx = w.origin.x - cx, dz = w.origin.z - cz;
            double d2 = dx * dx + dz * dz;
            if(d2 > maxD * maxD)
                continue;
            float segment = 0.5f;
            boolean simple = !fancy;
            if(ModdedConfigs.client().wireLOD.get()) {
                if(d2 > 64 * 64) { segment = 3.0f; simple = true; }
                else if(d2 > 32 * 32) segment = 1.5f;
            }
            int color = w.color == -1 ? 0xFFFFFF : w.color;
            if(w.temperature > ThermalBehaviour.STANDARD_TEMPERATURE + 60) {   // glowing hot (port extra: shows overheating wires)
                float t = Math.min(1, (w.temperature - ThermalBehaviour.STANDARD_TEMPERATURE - 60) / 100f);
                int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
                color = ((int) (r + (255 - r) * t) << 16) | ((int) (g * (1 - t * 0.6f)) << 8) | (int) (b * (1 - t * 0.8f));
            }
            mc.getTextureManager().bindTexture(tex(w.type));
            drawCurve(world, w.origin, w.curve, color, segment, simple, w.id / 16f);
            if(w.isStringLight())
                drawBulbs(world, w.origin, w.curve, Math.max(w.itemCount, 1), w.pattern, w.glow);
        }
        drawPreview(mc, world, pt);
        mc.entityRenderer.disableLightmap();
        GlStateManager.enableCull();
        GlStateManager.popMatrix();

        drawTerminals(mc, world, cx, cy, cz);
    }

    /** string light bulbs (upstream StringLightCordRenderer): small coloured cubes hanging along the cord, glowing when lit */
    static void drawBulbs(World world, Vec3d pos, CurveParameters rp, int count, @javax.annotation.Nullable int[] pattern, float glow) {
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        GlStateManager.disableTexture2D();
        if(glow > 0.01f) Minecraft.getMinecraft().entityRenderer.disableLightmap();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        int[] i = {0};
        rp.runForPoints(count + 1, (x, y, z) -> {
            int n = i[0]++;
            if(n == 0) return;
            int c = pattern == null || pattern.length == 0 ? 0xFFE9B0 : pattern[(n - 1) % pattern.length];
            float k = 0.35f + 0.65f * glow;
            float r = Math.min(1, (((c >> 16) & 255) * 0.85f + 48) / 255f * k), g = Math.min(1, (((c >> 8) & 255) * 0.85f + 32) / 255f * k), b = Math.min(1, ((c & 255) * 0.7f) / 255f * k);
            double cx = pos.x + x, cy = pos.y + y - 0.65 / 16, cz = pos.z + z, h = 1 / 16.0;
            cube(buf, cx - h, cy - 2 * h, cz - h, cx + h, cy, cz + h, r, g, b);
        });
        tes.draw();
        if(glow > 0.01f) Minecraft.getMinecraft().entityRenderer.enableLightmap();
        GlStateManager.enableTexture2D();
    }

    private static void cube(BufferBuilder b, double x0, double y0, double z0, double x1, double y1, double z1, float r, float g, float bl) {
        double[][] f = {
                {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1},
                {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
                {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}};
        float[] shade = {1f, .5f, .8f, .8f, .6f, .6f};
        for(int i = 0; i < 6; i++)
            for(int v = 0; v < 4; v++)
                b.pos(f[i][v * 3], f[i][v * 3 + 1], f[i][v * 3 + 2]).color(r * shade[i], g * shade[i], bl * shade[i], 1f).endVertex();
    }

    static void drawCurve(World world, Vec3d pos, CurveParameters rp, int color, float segmentSize, boolean simple, float thicknessOffset) {
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        float r = ((color >> 16) & 255) / 255f, g = ((color >> 8) & 255) / 255f, b = (color & 255) / 255f;
        rp.runForSegments((x1, y1, z1, x2, y2, z2, offset, length) -> {
            BlockPos bp = new BlockPos((x1 + x2) * 0.5 + pos.x, (y1 + y2) * 0.5 + pos.y, (z1 + z2) * 0.5 + pos.z);
            int sky = world.getLightFor(EnumSkyBlock.SKY, bp), block = world.getLightFor(EnumSkyBlock.BLOCK, bp);
            int lu = block << 4, lv = sky << 4;
            segment(buf, x1 + pos.x, y1 + pos.y, z1 + pos.z, x2 + pos.x, y2 + pos.y, z2 + pos.z, rp.cross1, rp.cross2,
                    r, g, b, lu, lv, rp.thickness, thicknessOffset, (float) length, (float) offset, simple);
        }, segmentSize);
        tes.draw();
    }

    private static void segment(BufferBuilder buf, double x1, double y1, double z1, double x2, double y2, double z2, Vec3d c1, Vec3d c2,
                                float r, float g, float b, int lu, int lv, float th, float thOff, float len, float off, boolean simple) {
        if(simple) {
            quad(buf, x1 + c1.x, y1 + c1.y, z1 + c1.z, x1 - c1.x, y1 - c1.y, z1 - c1.z, x2 + c1.x, y2 + c1.y, z2 + c1.z, x2 - c1.x, y2 - c1.y, z2 - c1.z, r, g, b, lu, lv, th, thOff, len, off);
            quad(buf, x1 + c2.x, y1 + c2.y, z1 + c2.z, x1 - c2.x, y1 - c2.y, z1 - c2.z, x2 + c2.x, y2 + c2.y, z2 + c2.z, x2 - c2.x, y2 - c2.y, z2 - c2.z, r, g, b, lu, lv, th, thOff, len, off);
        } else {
            quad(buf, x1 + c1.x, y1 + c1.y, z1 + c1.z, x1 - c2.x, y1 - c2.y, z1 - c2.z, x2 + c1.x, y2 + c1.y, z2 + c1.z, x2 - c2.x, y2 - c2.y, z2 - c2.z, r * .8f, g * .8f, b * .8f, lu, lv, th, thOff, len, off);
            quad(buf, x1 - c1.x, y1 - c1.y, z1 - c1.z, x1 + c2.x, y1 + c2.y, z1 + c2.z, x2 - c1.x, y2 - c1.y, z2 - c1.z, x2 + c2.x, y2 + c2.y, z2 + c2.z, r * .8f, g * .8f, b * .8f, lu, lv, th, thOff, len, off);
            quad(buf, x1 + c2.x, y1 + c2.y, z1 + c2.z, x1 + c1.x, y1 + c1.y, z1 + c1.z, x2 + c2.x, y2 + c2.y, z2 + c2.z, x2 + c1.x, y2 + c1.y, z2 + c1.z, r, g, b, lu, lv, th, thOff, len, off);
            quad(buf, x1 - c2.x, y1 - c2.y, z1 - c2.z, x1 - c1.x, y1 - c1.y, z1 - c1.z, x2 - c2.x, y2 - c2.y, z2 - c2.z, x2 - c1.x, y2 - c1.y, z2 - c1.z, r * .6f, g * .6f, b * .6f, lu, lv, th, thOff, len, off);
        }
    }

    private static void quad(BufferBuilder buf, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4,
                             float r, float g, float b, int lu, int lv, float vLen, float v0, float uLen, float u0) {
        buf.pos(x1, y1, z1).tex(u0, v0).color(r, g, b, 1f).lightmap(lv, lu).endVertex();
        buf.pos(x2, y2, z2).tex(u0, v0 + vLen).color(r, g, b, 1f).lightmap(lv, lu).endVertex();
        buf.pos(x4, y4, z4).tex(u0 + uLen, v0 + vLen).color(r, g, b, 1f).lightmap(lv, lu).endVertex();
        buf.pos(x3, y3, z3).tex(u0 + uLen, v0).color(r, g, b, 1f).lightmap(lv, lu).endVertex();
    }

    /** upstream WirePreview: the wire from the first chosen terminal to where the player looks */
    private static void drawPreview(Minecraft mc, World world, float pt) {
        ItemStack stack = mc.player.getHeldItemMainhand();
        if(!(stack.getItem() instanceof WireItem item) || !stack.hasTagCompound() || !stack.getTagCompound().hasKey("Connection"))
            return;
        var first = IWireEndpoint.deserialize(stack.getTagCompound().getCompoundTag("Connection"));
        if(first == null)
            return;
        Vec3d t1 = first.getExactPosition(world);
        Vec3d t2;
        RayTraceResult hit = mc.objectMouseOver;
        if(hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) {
            t2 = hit.hitVec;
            var state = world.getBlockState(hit.getBlockPos()).getActualState(world, hit.getBlockPos());
            if(state.getBlock() instanceof IElectric el) {
                var p = hit.getBlockPos();
                int i = el.terminalIndexAt(state, hit.hitVec.subtract(p.getX(), p.getY(), p.getZ()));
                if(i >= 0) t2 = IElectric.getTerminalPos(world, p, i);
            }
        } else {
            Vec3d eye = mc.player.getPositionEyes(pt);
            t2 = eye.add(mc.player.getLook(pt).scale(4));
        }
        if(t1.distanceTo(t2) < 0.05)
            return;
        boolean tooLong = t1.distanceTo(t2) > item.type.maximumLength;
        mc.getTextureManager().bindTexture(tex(item.type));
        var curve = new CurveParameters(t1, t2, item.type.horizontalCoefficient, item.type.verticalCoefficient, item.type.wireThickness);
        drawCurve(world, new Vec3d((t1.x + t2.x) * 0.5, t1.y, (t1.z + t2.z) * 0.5), curve, tooLong ? 0xFF5050 : 0xC0FFC0, 0.5f, false, 0);
    }

    /** terminal outlines (upstream IDecoratedTerminal overlay) while holding a wire / multimeter and looking at an electric block */
    private static void drawTerminals(Minecraft mc, World world, double cx, double cy, double cz) {
        ItemStack stack = mc.player.getHeldItemMainhand();
        if(!(stack.getItem() instanceof WireItem) && !(stack.getItem() instanceof org.patryk3211.powergrid.equipment.MultimeterItem))
            return;
        RayTraceResult hit = mc.objectMouseOver;
        if(hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK)
            return;
        BlockPos p = hit.getBlockPos();
        var state = world.getBlockState(p).getActualState(world, p);
        if(!(state.getBlock() instanceof IElectric el))
            return;
        int looked = el.terminalIndexAt(state, hit.hitVec.subtract(p.getX(), p.getY(), p.getZ()));
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.glLineWidth(2.0F);
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        for(int i = 0; i < el.terminalCount(); i++) {
            var t = el.terminal(state, i);
            if(!(t instanceof IDecoratedTerminal dt))
                continue;
            AxisAlignedBB bb = dt.getOutline().offset(p).offset(-cx, -cy, -cz).grow(0.002);
            int c = dt.getColor();
            float a = i == looked ? 1f : 0.45f;
            RenderGlobal.drawSelectionBoundingBox(bb, ((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, a);
        }
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }
}
