/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 * Port: drawn with GL (the circuit board TESR already stands at the component's corner); same marker, sound and particles.
 */
package com.feb.moregrid.client;

import com.feb.moregrid.MoreGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Client-side persistent and transient visuals for an opened cartridge fuse. */
@SideOnly(Side.CLIENT)
public final class FuseBlownRenderer {
    private static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(MoreGrid.MOD_ID, "textures/misc/fuse_blown_overlay.png");

    private static final float MARKER_SIZE = 2.35F / 16.0F;
    private static final float MARKER_Y = 1.085F / 16.0F;

    private static final Map<PlacedComponent, Boolean> LAST_STATE = Collections.synchronizedMap(new WeakHashMap<>());

    private FuseBlownRenderer() {
    }

    public static void markIntact(PlacedComponent placed) {
        LAST_STATE.put(placed, false);
    }

    public static void render(CircuitBoardBlockEntity board, PlacedComponent placed, float centerX, float centerZ) {
        playTransitionEffect(board, placed);

        float half = MARKER_SIZE * 0.5F;
        float x0 = centerX - half, x1 = centerX + half, z0 = centerZ - half, z1 = centerZ + half;

        Minecraft.getMinecraft().getTextureManager().bindTexture(OVERLAY_TEXTURE);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableCull();
        GlStateManager.color(1, 1, 1, 1);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buf.pos(x0, MARKER_Y, z0).tex(0, 0).endVertex();
        buf.pos(x0, MARKER_Y, z1).tex(0, 1).endVertex();
        buf.pos(x1, MARKER_Y, z1).tex(1, 1).endVertex();
        buf.pos(x1, MARKER_Y, z0).tex(1, 0).endVertex();
        tes.draw();
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    }

    private static void playTransitionEffect(CircuitBoardBlockEntity board, PlacedComponent placed) {
        Boolean previous = LAST_STATE.put(placed, true);
        // A fuse that was already blown when its chunk loaded only gets the marker; effects are for a seen intact -> blown.
        if (previous == null || previous) {
            return;
        }
        World level = Minecraft.getMinecraft().world;
        if (level == null) {
            return;
        }
        BlockPos pos = board.getPos();
        double x = pos.getX() + 0.5D, y = pos.getY() + 1.03D, z = pos.getZ() + 0.5D;
        level.playSound(x, y, z, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, 0.42F, 1.75F, false);
        for (int i = 0; i < 7; ++i) {
            double ox = (level.rand.nextDouble() - 0.5D) * 0.22D;
            double oz = (level.rand.nextDouble() - 0.5D) * 0.22D;
            level.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x + ox, y + level.rand.nextDouble() * 0.08D, z + oz,
                    ox * 0.12D, 0.015D + level.rand.nextDouble() * 0.025D, oz * 0.12D);
        }
        for (int i = 0; i < 5; ++i) {   // 1.12 has no electric spark particle: firework sparks
            level.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, x, y + 0.015D, z,
                    (level.rand.nextDouble() - 0.5D) * 0.10D, level.rand.nextDouble() * 0.06D, (level.rand.nextDouble() - 0.5D) * 0.10D);
        }
    }
}
