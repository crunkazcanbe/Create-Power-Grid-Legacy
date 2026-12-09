/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.client.meters;

import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.RayTraceResult;
import org.patryk3211.powergrid.kinetics.plotter.PlotterBlock;
import org.patryk3211.powergrid.kinetics.plotter.PlotterBlockEntity;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import java.util.List;

/** goggles readout of the sample under the crosshair on the plotter paper (client only) */
public final class PlotterHover {
    private PlotterHover() {}

    public static boolean readout(PlotterBlockEntity be, List<String> tooltip) {
        RayTraceResult target = Minecraft.getMinecraft().objectMouseOver;
        if(target == null || target.typeOfHit != RayTraceResult.Type.BLOCK || target.sideHit != EnumFacing.UP)
            return false;
        var state = be.getBlockState();
        if(state == null || !(state.getBlock() instanceof PlotterBlock)) return false;
        var facing = state.getValue(PlotterBlock.HORIZONTAL_FACING);
        var loc = target.hitVec;
        double coord = facing.getAxis() == EnumFacing.Axis.X ? loc.x - be.getPos().getX() : loc.z - be.getPos().getZ();
        if(facing.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE)
            coord = 1 - coord;
        coord = (coord - 4 / 16f) / ((16 - 4) / 16f);
        if(coord < 0 || coord > 1)
            return false;
        coord = 1 - coord;
        int len = be.sampleBuffer.length;
        int i = Math.round((float) coord * len);
        float x = be.sampleBuffer[(be.head + i) % len];
        Lang.translate("gui.plotter.header").text(NumberFormats.formatConstant((1 - coord) * len / 20f)).text("s").forGoggles(tooltip);
        be.displayBehaviour.format(x * be.maxValue, name -> x * be.maxValue).forGoggles(tooltip, 1);
        return true;
    }
}
