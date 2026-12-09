/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.inductionrotor;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.patryk3211.powergrid.electricity.sim.calculation.Precalculated;
import org.patryk3211.powergrid.electricity.sim.calculation.StampedSupplier;
import org.patryk3211.powergrid.kinetics.generator.rotor.AbstractRotorBlock;
import org.patryk3211.powergrid.kinetics.generator.winding.WindingBlock;
import org.patryk3211.powergrid.kinetics.generator.winding.WindingBlockEntity;

/** 3x3 rotor: reads the 12 winding positions two blocks out, field x4. */
public class LargeInductionRotorBlockEntity extends InductionRotorBlockEntity {
    public LargeInductionRotorBlockEntity() {
        fieldMultiplier = 4;
    }

    @Override
    protected float damageRadius() {
        return 1.3f;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void neighborsChanged() {
        if(world == null) return;
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof AbstractRotorBlock)) return;
        int index = -1;
        var deps = new StampedSupplier[12];
        var rotorAxis = state.getValue(AbstractRotorBlock.AXIS);
        for(var dir : EnumFacing.values()) {
            if(dir.getAxis() == rotorAxis)
                continue;
            ++index;
            EnumFacing.Axis axis2;
            if(dir.getAxis() != EnumFacing.Axis.X && rotorAxis != EnumFacing.Axis.X) axis2 = EnumFacing.Axis.X;
            else if(dir.getAxis() != EnumFacing.Axis.Y && rotorAxis != EnumFacing.Axis.Y) axis2 = EnumFacing.Axis.Y;
            else axis2 = EnumFacing.Axis.Z;
            for(int i = -1; i <= 1; ++i) {
                var p = pos.offset(dir, 2).offset(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis2), i);
                final var expected = dir.getAxis();
                deps[index * 3 + i + 1] = (StampedSupplier<Precalculated<Float>>) () -> winding(p, expected);
            }
        }
        totalField.updateDependency(deps);
    }

    private Precalculated<Float> winding(BlockPos p, EnumFacing.Axis expectedAxis) {
        if(world == null || !world.isBlockLoaded(p, false)) return null;
        var otherState = world.getBlockState(p);
        if(otherState.getBlock() instanceof WindingBlock winding && winding.getMagneticAxis(otherState) == expectedAxis) {
            var be = world.getTileEntity(p);
            return be instanceof WindingBlockEntity wbe ? wbe.fieldStrengthCalc() : null;
        }
        return null;
    }

    @Override
    protected AxisAlignedBB createRenderBoundingBox() {
        return new AxisAlignedBB(pos).grow(2);
    }
}
