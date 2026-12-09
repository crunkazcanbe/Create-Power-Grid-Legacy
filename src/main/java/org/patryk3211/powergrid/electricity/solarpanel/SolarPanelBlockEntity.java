/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.solarpanel;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.CurrentSourceWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import java.util.List;

import static org.patryk3211.powergrid.electricity.solarpanel.SolarHelper.*;

public class SolarPanelBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    protected CurrentSourceWire currentSource;
    protected ElectricWire seriesResistor;

    private boolean firstTick = true;
    private float ambientTemp = -2000f;
    private int rayCastDelay = 0;
    private float sunVisibility = 0;
    private boolean skyVisible = false;
    private Vec3d panelNormal = new Vec3d(0, 1, 0);
    private double irradiance;
    private float solarConstant = SOLAR_CONSTANT;

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        var node = builder.addInternalNode();
        currentSource = new CurrentSourceWire(node, builder.terminalNode(1), 0.00001f);
        seriesResistor = builder.connect((float) 1, node, builder.terminalNode(0));
        builder.add(currentSource);
    }

    @Override
    public void electricalTick() {
        var world = getLevel();
        if (world == null || world.isRemote || currentSource == null) return;

        if (firstTick) {
            ambientTemp = ThermalBehaviour.getAmbientTemperature(world, pos);
            if (ambientTemp <= ThermalBehaviour.ABSOLUTE_ZERO)
                ambientTemp = 22f;
            firstTick = false;
        }

        float cloudCover = getWeather(world);
        updatePanelNormal();
        irradiance = getIrradiance(getAM(world), cloudCover, pos.getY(), world);

        double v0 = currentSource.potentialDifference();
        var currentCellTemp = getCellTemp(irradiance, ambientTemp);
        double[] results = IVCurve(irradiance, currentCellTemp, v0, 1, 1);
        currentSource.setCurrent(results[0]);
        currentSource.setConductance(results[1]);
        seriesResistor.setResistance(RS);
        super.electricalTick();
    }

    private void updatePanelNormal() {
        var s = getBlockState();
        if (s == null) return;
        if (!s.getPropertyKeys().contains(DirectionalElectricBlock.FACING)) { panelNormal = new Vec3d(0, 1, 0); return; }   // ceiling tile solar: faces the sky
        var face = s.getValue(DirectionalElectricBlock.FACING).getOpposite();
        panelNormal = new Vec3d(face.getXOffset(), face.getYOffset(), face.getZOffset());
    }

    public double getIrradiance(double AM, double cloudCover, int yPos, World world) {
        if (AM == Double.POSITIVE_INFINITY)
            return 0;
        double transmittance = 1 - cloudCover;
        double irradiance = solarConstant * Math.pow(0.7, Math.pow(AM, 0.678));
        irradiance = irradiance * ((((yPos - 70) / 250f) * 0.04f) + 1); // 70 is around average world height
        if (irradiance > solarConstant) irradiance = solarConstant;

        double sunAngle = sunAngle(world);
        Vec3d sunDir = new Vec3d(-Math.sin(sunAngle), Math.cos(sunAngle), 0);
        if (sunDir.y <= 0)
            return 0;

        if (rayCastDelay-- <= 0) {
            sunVisibility = sunRaycast(world);
            rayCastDelay = world.rand.nextInt(41) + 10;
            skyVisible = skyCheck(world, pos);
        }

        double cosIncidence = Math.max(0, sunDir.dotProduct(panelNormal));
        double diffuseLight = DIFFUSE_FRAC * (Math.max(0, sunDir.y) * irradiance * transmittance)
                * (1 + cloudCover) * ((1 + panelNormal.y) / 2);
        double reflected = ALBEDO_FRAC * (Math.max(0, sunDir.y) * irradiance * transmittance) * ((1 - panelNormal.y) / 2.0);

        if (!skyVisible) {
            diffuseLight = 0;
            reflected = 0;
        }
        return (irradiance * sunVisibility) * transmittance * cosIncidence + diffuseLight + reflected;
    }

    public float sunRaycast(World world) {
        double sunAngle = sunAngle(world);
        double sunX = -Math.sin(sunAngle);
        double sunY = Math.cos(sunAngle);
        // cast as far as loaded chunks reach (max 10 chunks toward the sun)
        int castLength = 0;
        for (int i = 1; i <= 10; i++) {
            int xOffset = (sunX > 0 ? i : -i) * 16;
            if (world.isBlockLoaded(pos.add(xOffset, 0, 0), false)) castLength = i * 16;
            else break;
        }
        Vec3d center = new Vec3d(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        var end = center.add(new Vec3d(sunX, sunY, 0).scale(Math.max(castLength, 16)));
        float returnValue = 1;
        for (BlockPos hit : DDA(world, center, end)) {
            if (hit.equals(pos)) continue;
            var state = world.getBlockState(hit);
            if (state.getBlock() instanceof SolarPanelBlock || state.getBlock() instanceof org.patryk3211.powergrid.general.ceilingtile.solar.CeilingTileSolarBlock) return 0;
            float f = lightFactor(state);
            if (f <= 0) return 0;
            returnValue *= f;
        }
        return returnValue;
    }

    public double getIrradiance() {
        return irradiance;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.solar_panel.info_header").forGoggles(tooltip);
        if (currentSource == null) return true;
        var v = Math.abs(currentSource.potentialDifference());
        var i = Math.abs(seriesResistor.current());
        Lang.text(NumberFormats.formatPrecise(v) + " V").style(TextFormatting.BLUE).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(i) + " A").style(TextFormatting.GREEN).forGoggles(tooltip, 1);
        Lang.text(NumberFormats.formatPrecise(v * i) + " W").style(TextFormatting.YELLOW).forGoggles(tooltip, 1);
        return true;
    }
}
