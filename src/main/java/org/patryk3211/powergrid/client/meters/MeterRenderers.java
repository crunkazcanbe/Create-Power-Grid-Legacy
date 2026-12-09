/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream GaugeRenderer, EnergyMeterRenderer and ThermometerRenderer as TESRs drawing MM-baked partial models.
 */
package org.patryk3211.powergrid.client.meters;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.gauge.*;
import org.patryk3211.powergrid.equipment.thermometer.ThermometerBlock;
import org.patryk3211.powergrid.equipment.thermometer.ThermometerBlockEntity;

@SideOnly(Side.CLIENT)
public final class MeterRenderers {
    private MeterRenderers() {}

    public static final String GAUGE_DIAL = PGRender.partial("gauge_dial", "create:block/gauge/dial");
    public static final String VOLTAGE_HEAD = PGRender.partial("conductive_voltage_head", "powergrid:block/gauge/conductive/voltage_head");
    public static final String CURRENT_HEAD = PGRender.partial("conductive_current_head", "powergrid:block/gauge/conductive/current_head");
    public static final String POWER_HEAD = PGRender.partial("conductive_power_head", "powergrid:block/gauge/conductive/power_head");
    public static final String ENERGY_METER_NEEDLE = PGRender.partial("energy_meter_dial", "powergrid:block/energy_meter/dial");
    public static final String THERMOMETER_NEEDLE = PGRender.partial("thermometer_needle", "powergrid:block/thermometer/needle");
    public static final String THERMOMETER_NEEDLE_RED = PGRender.partial("thermometer_needle_red", "powergrid:block/thermometer/needle_red");

    /** 1.20 Direction#toYRot (south 0, west 90, north 180, east 270) */
    static float toYRot(EnumFacing f) {
        return f.getHorizontalAngle();
    }

    static void rotY(float deg) {
        GlStateManager.translate(.5, .5, .5);
        GlStateManager.rotate(deg, 0, 1, 0);
        GlStateManager.translate(-.5, -.5, -.5);
    }

    public static class Gauge extends TileEntitySpecialRenderer<GaugeBlockEntity> {
        @Override
        public void render(GaugeBlockEntity be, double x, double y, double z, float pt, int destroyStage, float alpha) {
            IBlockState state = be.getWorld().getBlockState(be.getPos());
            if(!(state.getBlock() instanceof IGaugeBlock gauge)) return;
            String head = be instanceof PowerGaugeBlockEntity ? POWER_HEAD : be instanceof CurrentGaugeBlockEntity ? CURRENT_HEAD : VOLTAGE_HEAD;
            float progress = be.prevDialState + (be.dialState - be.prevDialState) * pt;
            float dialPivot = 5.75f / 16;
            for(EnumFacing facing : EnumFacing.HORIZONTALS) {
                if(!gauge.shouldRenderHeadOnFace(be.getWorld(), be.getPos(), state, facing)) continue;
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y, z);
                rotY(-toYRot(facing) - 90);
                GlStateManager.pushMatrix();
                GlStateManager.translate(0, dialPivot, dialPivot);
                GlStateManager.rotate(-90 * progress, 1, 0, 0);
                GlStateManager.translate(0, -dialPivot, -dialPivot);
                PGRender.draw(GAUGE_DIAL, be.getWorld(), be.getPos());
                GlStateManager.popMatrix();
                PGRender.draw(head, be.getWorld(), be.getPos());
                GlStateManager.popMatrix();
            }
        }
    }

    public static class EnergyMeter extends TileEntitySpecialRenderer<EnergyMeterBlockEntity> {
        @Override
        public void render(EnergyMeterBlockEntity be, double x, double y, double z, float pt, int destroyStage, float alpha) {
            IBlockState state = be.getWorld().getBlockState(be.getPos());
            if(!(state.getBlock() instanceof EnergyMeterBlock)) return;
            EnumFacing facing = state.getValue(HorizontalElectricBlock.HORIZONTAL_FACING);
            int index = 4;
            for(int i = 10000; i >= 1; i /= 10) {
                float angle = EnergyMeterScreen.getDialAngle(be.energy, be.lastEnergy, i, pt);
                double dy = index % 2 == 0 ? 11.5 / 16 : 7.5 / 16;
                double dx = (12.0 - index * 2) / 16;
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y, z);
                rotY(-toYRot(facing) - 180);
                GlStateManager.translate(dx, dy, 0);
                GlStateManager.rotate((float) Math.toDegrees(-angle), 0, 0, 1);
                PGRender.draw(ENERGY_METER_NEEDLE, be.getWorld(), be.getPos());
                GlStateManager.popMatrix();
                --index;
            }
        }
    }

    public static class Thermometer extends TileEntitySpecialRenderer<ThermometerBlockEntity> {
        public static final float NEEDLE_SPAN = 135;   // degrees

        @Override
        public void render(ThermometerBlockEntity be, double x, double y, double z, float pt, int destroyStage, float alpha) {
            IBlockState state = be.getWorld().getBlockState(be.getPos());
            if(!(state.getBlock() instanceof ThermometerBlock)) return;
            EnumFacing facing = state.getValue(ThermometerBlock.FACING);
            dial(be, x, y, z, facing, be.prevDialState + (be.dialState - be.prevDialState) * pt, THERMOMETER_NEEDLE);
            dial(be, x, y, z, facing, be.maxState, THERMOMETER_NEEDLE_RED);
        }

        private static void dial(ThermometerBlockEntity be, double x, double y, double z, EnumFacing facing, float progress, String model) {
            float pivotY = 6f / 16, pivotX = 8 / 16f;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            if(facing.getAxis() == EnumFacing.Axis.Y) {
                GlStateManager.translate(.5, .5, .5);
                GlStateManager.rotate(facing == EnumFacing.UP ? 90 : -90, 1, 0, 0);
                GlStateManager.translate(-.5, -.5, -.5);
            } else {
                rotY(-toYRot(facing) - 180);
            }
            GlStateManager.translate(pivotX, pivotY, 0);
            GlStateManager.rotate(NEEDLE_SPAN * -progress, 0, 0, 1);
            GlStateManager.translate(-pivotX, -pivotY, 0);
            PGRender.draw(model, be.getWorld(), be.getPos());
            GlStateManager.popMatrix();
        }
    }
}
