package org.patryk3211.powergrid.utility;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 1.20 VoxelShape stand-in: a union of boxes in block space (0..1). 1.12 blocks use it for collision boxes and precise picking. */
public final class VoxelShape {
    public static final VoxelShape EMPTY = new VoxelShape(Collections.emptyList());
    public static final VoxelShape FULL = new VoxelShape(Collections.singletonList(new AxisAlignedBB(0, 0, 0, 1, 1, 1)));
    public final List<AxisAlignedBB> boxes;

    public VoxelShape(List<AxisAlignedBB> boxes) { this.boxes = boxes; }

    /** pixel coordinates, Block.box style */
    public static VoxelShape box(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new VoxelShape(Collections.singletonList(new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16)));
    }

    /** block coordinates, Shapes.box style */
    public static VoxelShape unit(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new VoxelShape(Collections.singletonList(new AxisAlignedBB(x1, y1, z1, x2, y2, z2)));
    }

    public VoxelShape or(VoxelShape... others) {
        List<AxisAlignedBB> l = new ArrayList<>(boxes);
        for (VoxelShape o : others) l.addAll(o.boxes);
        return new VoxelShape(l);
    }

    public static VoxelShape union(VoxelShape a, VoxelShape... others) { return a.or(others); }

    public boolean isEmpty() { return boxes.isEmpty(); }

    public AxisAlignedBB bounds() {
        if (boxes.isEmpty()) return new AxisAlignedBB(0, 0, 0, 1, 1, 1);
        AxisAlignedBB b = boxes.get(0);
        for (int i = 1; i < boxes.size(); i++) b = b.union(boxes.get(i));
        return b;
    }

    public VoxelShape move(double x, double y, double z) {
        List<AxisAlignedBB> l = new ArrayList<>();
        for (AxisAlignedBB b : boxes) l.add(b.offset(x, y, z));
        return new VoxelShape(l);
    }

    /** rotate about the block centre: degrees clockwise when looking down the positive axis (Create VoxelShaper convention) */
    public VoxelShape rotate(EnumFacing.Axis axis, int degrees) {
        int turns = ((degrees % 360) + 360) % 360 / 90;
        if (turns == 0) return this;
        List<AxisAlignedBB> l = new ArrayList<>();
        for (AxisAlignedBB b : boxes) {
            double[] lo = {b.minX - .5, b.minY - .5, b.minZ - .5}, hi = {b.maxX - .5, b.maxY - .5, b.maxZ - .5};
            for (int t = 0; t < turns; t++) { lo = rot(axis, lo); hi = rot(axis, hi); }
            l.add(new AxisAlignedBB(lo[0] + .5, lo[1] + .5, lo[2] + .5, hi[0] + .5, hi[1] + .5, hi[2] + .5));
        }
        return new VoxelShape(l);
    }

    // 90 degrees: Y (x,z) -> (-z, x) ; X (y,z) -> (-z, y)... matching TerminalBoundingBox CLOCKWISE_90
    private static double[] rot(EnumFacing.Axis a, double[] v) {
        switch (a) {
            case Y: return new double[]{-v[2], v[1], v[0]};
            case X: return new double[]{v[0], v[2], -v[1]};
            default: return new double[]{v[1], -v[0], v[2]};
        }
    }
}
