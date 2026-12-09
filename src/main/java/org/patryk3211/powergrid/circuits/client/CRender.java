package org.patryk3211.powergrid.circuits.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.client.PGRender;

import java.util.ArrayList;
import java.util.List;

/**
 * Stand-in for Create's CachedBuffers.partial(...).translate().rotate().color().light().renderInto(): a partial model
 * drawn with GL transforms relative to the current matrix (the component origin on the board).
 */
@SideOnly(Side.CLIENT)
public final class CRender {
    private CRender() {}

    public static final String ELECTRON_TUBE_GLOW = PGRender.partial("component/triode_glow", "powergrid:component/triode_glow");
    public static final String PENTODE_GLOW = PGRender.partial("component/pentode_glow", "powergrid:component/pentode_glow");
    public static final String THYRATRON_GLOW = PGRender.partial("component/thyratron_glow", "powergrid:component/thyratron_glow");
    public static final String REGULATOR_TUBE_GLOW = PGRender.partial("component/regulator_tube_glow", "powergrid:component/regulator_tube_glow");
    public static final String POTENTIOMETER_KNOB = PGRender.partial("component/potentiometer_knob", "powergrid:component/potentiometer_knob");
    public static final String NEON_TUBE_BULB = PGRender.partial("component/neon_bulb_bulb", "powergrid:component/neon_bulb_bulb");
    public static final String NEON_TUBE_GLOW = PGRender.partial("component/neon_bulb_glow", "powergrid:component/neon_bulb_glow");
    public static final String NEON_TUBE_VERTICAL_GLOW = PGRender.partial("component/neon_bulb_vertical_glow", "powergrid:component/neon_bulb_vertical_glow");
    public static final String LABEL = PGRender.partial("component/label", "powergrid:component/label");
    public static final String LIGHT_BULB_BULB = PGRender.partial("component/light_bulb_bulb", "powergrid:component/light_bulb_bulb");
    public static final String LIGHT_BULB_GLOW = PGRender.partial("component/light_bulb_glow", "powergrid:component/light_bulb_glow");
    public static final String LIGHT_BULB_BULB_DYED = PGRender.partial("component/light_bulb_bulb_dyed", "powergrid:component/light_bulb_bulb_dyed");
    public static final String LIGHT_BULB_GLOW_DYED = PGRender.partial("component/light_bulb_glow_dyed", "powergrid:component/light_bulb_glow_dyed");
    public static final String BARRETTER_GLOW = PGRender.partial("component/barretter_tube_glow", "powergrid:component/barretter_tube_glow");
    public static final String COMPONENT_GAUGE_NEEDLE = PGRender.partial("component/gauge_needle", "powergrid:component/gauge_needle");

    /** load the class (registers the partials) */
    public static void init() {}

    public static Step partial(String key) { return new Step(PGRender.model(key)); }

    public static final class Step {
        private final IBakedModel model;
        private final List<Runnable> transforms = new ArrayList<>();
        private float r = 1, g = 1, b = 1, a = 1;
        private int light = -1;
        private boolean additive, noDiffuse;

        Step(IBakedModel model) { this.model = model; }

        public Step translate(double x, double y, double z) { transforms.add(() -> GlStateManager.translate(x, y, z)); return this; }
        public Step rotateYDegrees(float d) { transforms.add(() -> GlStateManager.rotate(d, 0, 1, 0)); return this; }
        public Step rotateXDegrees(float d) { transforms.add(() -> GlStateManager.rotate(d, 1, 0, 0)); return this; }
        public Step rotateZDegrees(float d) { transforms.add(() -> GlStateManager.rotate(d, 0, 0, 1)); return this; }
        public Step scale(float s) { transforms.add(() -> GlStateManager.scale(s, s, s)); return this; }
        public Step translateBack(double x, double y, double z) { return translate(-x, -y, -z); }
        public Step center() { return translate(.5, .5, .5); }
        public Step uncenter() { return translate(-.5, -.5, -.5); }
        public Step color(int r, int g, int b, int a) { this.r = r / 255f; this.g = g / 255f; this.b = b / 255f; this.a = a / 255f; return this; }
        public Step color(int rgb) { return color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255); }
        public Step light(int packed) { this.light = packed; return this; }
        public Step disableDiffuse() { noDiffuse = true; return this; }
        public Step additive() { additive = true; return this; }

        public void render() {
            Minecraft mc = Minecraft.getMinecraft();
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.pushMatrix();
            for (Runnable t : transforms) t.run();
            if (light != -1) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
            if (additive) {
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
                GlStateManager.depthMask(false);
            }
            RenderHelper.disableStandardItemLighting();
            mc.getBlockRendererDispatcher().getBlockModelRenderer().renderModelBrightnessColor(model, 1, r, g, b);
            if (additive) {
                GlStateManager.depthMask(true);
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
            }
            GlStateManager.popMatrix();
        }
    }
}
