/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.solarpanel;

import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.utility.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Solar panel physics (upstream SolarHelper): air mass from the sun height (Kasten-Young), weather, the single-diode
 * style I-V curve with the configured Voc / Isc / Vmp / Imp, and a voxel ray (DDA) toward the sun that counts what the
 * light passes through. 1.12: the solar_*_light block tags are fixed sets (glass 3/4, grass / water / iron bars 1/2,
 * leaves 1/4); no Create contraption shading.
 */
public class SolarHelper {
    public static final int SOLAR_CONSTANT = 1361;
    public static final double IDEALITY = 1.5;

    // STC constants
    public static final double W_REF = 1000.0;
    public static final double T_REF = 25.0;

    public static final double ALPHA_ISC = 0.0005;
    public static final double BETA_VOC  = -0.0035;
    public static final double RS = 0.05;

    public static final double DIFFUSE_FRAC = .12;
    public static final double ALBEDO_FRAC = .08;

    /** the sun angle in radians (1.20 Level#getSunAngle) */
    public static double sunAngle(World world) {
        return world.getCelestialAngleRadians(0);
    }

    public static double getCellTemp(double irradiance, float ambientTemp) {
        return ambientTemp + (noct() - 20) * (irradiance / 800);
    }

    public static double getAM(World world) {
        var sunAngle = Math.max(0, Math.cos(sunAngle(world)));
        if (sunAngle <= 0) {
            return Double.POSITIVE_INFINITY;
        }
        double elevationRad = Math.asin(sunAngle);
        double elevationDeg = Math.toDegrees(elevationRad);

        // Kasten-Young formula
        var result = 1.0 / (sunAngle + 0.50572 * Math.pow(elevationDeg + 6.07995, -1.6364));
        return Math.max(1, result);
    }

    public static float getWeather(World world) {
        if (world.isRaining() && world.isThundering()) {
            return .925f;
        } else if (world.isRaining()) {
            return .85f;
        } else {
            return 0;
        }
    }

    /** light let through a block: 1 = clear, 0 = opaque (the solar_*_light tags) */
    public static float lightFactor(IBlockState state) {
        var b = state.getBlock();
        var m = state.getMaterial();
        if (m == Material.GLASS || b instanceof BlockPane && b != Blocks.IRON_BARS) return .75f;
        if (b instanceof BlockTallGrass || b == Blocks.GRASS || b == Blocks.IRON_BARS || m == Material.WATER) return .5f;
        if (b instanceof BlockLeaves || m == Material.LEAVES) return .25f;
        return 0;
    }

    /** the blocks a ray from start to end passes through (upstream DDA); non-full blocks only count if the ray hits them */
    public static List<BlockPos> DDA(World level, Vec3d start, Vec3d end) {
        List<BlockPos> hits = new ArrayList<>();
        if (level.isRemote) return hits;
        Vec3d dir = end.subtract(start);
        double length = dir.length();
        Vec3d norm = dir.normalize();

        int x = Mth.floor(start.x), y = Mth.floor(start.y), z = Mth.floor(start.z);
        int endX = Mth.floor(end.x), endY = Mth.floor(end.y), endZ = Mth.floor(end.z);

        int stepX = norm.x >= 0 ? 1 : -1;
        int stepY = norm.y >= 0 ? 1 : -1;
        int stepZ = norm.z >= 0 ? 1 : -1;

        double tDeltaX = norm.x == 0 ? Double.MAX_VALUE : Math.abs(1.0 / norm.x);
        double tDeltaY = norm.y == 0 ? Double.MAX_VALUE : Math.abs(1.0 / norm.y);
        double tDeltaZ = norm.z == 0 ? Double.MAX_VALUE : Math.abs(1.0 / norm.z);

        double tMaxX = norm.x == 0 ? Double.MAX_VALUE : (stepX > 0 ? Math.ceil(start.x) - start.x : start.x - Math.floor(start.x)) / Math.abs(norm.x);
        double tMaxY = norm.y == 0 ? Double.MAX_VALUE : (stepY > 0 ? Math.ceil(start.y) - start.y : start.y - Math.floor(start.y)) / Math.abs(norm.y);
        double tMaxZ = norm.z == 0 ? Double.MAX_VALUE : (stepZ > 0 ? Math.ceil(start.z) - start.z : start.z - Math.floor(start.z)) / Math.abs(norm.z);
        for (int i = 0; i < length; i++) {
            BlockPos pos = new BlockPos(x, y, z);
            if (pos.getY() < 0 || pos.getY() > 255 || !level.isBlockLoaded(pos)) break;
            IBlockState state = level.getBlockState(pos);
            if (state.getMaterial() != Material.AIR) {
                if (!state.isFullCube() && state.getMaterial() != Material.WATER) {
                    if (state.collisionRayTrace(level, pos, start, end) != null)
                        hits.add(pos);
                } else {
                    hits.add(pos);
                }
            }
            if (x == endX && y == endY && z == endZ) break;
            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                x += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY < tMaxZ) {
                y += stepY;
                tMaxY += tDeltaY;
            } else {
                z += stepZ;
                tMaxZ += tDeltaZ;
            }
        }
        return hits;
    }

    public static double[] IVCurve(double irradiance, double cellTempC, double v0, int panelsInSeries, int panelsInParallel) {
        double k = 1.380649e-23; // Boltzmann constant in J/K
        double q = 1.602176634e-19; // Elementary charge in C
        double dT = cellTempC - T_REF;
        double gRatio = Math.max(0, irradiance) / W_REF;
        if (gRatio <= 1e-6) return new double[] {0, 2e-2};
        double Isc = (gRatio * (iscRef() + ALPHA_ISC * iscRef() * dT)) * panelsInParallel;
        double logG = Math.log(Math.max(gRatio, 1e-6));
        double tV = k * (cellTempC + 273.15) / q;
        double delta = IDEALITY * cellCount() * tV;
        double Voc = (vocRef() + BETA_VOC * vocRef() * dT + delta * logG) * panelsInSeries;
        double Imp = (gRatio * (imp() + ALPHA_ISC * imp() * dT)) * panelsInParallel;
        double Vmp = (vmp() + BETA_VOC * vmp() * dT + delta * logG) * panelsInSeries;
        if (Voc <= 0 || Isc <= 0) return new double[] {0, 2e-2};

        double ratio = Math.min(0.999, Imp / Isc);
        double C2 = (Vmp / Voc - 1.0) / Math.log(1.0 - ratio);
        double C1 = (1.0 - ratio) * Math.exp(-Vmp / (C2 * Voc));

        double V = Math.max(0, Math.min(v0, Voc * 1.05));
        double expTerm = Math.exp(V / (C2 * Voc));
        double I = Isc * (1 - C1 * (expTerm - 1));
        double dIdV = -Isc * C1 / (C2 * Voc) * expTerm;

        double G = Math.max(1e-6, -dIdV);
        double G_floor = Isc / Voc;
        G = Math.max(G, G_floor);

        double Ieq = I + G * V;
        return new double[] {Ieq, G};
    }

    /** can the panel see the sky (straight up), looking through light-passing blocks and other panels' own position */
    public static boolean skyCheck(World world, BlockPos pos) {
        if (!world.canSeeSky(pos)) {
            var topY = world.getHeight(pos).getY();
            Vec3d c = new Vec3d(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
            for (BlockPos hit : DDA(world, c, c.add(0, topY - pos.getY(), 0))) {
                if (hit.equals(pos)) continue;
                IBlockState s = world.getBlockState(hit);
                if (s.getBlock() instanceof SolarPanelBlock) return false;
                if (lightFactor(s) > 0) continue;
                return false;
            }
        }
        return true;
    }

    public static double vocRef() { return ModdedConfigs.server().electricity.solarPanelVoc.get(); }
    public static double iscRef() { return ModdedConfigs.server().electricity.solarPanelIsc.get(); }
    public static double vmp() { return ModdedConfigs.server().electricity.solarPanelVmp.get(); }
    public static double imp() { return ModdedConfigs.server().electricity.solarPanelImp.get(); }
    public static double cellCount() { return ModdedConfigs.server().electricity.solarPanelCellCount.get(); }
    public static double noct() { return ModdedConfigs.server().electricity.solarPanelNOCT.get(); }
}
