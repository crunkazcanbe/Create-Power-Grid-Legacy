/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.inductionrotor;

import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.sim.calculation.Precalculated;
import org.patryk3211.powergrid.electricity.sim.calculation.PrecalculatedN;
import org.patryk3211.powergrid.electricity.sim.calculation.StampedSupplier;
import org.patryk3211.powergrid.kinetics.generator.rotor.AbstractRotorBlock;
import org.patryk3211.powergrid.kinetics.generator.rotor.RotorBlockEntity;
import org.patryk3211.powergrid.kinetics.generator.winding.WindingBlock;
import org.patryk3211.powergrid.kinetics.generator.winding.WindingBlockEntity;

/** Induction rotor: its field is the average of the winding fields on its 4 sides (windings whose magnetic axis points at it). */
public class InductionRotorBlockEntity extends RotorBlockEntity {
    @SuppressWarnings({"unchecked", "rawtypes"})
    public final PrecalculatedN<Float, StampedSupplier<Precalculated<Float>>> totalField = new PrecalculatedN<>(this::recalculateField, 0.0f);
    protected float fieldMultiplier = 1;

    @Override
    public void initialize() {
        super.initialize();
        canPlace();
        neighborsChanged();
    }

    @Override
    public void initializeClient() {
        super.initializeClient();
        neighborsChanged();
    }

    @Override
    protected float damageRadius() {
        return 0.55f;
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        neighborsChanged();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void neighborsChanged() {
        if(world == null) return;
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof AbstractRotorBlock)) return;
        int index = -1;
        var deps = new StampedSupplier[4];
        for(var dir : EnumFacing.values()) {
            if(dir.getAxis() == state.getValue(AbstractRotorBlock.AXIS))
                continue;
            ++index;
            var p = pos.offset(dir);
            var otherState = world.getBlockState(p);
            if(otherState.getBlock() instanceof WindingBlock winding) {
                if(winding.getMagneticAxis(otherState) != dir.getAxis())
                    continue;
                var be = world.getTileEntity(p);
                if(be instanceof WindingBlockEntity wbe)
                    deps[index] = (StampedSupplier<Precalculated<Float>>) wbe::fieldStrengthCalc;
            }
        }
        totalField.updateDependency(deps);
    }

    /** upstream: an induction rotor cannot sit right next to a large one (they would overlap) */
    public void canPlace() {
        var state = world.getBlockState(pos);
        var thisBlock = state.getBlock();
        var rotorAxis = state.getValue(AbstractRotorBlock.AXIS);
        var small = PGRegistry.block("generator_induction_rotor");
        var large = PGRegistry.block("generator_large_induction_rotor");
        for(var dir : EnumFacing.values()) {
            if(dir.getAxis() == rotorAxis)
                continue;
            EnumFacing.Axis axis2;
            if(dir.getAxis() != EnumFacing.Axis.X && rotorAxis != EnumFacing.Axis.X) axis2 = EnumFacing.Axis.X;
            else if(dir.getAxis() != EnumFacing.Axis.Y && rotorAxis != EnumFacing.Axis.Y) axis2 = EnumFacing.Axis.Y;
            else axis2 = EnumFacing.Axis.Z;
            var off2 = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis2);
            for(int i = -1; i <= 1; ++i) {
                var posInner = pos.offset(dir, 1).offset(off2, i);
                var posOuter = pos.offset(dir, 2).offset(off2, i);
                boolean bad = false;
                if(world.getBlockState(posInner).getBlock() == small && thisBlock == large) bad = true;
                if(world.getBlockState(posInner).getBlock() == large) bad = true;
                if(world.getBlockState(posOuter).getBlock() == large && this instanceof LargeInductionRotorBlockEntity) bad = true;
                if(bad) {
                    world.destroyBlock(pos, true);
                    return;
                }
            }
        }
    }

    private void recalculateField(StampedSupplier<Precalculated<Float>>[] deps, Precalculated<Float>.ValueHandler handler) {
        float sum = 0;
        for(StampedSupplier<Precalculated<Float>> dep : deps) {
            if(dep == null)
                continue;
            var calc = dep.get();
            if(calc != null)
                sum += calc.get();
        }
        handler.emit(sum / deps.length * fieldMultiplier);
    }
}
