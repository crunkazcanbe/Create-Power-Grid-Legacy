package org.patryk3211.powergrid.client.lights;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.electricity.light.fixture.LightFixtureBlock;
import org.patryk3211.powergrid.electricity.light.fixture.LightFixtureBlockEntity;

/** upstream LightFixtureRenderer: the bulb model turned to the fixture's facing, offset 3 px out */
@SideOnly(Side.CLIENT)
public class LightFixtureRenderer extends TileEntitySpecialRenderer<LightFixtureBlockEntity> {
    @Override
    public void render(LightFixtureBlockEntity te, double x, double y, double z, float pt, int destroyStage, float alpha) {
        var bulb = te.getBulbState();
        var state = te.getBlockState();
        if(bulb == null || state == null || !(state.getBlock() instanceof LightFixtureBlock block))
            return;
        EnumFacing facing = state.getValue(LightFixtureBlock.FACING);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        rotateToFacing(facing);
        GlStateManager.translate(0, block.modelOffsetY, 0);
        BulbRender.draw(bulb, te.getWorld(), te.getPos(), true);
        GlStateManager.popMatrix();
    }

    /** bulb models point up; upstream rotateToFacing */
    static void rotateToFacing(EnumFacing facing) {
        GlStateManager.translate(.5, .5, .5);
        switch(facing) {
            case UP -> { }
            case DOWN -> GlStateManager.rotate(180, 1, 0, 0);
            default -> {
                GlStateManager.rotate(90, 1, 0, 0);
                GlStateManager.rotate(facing.getHorizontalAngle(), 0, 0, 1);
            }
        }
        GlStateManager.translate(-.5, -.5, -.5);
    }
}
