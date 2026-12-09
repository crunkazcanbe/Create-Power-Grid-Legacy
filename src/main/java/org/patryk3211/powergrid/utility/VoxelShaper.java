package org.patryk3211.powergrid.utility;

import net.minecraft.util.EnumFacing;

import java.util.EnumMap;
import java.util.Map;

/** Create's VoxelShaper: one shape per facing / axis, made by rotating a source shape. */
public final class VoxelShaper {
    private final Map<EnumFacing, VoxelShape> shapes = new EnumMap<>(EnumFacing.class);

    public VoxelShape get(EnumFacing f) { return shapes.get(f); }
    public VoxelShape get(EnumFacing.Axis a) { return shapes.get(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, a)); }

    /** rotate a north-facing (or any) shape so that its "front" points along {@code to} */
    public static VoxelShape rotateTo(VoxelShape s, EnumFacing from, EnumFacing to) {
        if (from == to) return s;
        // bring source to NORTH
        s = toNorth(s, from);
        switch (to) {
            case NORTH: return s;
            case SOUTH: return s.rotate(EnumFacing.Axis.Y, 180);
            case EAST: return s.rotate(EnumFacing.Axis.Y, 90);
            case WEST: return s.rotate(EnumFacing.Axis.Y, 270);
            case UP: return s.rotate(EnumFacing.Axis.X, 270);
            default: return s.rotate(EnumFacing.Axis.X, 90);
        }
    }

    private static VoxelShape toNorth(VoxelShape s, EnumFacing from) {
        switch (from) {
            case NORTH: return s;
            case SOUTH: return s.rotate(EnumFacing.Axis.Y, 180);
            case EAST: return s.rotate(EnumFacing.Axis.Y, 270);
            case WEST: return s.rotate(EnumFacing.Axis.Y, 90);
            case UP: return s.rotate(EnumFacing.Axis.X, 90);
            default: return s.rotate(EnumFacing.Axis.X, 270);
        }
    }

    public static VoxelShaper forDirectional(VoxelShape s, EnumFacing from) {
        VoxelShaper v = new VoxelShaper();
        for (EnumFacing f : EnumFacing.values()) v.shapes.put(f, rotateTo(s, from, f));
        return v;
    }

    public static VoxelShaper forHorizontal(VoxelShape s, EnumFacing from) { return forDirectional(s, from); }

    public static VoxelShaper forHorizontalAxis(VoxelShape s, EnumFacing.Axis along) {
        return forDirectional(s, EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, along));
    }

    public static VoxelShaper forAxis(VoxelShape s, EnumFacing.Axis along) { return forHorizontalAxis(s, along); }

    public VoxelShaper withVerticalShapes(VoxelShape up) {
        shapes.put(EnumFacing.UP, up);
        shapes.put(EnumFacing.DOWN, up.rotate(EnumFacing.Axis.X, 180));
        return this;
    }
}
