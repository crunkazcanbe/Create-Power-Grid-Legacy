package org.patryk3211.powergrid.client.lights;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulbState;

/**
 * Bulb drawing for fixtures (upstream LightFixtureRenderer + LightBulb model providers): bulb model by state, dyed glass
 * tinted, glow model additive with the filament alpha, full bright.
 */
@SideOnly(Side.CLIENT)
public final class BulbRender {
    private BulbRender() {}

    public static void registerPartials() {
        for (String s : new String[]{"light_bulb", "light_bulb_on", "light_bulb_broken", "light_bulb_light",
                "dyed_light_bulb", "dyed_light_bulb_on", "dyed_light_bulb_broken", "dyed_light_bulb_light", "dyed_light_bulb_bulb",
                "growth_lamp", "growth_lamp_on", "growth_lamp_broken", "growth_lamp_light"})
            PGRender.partial("lamps/" + s, "powergrid:block/lamps/" + s);
    }

    private static String stateSuffix(LightBulbState s) {
        if (s.isBurned()) return "_broken";
        return s.getPowerLevel() > 0 ? "_on" : "";
    }

    /** draws at the current GL origin (block corner, already rotated to the fixture's facing) */
    public static void draw(LightBulbState s, World world, BlockPos pos, boolean drawBulb) {
        LightBulb bulb = s.getBulb();
        boolean dyed = bulb.canBeDyed() && s.getColor() != null;
        String base = dyed ? "dyed_" + bulb.modelBase : bulb.modelBase;
        float r = 1, g = 1, b = 1;
        if (dyed) {
            float[] c = net.minecraft.entity.passive.EntitySheep.getDyeRgb(s.getColor());
            r = c[0]; g = c[1]; b = c[2];
        }
        if (drawBulb) {
            PGRender.draw("lamps/" + base + stateSuffix(s), world, pos);
            if (dyed) {
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
                drawColored(PGRender.model("lamps/dyed_light_bulb_bulb"), world, pos, r, g, b, false);
                GlStateManager.disableBlend();
            }
        }
        if (s.isBurned()) return;
        float a = s.getAlpha();
        if (a <= 0) return;
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        drawColored(PGRender.model("lamps/" + base + "_light"), world, pos, a * r, a * g, a * b, true);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
    }

    public static void drawColored(IBakedModel model, World world, BlockPos pos, float r, float g, float b, boolean fullBright) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        if (fullBright) {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        } else {
            int light = world.getCombinedLight(pos, 0);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >> 16);
        }
        RenderHelper.disableStandardItemLighting();
        Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelRenderer().renderModelBrightnessColor(model, 1, r, g, b);
        RenderHelper.enableStandardItemLighting();
    }
}
