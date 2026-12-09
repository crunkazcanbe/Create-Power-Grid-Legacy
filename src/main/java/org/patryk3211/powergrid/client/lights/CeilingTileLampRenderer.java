package org.patryk3211.powergrid.client.lights;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.general.ceilingtile.lamp.CeilingTileLampBlockEntity;

/** upstream CeilingTileLampRenderer: the glow of the built-in lamp */
@SideOnly(Side.CLIENT)
public class CeilingTileLampRenderer extends TileEntitySpecialRenderer<CeilingTileLampBlockEntity> {
    @Override
    public void render(CeilingTileLampBlockEntity te, double x, double y, double z, float pt, int destroyStage, float alpha) {
        var bulb = te.getBulbState();
        if(bulb == null || bulb.isBurned())
            return;
        float a = bulb.getAlpha();
        if(a <= 0)
            return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        BulbRender.drawColored(PGRender.model("ceiling_tile/ceiling_tile_light_light"), te.getWorld(), te.getPos(), a, a, a, true);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
