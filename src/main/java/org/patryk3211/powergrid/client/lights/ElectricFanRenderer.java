package org.patryk3211.powergrid.client.lights;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.electricity.fan.ElectricFanBlock;
import org.patryk3211.powergrid.electricity.fan.ElectricFanBlockEntity;

/** upstream ElectricFanRenderer: the propeller spins with the fan speed (at least 80, at most 1280 deg-ish/tick units) */
@SideOnly(Side.CLIENT)
public class ElectricFanRenderer extends TileEntitySpecialRenderer<ElectricFanBlockEntity> {
    @Override
    public void render(ElectricFanBlockEntity te, double x, double y, double z, float pt, int destroyStage, float alpha) {
        var state = te.getBlockState();
        if(state == null || !(state.getBlock() instanceof ElectricFanBlock))
            return;
        EnumFacing facing = state.getValue(ElectricFanBlock.FACING);
        float time = te.getWorld().getTotalWorldTime() + pt;
        float speed = te.getSpeed() * 5;
        if(speed > 0) speed = Math.max(80, Math.min(64 * 20, speed));
        if(speed < 0) speed = Math.min(-80, Math.max(-64 * 20, speed));
        float angle = (time * speed * 3 / 10f) % 360;
        if(te.getSpeed() == 0) angle = 0;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        PGRender.rotateCentered(angle, facing.getAxis());
        switch(facing.getAxis()) {
            case X -> PGRender.rotateCentered(90, EnumFacing.Axis.Y);
            case Y -> PGRender.rotateCentered(90, EnumFacing.Axis.X);
            default -> { }
        }
        PGRender.draw("electric_fan/propeller", te.getWorld(), te.getPos());
        GlStateManager.popMatrix();
    }
}
