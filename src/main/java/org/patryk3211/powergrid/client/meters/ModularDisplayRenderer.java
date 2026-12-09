/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.client.meters;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.electricity.modulardisplay.DisplayModule;
import org.patryk3211.powergrid.electricity.modulardisplay.ModularDisplayBlock;
import org.patryk3211.powergrid.electricity.modulardisplay.ModularDisplayBlockEntity;

import java.util.HashMap;
import java.util.Map;

/** the flip sheets of each module, a frame of its sprite strip (half frame while flipping) */
@SideOnly(Side.CLIENT)
public class ModularDisplayRenderer extends TileEntitySpecialRenderer<ModularDisplayBlockEntity> {
    private static final float SHEET_HEIGHT = 16f;
    private static final float FRAME_WIDTH = 5f;
    private static final float FRAME_HEIGHT = 7f;
    private static final float FRAME_PADDING = 1f;
    private static final float PIXEL = 1f / 16f;
    private static final float INNER_UD_SIZE = 5f * PIXEL;
    private static final float INNER_RL_SIZE = 4.25f * PIXEL;
    private static final float Z_NUDGE = 0.001f;
    private static final Map<String, ResourceLocation> TEX = new HashMap<>();

    @Override
    public void render(ModularDisplayBlockEntity be, double x, double y, double z, float pt, int destroyStage, float alpha) {
        var state = be.getWorld().getBlockState(be.getPos());
        if(!(state.getBlock() instanceof ModularDisplayBlock)) return;
        EnumFacing facing = state.getValue(ModularDisplayBlock.HORIZONTAL_FACING);
        float yRot = switch(facing) {
            case SOUTH -> 180f;
            case WEST -> 90f;
            case EAST -> 270f;
            default -> 0f;
        };
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + .5, y + .5, z + .5);
        GlStateManager.rotate(yRot, 0, 1, 0);
        GlStateManager.translate(-.5, -.5, -.5 - Z_NUDGE);
        GlStateManager.disableCull();
        GlStateManager.enableAlpha();
        GlStateManager.disableLighting();
        for(int slotIndex = 0; slotIndex < ModularDisplayBlockEntity.SLOT_COUNT; slotIndex++) {
            DisplayModule module = be.getModule(slotIndex);
            if(module == null) continue;
            float innerX = (slotIndex % 2 == 0 ? 2 : 9) * PIXEL + (.375f / 16);
            float innerY = (slotIndex < 2 ? 9 : 2) * PIXEL;
            float frameIndex = module.getIndex();
            if(module.getHalfClick()) frameIndex -= .5f;
            float sheetWidth = module.getDisplayTextureSize();
            float uMin = (frameIndex * (FRAME_WIDTH + FRAME_PADDING)) / sheetWidth;
            float uMax = (frameIndex * (FRAME_WIDTH + FRAME_PADDING) + FRAME_WIDTH) / sheetWidth;
            float vMax = FRAME_HEIGHT / SHEET_HEIGHT;
            float[] rgb = module.getColor().getColorComponentValues();
            String tex = be.getRemovedBlankingPage(slotIndex) ? module.getDisplayTexture() + "noblank" : module.getDisplayTexture();
            bindTexture(TEX.computeIfAbsent(tex, t -> new ResourceLocation("powergrid", "textures/" + t + ".png")));
            Tessellator tes = Tessellator.getInstance();
            BufferBuilder b = tes.getBuffer();
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            b.pos(innerX + INNER_RL_SIZE, innerY, 0).tex(uMin, vMax).color(rgb[0], rgb[1], rgb[2], 1f).endVertex();
            b.pos(innerX, innerY, 0).tex(uMax, vMax).color(rgb[0], rgb[1], rgb[2], 1f).endVertex();
            b.pos(innerX, innerY + INNER_UD_SIZE, 0).tex(uMax, 0).color(rgb[0], rgb[1], rgb[2], 1f).endVertex();
            b.pos(innerX + INNER_RL_SIZE, innerY + INNER_UD_SIZE, 0).tex(uMin, 0).color(rgb[0], rgb[1], rgb[2], 1f).endVertex();
            tes.draw();
        }
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }
}
