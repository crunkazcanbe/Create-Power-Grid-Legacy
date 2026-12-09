package org.patryk3211.powergrid.base;

import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.util.EnumFacing;

/** Power Grid's custom block state properties + the 1.20 vanilla ones it uses (same names, so upstream blockstates match). */
public final class CustomProperties {
    private CustomProperties() {}
    public static final PropertyBool ALONG_FIRST_AXIS = PropertyBool.create("axis_along_first");
    public static final PropertyInteger ROTATION_4 = PropertyInteger.create("rotation", 0, 3);
    public static final PropertyDirection FACING = PropertyDirection.create("facing");
    public static final PropertyDirection HORIZONTAL_FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    public static final PropertyEnum<EnumFacing.Axis> HORIZONTAL_AXIS = PropertyEnum.create("axis", EnumFacing.Axis.class, EnumFacing.Axis.X, EnumFacing.Axis.Z);
    public static final PropertyEnum<EnumFacing.Axis> AXIS = PropertyEnum.create("axis", EnumFacing.Axis.class);
    public static final PropertyBool POWERED = PropertyBool.create("powered");
    public static final PropertyBool OPEN = PropertyBool.create("open");
    public static final PropertyBool LIT = PropertyBool.create("lit");
}
