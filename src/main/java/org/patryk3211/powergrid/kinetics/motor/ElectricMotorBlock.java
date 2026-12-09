/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.motor;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import nl.melonstudios.create.util.interfaces.IRotate;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.kinetics.base.ElectricKineticBlock;
import org.patryk3211.powergrid.kinetics.servo.ServoBlockEntity;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;

/** electric_motor, constant_speed_motor and servo (same block shape family; the shaft comes out of FACING). */
public class ElectricMotorBlock extends ElectricKineticBlock {
    public static final PropertyDirection FACING = CustomProperties.FACING;

    public enum Kind { MOTOR, CONSTANT, SERVO }

    public static final VoxelShape NORTH_SHAPE = VoxelShape.union(
            VoxelShape.box(3, 3, 0.5, 13, 13, 15.5),
            VoxelShape.box(2.5, 2.5, 10.5, 13.5, 13.5, 15.5)
    );
    public static final VoxelShape UP_SHAPE = VoxelShape.union(
            VoxelShape.box(3, 0.5, 3, 13, 15.5, 13),
            VoxelShape.box(2.5, 0.5, 2.5, 13.5, 5.5, 13.5)
    );
    private static final VoxelShape SERVO_NORTH = VoxelShape.union(
            VoxelShape.box(3, 3, 0.5, 13, 13, 15.5),
            VoxelShape.box(2.5, 2.5, 0.5, 13.5, 13.5, 3.5)
    );
    private static final VoxelShape SERVO_UP = VoxelShape.union(
            VoxelShape.box(3, 0.5, 3, 13, 15.5, 13),
            VoxelShape.box(2.5, 12.5, 2.5, 13.5, 15.5, 13.5)
    );

    private static final TerminalBoundingBox[] NORTH_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 5, 13, 14, 7, 14, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 9, 13, 14, 11, 14, 16).withColor(IDecoratedTerminal.BLUE)
    };
    private static final TerminalBoundingBox[] SERVO_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 4, 12.5, 14, 6, 13.5, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 10, 12.5, 14, 12, 13.5, 16).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 7, 12.5, 14, 9, 13.5, 16).withColor(IDecoratedTerminal.GREEN)
    };

    public final Kind kind;

    public ElectricMotorBlock(Kind kind) {
        super(Material.IRON);
        this.kind = kind;
        if(kind == Kind.SERVO)
            setTerminalCollection(DirectionalElectricBlock.directionalNorthTerminals(this, SERVO_TERMINALS, SERVO_NORTH, SERVO_UP));
        else
            setTerminalCollection(DirectionalElectricBlock.directionalNorthTerminals(this, NORTH_TERMINALS, NORTH_SHAPE, UP_SHAPE));
        tile(switch(kind) {
            case MOTOR -> ElectricMotorBlockEntity::new;
            case CONSTANT -> ConstantSpeedMotorBlockEntity::new;
            case SERVO -> ServoBlockEntity::new;
        });
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        builder.add(FACING);
    }

    private static EnumFacing preferredFacing(World world, BlockPos pos) {
        EnumFacing preferred = null;
        for(EnumFacing side : EnumFacing.VALUES) {
            IBlockState s = world.getBlockState(pos.offset(side));
            if(s.getBlock() instanceof IRotate r && r.hasShaftTowards(world, pos.offset(side), s, side.getOpposite())) {
                if(preferred != null && preferred.getAxis() != side.getAxis()) { preferred = null; break; }
                preferred = side;
            }
        }
        return preferred == null ? null : preferred.getOpposite();
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        EnumFacing preferred = preferredFacing(ctx.world, ctx.pos);
        if(preferred == null || ctx.isSneaking()) {
            EnumFacing look = ctx.getNearestLookingDirection();
            return getDefaultState().withProperty(FACING, ctx.isSneaking() ? look : look.getOpposite());
        }
        return getDefaultState().withProperty(FACING, preferred.getOpposite());
    }

    @Override
    public EnumFacing.Axis getRotationAxis(IBlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(World world, BlockPos pos, IBlockState state, EnumFacing face) {
        return face == state.getValue(FACING);
    }

    @Override
    public IBlockState getRotatedBlockState(IBlockState state, EnumFacing face) {
        EnumFacing f = state.getValue(FACING);
        return f.getAxis() == face.getAxis() ? null : state.withProperty(FACING, f.rotateAround(face.getAxis()));
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        IBlockState n = getRotatedBlockState(state, side);
        if(n == null) return false;
        if(!world.isRemote) nl.melonstudios.create.util.Utils.setBlockKineticTESafe(world, pos, n, 3);
        return true;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }

    /** upstream appendProperties: series resistance and the voltage for full speed. Speed grows with V^2 (P = V^2 / R),
     *  so a low voltage barely turns it: below ~16 V (default config) it stays under 1 RPM, i.e. 0 */
    @Override
    public void addInformation(net.minecraft.item.ItemStack stack, @javax.annotation.Nullable World world, List<String> tooltip, net.minecraft.client.util.ITooltipFlag flag) {
        if(this != org.patryk3211.powergrid.collections.PGRegistry.block("electric_motor")) return;
        float R = org.patryk3211.powergrid.config.BlockValues.resistance(this);
        float torque = org.patryk3211.powergrid.config.BlockValues.capacity(this) * org.patryk3211.powergrid.kinetics.base.KineticsUtil.torqueForStress();
        double perRpm = torque / org.patryk3211.powergrid.kinetics.base.KineticsUtil.CONVERSION_CONSTANT;   // W per RPM
        var g = net.minecraft.util.text.TextFormatting.GRAY; var o = net.minecraft.util.text.TextFormatting.GOLD;
        tooltip.add(g + org.patryk3211.powergrid.utility.Lang.translate("tooltip.resistance.series").string() + " " + o + org.patryk3211.powergrid.utility.NumberFormats.formatPrecise(R) + " \u03a9");
        tooltip.add(g + org.patryk3211.powergrid.utility.Lang.translate("tooltip.voltage.max").string() + " " + o + (int) Math.sqrt(256 * perRpm * R) + " V");
        tooltip.add(net.minecraft.util.text.TextFormatting.DARK_GRAY + "Speed ~ V\u00b2: " + (int) Math.ceil(Math.sqrt(perRpm * R)) + " V = 1 RPM, 120 V = "
                + (int) (120 * 120 / R / perRpm) + " RPM");
    }
}
