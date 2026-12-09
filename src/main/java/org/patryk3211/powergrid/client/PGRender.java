package org.patryk3211.powergrid.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Render helpers for tile entity renderers (upstream Flywheel visuals / partial models): parts are 1.20 models baked by MM
 * ({@link #partial(String, String)} registers one before model baking), drawn with GL transforms like a block.
 */
@SideOnly(Side.CLIENT)
public final class PGRender {
    private PGRender() {}

    private static final Map<String, String> PARTIALS = new LinkedHashMap<>();

    /** register a partial model: key -> 1.20 model id (e.g. "powergrid:block/gauge/needle") */
    public static String partial(String key, String model) {
        PARTIALS.put(key, model);
        return key;
    }

    /** called from the model registry event: makes MM specs + asks 1.12 to bake them */
    static void registerPartials(Item anyItem) {
        List<ModelResourceLocation> l = new ArrayList<>();
        for (Map.Entry<String, String> e : PARTIALS.entrySet()) {
            String k = "part:" + e.getKey();
            if (!MM.has(k)) MM.spec(k).part(e.getValue());
            l.add(MM.mrl(k));
        }
        if (!l.isEmpty()) net.minecraft.client.renderer.block.model.ModelBakery.registerItemVariants(anyItem, l.toArray(new ModelResourceLocation[0]));
    }

    public static IBakedModel model(String partialKey) {
        IBakedModel m = MM.get("part:" + partialKey);
        return m != null ? m : Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getModelManager().getMissingModel();
    }

    /** draw a baked model at the current GL origin (block corner), lit with the brightness of {@code pos} */
    public static void draw(IBakedModel model, World world, BlockPos pos) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        int light = world.getCombinedLight(pos, 0);
        float lx = (light & 0xFFFF), ly = (light >> 16);
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, lx, ly);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.color(1, 1, 1, 1);
        Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelRenderer().renderModelBrightnessColor(model, 1, 1, 1, 1);
        RenderHelper.enableStandardItemLighting();
    }

    public static void draw(String partialKey, World world, BlockPos pos) { draw(model(partialKey), world, pos); }

    /** rotate about the block centre by the blockstate-style x / y angles (degrees) */
    public static void rotateCentered(float x, float y) {
        GlStateManager.translate(.5, .5, .5);
        if (y != 0) GlStateManager.rotate(-y, 0, 1, 0);
        if (x != 0) GlStateManager.rotate(-x, 1, 0, 0);
        GlStateManager.translate(-.5, -.5, -.5);
    }

    public static void rotateCentered(float angle, EnumFacing.Axis axis) {
        GlStateManager.translate(.5, .5, .5);
        GlStateManager.rotate(angle, axis == EnumFacing.Axis.X ? 1 : 0, axis == EnumFacing.Axis.Y ? 1 : 0, axis == EnumFacing.Axis.Z ? 1 : 0);
        GlStateManager.translate(-.5, -.5, -.5);
    }

    /** blockstate-style x / y of an upstream variant for facing: horizontal (north = 0) */
    public static float yRotOf(EnumFacing f) {
        switch (f) { case SOUTH: return 180; case WEST: return 270; case EAST: return 90; default: return 0; }
    }
}
