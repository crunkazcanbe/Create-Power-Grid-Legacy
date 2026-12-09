/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream bakes traces, pads and component models into the board's block model (CircuitBoardModel) and draws the
 * animated parts in CircuitBoardRenderer; the port draws both in this tile entity renderer (the plate stays a block model).
 */
package org.patryk3211.powergrid.circuits.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.components.ComponentModels;
import org.patryk3211.powergrid.circuits.components.IRenderedComponent;
import org.patryk3211.powergrid.circuits.components.properties.Orientation;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;

import static org.patryk3211.powergrid.circuits.schematic.CircuitLayer.GRID_TO_GRID_SCALE;

@SideOnly(Side.CLIENT)
public class CircuitBoardRenderer extends TileEntitySpecialRenderer<CircuitBoardBlockEntity> {
    public static final ResourceLocation TRACE = new ResourceLocation("powergrid", "block/circuit_board_trace");
    public static final ResourceLocation PAD = new ResourceLocation("powergrid", "block/circuit_board_pad");
    private static TextureAtlasSprite traceSprite, padSprite;
    private static final GuiGraphics.PoseStack POSE = new GuiGraphics.PoseStack();

    public static final class Sprites {
        @SubscribeEvent
        public void stitch(TextureStitchEvent.Pre e) {
            traceSprite = e.getMap().registerSprite(TRACE);
            padSprite = e.getMap().registerSprite(PAD);
        }
    }

    @Override
    public void render(CircuitBoardBlockEntity be, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        var world = be.getWorld();
        var state = world.getBlockState(be.getPos());
        if(!(state.getBlock() instanceof CircuitBoardBlock))
            return;
        var schematic = be.getSchematic();
        Minecraft mc = Minecraft.getMinecraft();
        int light = world.getCombinedLight(be.getPos(), 0);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.translate(.5, .5, .5);
        GlStateManager.rotate(CircuitBoardBlock.getAngleY(state), 0, 1, 0);
        GlStateManager.rotate(CircuitBoardBlock.getAngleX(state), 1, 0, 0);
        GlStateManager.translate(-.5, -.5, -.5);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.color(1, 1, 1, 1);

        GlStateManager.disableCull();
        drawTraces(schematic);
        GlStateManager.enableCull();

        // components (upstream: baked into the block model with the same transforms)
        for(var placed : schematic.components()) {
            if(placed.component instanceof IRenderedComponent rendered && !rendered.emitBaked())
                continue;
            var model = ComponentModels.getModel(placed);
            GlStateManager.pushMatrix();
            GlStateManager.translate(placed.x / 16f, 2 / 16f, placed.y / 16f);
            if(placed.has(Orientation.PROPERTY)) {
                var orientation = placed.get(Orientation.PROPERTY);
                var footprint = placed.component.footprint(placed);
                switch(orientation) {
                    case DOWN -> GlStateManager.translate(footprint.getOriginalHeight() / 16f, 0, 0);
                    case LEFT -> GlStateManager.translate(footprint.getOriginalWidth() / 16f, 0, footprint.getOriginalHeight() / 16f);
                    case UP -> GlStateManager.translate(0, 0, footprint.getOriginalWidth() / 16f);
                    default -> { }
                }
                GlStateManager.rotate(orientation.ordinal() * 90f, 0, 1, 0);
            }
            float b = placed.destroyed ? 0.25f : 1f;
            mc.getBlockRendererDispatcher().getBlockModelRenderer().renderModelBrightnessColor(model, 1, b, b, b);
            GlStateManager.popMatrix();
        }

        // animated / glowing parts
        for(var placed : be.getComponents(IRenderedComponent.class)) {
            if(placed.destroyed)
                continue;
            GlStateManager.pushMatrix();
            GlStateManager.translate(placed.x / 16f, 2 / 16f, placed.y / 16f);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
            ((IRenderedComponent) placed.component).render(be, placed, partialTicks, POSE, null, light, 0);
            GlStateManager.popMatrix();
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.color(1, 1, 1, 1);
        }
        RenderHelper.enableStandardItemLighting();
        GlStateManager.popMatrix();
    }

    private static void drawTraces(CircuitSchematic schematic) {
        if(traceSprite == null || padSprite == null)
            return;
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        float h = 2.05f / 16f;
        for(var area : schematic.calculateAreas(CircuitSchematic.Layer.FRONT)) {
            float x1 = (float) area.x1() / GRID_TO_GRID_SCALE, y1 = (float) area.y1() / GRID_TO_GRID_SCALE;
            float x2 = (float) area.x2() / GRID_TO_GRID_SCALE, y2 = (float) area.y2() / GRID_TO_GRID_SCALE;
            quad(buf, traceSprite, x1, y1, x2, y2, h);
        }
        for(var pad : schematic.pads().calculatePoints()) {
            float x1 = (float) pad.x() / GRID_TO_GRID_SCALE, y1 = (float) pad.y() / GRID_TO_GRID_SCALE;
            float x2 = (float) (pad.x() + 1) / GRID_TO_GRID_SCALE, y2 = (float) (pad.y() + 1) / GRID_TO_GRID_SCALE;
            quad(buf, padSprite, x1, y1, x2, y2, h);
        }
        tes.draw();
    }

    private static void quad(BufferBuilder buf, TextureAtlasSprite s, float x1, float y1, float x2, float y2, float h) {
        double u1 = s.getInterpolatedU(x1), u2 = s.getInterpolatedU(x2), v1 = s.getInterpolatedV(y1), v2 = s.getInterpolatedV(y2);
        buf.pos(x1 / 16f, h, y1 / 16f).tex(u1, v1).endVertex();
        buf.pos(x1 / 16f, h, y2 / 16f).tex(u1, v2).endVertex();
        buf.pos(x2 / 16f, h, y2 / 16f).tex(u2, v2).endVertex();
        buf.pos(x2 / 16f, h, y1 / 16f).tex(u2, v1).endVertex();
    }

    @Override
    public boolean isGlobalRenderer(CircuitBoardBlockEntity te) {
        return false;
    }
}
