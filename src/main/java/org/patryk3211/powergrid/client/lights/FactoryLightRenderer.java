package org.patryk3211.powergrid.client.lights;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.electricity.light.factorylight.FactoryLightBlock;
import org.patryk3211.powergrid.electricity.light.factorylight.FactoryLightBlockEntity;

/** upstream FactoryLightRenderer: light rays under the lamp, additive, brightness = filament glow */
@SideOnly(Side.CLIENT)
public class FactoryLightRenderer extends TileEntitySpecialRenderer<FactoryLightBlockEntity> {
    public static void registerPartials() {
        for (String s : new String[]{"godrayscenter", "godraysedgeback", "godraysedgefront", "godrayssingular"})
            PGRender.partial("factory_light/" + s, "powergrid:block/factory_light/" + s);
    }

    @Override
    public void render(FactoryLightBlockEntity te, double x, double y, double z, float pt, int destroyStage, float alpha) {
        var bulb = te.getBulbState();
        var state = te.getBlockState();
        if(bulb == null || bulb.isBurned() || state == null || !(state.getBlock() instanceof FactoryLightBlock block))
            return;
        int part = block.partAt(te.getWorld(), te.getPos(), state);
        int rotation = part >= 4 ? 90 : 0;
        String model = switch(part) {
            case 1, 4 -> "godraysedgefront";
            case 2, 5 -> "godrayscenter";
            case 3, 6 -> "godraysedgeback";
            default -> "godrayssingular";
        };
        float a = bulb.getAlpha();
        if(a <= 0)
            return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        if(rotation != 0) PGRender.rotateCentered(0, rotation);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        BulbRender.drawColored(PGRender.model("factory_light/" + model), te.getWorld(), te.getPos(), a, a, a, true);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
