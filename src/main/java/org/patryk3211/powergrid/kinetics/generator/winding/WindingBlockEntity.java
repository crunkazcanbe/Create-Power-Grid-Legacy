/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.generator.winding;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.calculation.Precalculated;
import org.patryk3211.powergrid.electricity.sim.calculation.Precalculated1;
import org.patryk3211.powergrid.electricity.sim.calculation.StampedSupplier;
import org.patryk3211.powergrid.electricity.sim.special.LRSeriesWire;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Supplier;

/**
 * A winding (field coil) block. All windings joined through generator housings form one group whose coils are in series:
 * the group "owner" (the start block of the winding with the lowest position) holds the single LR coil element
 * (L = 0.01 R, R = coil count x 7.5 ohm) and every block's terminals lead to it (ProxyElectricBehaviour). The magnetic field
 * the windings give the induction rotors comes from the owner coil current: B = coilConstant * (Isat tanh(1.5 I / Isat) + 0.05 I) + 0.001.
 *
 * 1.12 port: the group is recomputed from the blocks (on neighbour change / lazily) instead of upstream's incremental
 * owner / parallel bookkeeping; the result (series coil per housing group) is the same.
 */
public class WindingBlockEntity extends ElectricBlockEntity {
    private float resistance = 0.1f;
    private int totalCoilCount = 0;
    private LRSeriesWire coilWire;
    private final Precalculated1<Float, StampedSupplier<LRSeriesWire>> fieldValue = new Precalculated1<>(WindingBlockEntity::fieldCalc, 0.001f);
    private float I = 0, Vprev = 0;
    @Nullable private BlockPos ownerPos;
    private boolean rebuild = true;

    public WindingBlockEntity() {
        fieldValue.updateDependency(() -> coilWire);
        setTickRateLazy(40);
    }

    public static float coilConstant() {
        return ModdedConfigs.server().kinetics.generatorControls.windingCoilConstant.getF();
    }

    private static double fieldStrength(double current) {
        final float I_sat = ModdedConfigs.server().kinetics.generatorControls.fieldSaturationCurrent.getF();
        current = (I_sat * Math.tanh(1.5 * current / I_sat)) + current * 0.05;
        return current * coilConstant() + 0.001;
    }

    private static void fieldCalc(Supplier<LRSeriesWire> coilSupplier, Precalculated<Float>.ValueHandler handler) {
        var coil = coilSupplier.get();
        if(coil == null || !coil.isConverged())
            return;
        double Bprev = handler.get();
        double B = fieldStrength(coil.current());
        if(Bprev * B < 0) {
            handler.emit((float) (0.001 * Math.signum(B)));
        } else {
            handler.emit((float) B);
        }
    }

    private WindingBlock block() {
        return (WindingBlock) getBlockType();
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        return new ProxyElectricBehaviour(this, this::effectiveOwner);
    }

    /** null = this block is the owner (acts as a normal electric block) */
    @Nullable
    private BlockPos effectiveOwner() {
        if(ownerPos == null || ownerPos.equals(pos)) return null;
        return ownerPos;
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        var thermal = ThermalBehaviour.fromConfig(this);
        if(thermal != null) {
            thermal.overheatCallback(() -> block().walk(world, pos, (p, s) -> world.destroyBlock(p, false)));
        }
        return thermal;
    }

    /** the field strength calculation of this winding's group (null while unknown) */
    @Nullable
    public Precalculated<Float> fieldStrengthCalc() {
        var owner = ownerTE();
        if(owner == null || owner.coilWire == null || owner.totalCoilCount == 0)
            return null;
        return owner.fieldValue;
    }

    @Nullable
    private WindingBlockEntity ownerTE() {
        if(ownerPos == null) return null;
        if(ownerPos.equals(pos)) return this;
        if(!world.isBlockLoaded(ownerPos, false)) return null;
        var te = world.getTileEntity(ownerPos);
        return te instanceof WindingBlockEntity w ? w : null;
    }

    // ------------------------------------------------------------------ group
    private void runOf(BlockPos start, Set<BlockPos> run) {
        block().walk(world, start, (p, s) -> run.add(p));
    }

    /** BFS over windings joined through housings (upstream checkParallelPosition) */
    private void recomputeGroup() {
        var wb = block();
        Set<BlockPos> all = new HashSet<>();
        Set<BlockPos> mains = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>();
        todo.add(pos);
        while(!todo.isEmpty()) {
            var p = todo.poll();
            if(all.contains(p)) continue;
            var state = world.getBlockState(p);
            if(!(state.getBlock() instanceof WindingBlock)) continue;
            Set<BlockPos> run = new LinkedHashSet<>();
            runOf(p, run);
            all.addAll(run);
            var main = wb.getMainBlockPos(world, p);
            if(main != null) mains.add(main);
            var axis = wb.getParallelCheckAxis(state);
            for(var rp : run) {
                var rs = world.getBlockState(rp);
                for(var dir : new EnumFacing[]{EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis), EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, axis)}) {
                    var checkPos = rp.offset(dir);
                    if(!world.isBlockLoaded(checkPos, false)) continue;
                    var checkState = world.getBlockState(checkPos);
                    if(!(checkState.getBlock() instanceof IWindingConnectable conn)) continue;
                    if(!conn.canConnect(checkState, dir.getOpposite())) continue;
                    if(checkState.getBlock() instanceof WindingBlock) {
                        if(checkState.getValue(WindingBlock.AXIS) == rs.getValue(WindingBlock.AXIS)) todo.add(checkPos);
                    } else {
                        var sideOut = conn.getOtherSide(checkState, dir.getOpposite());
                        var p2 = checkPos.offset(sideOut);
                        var s2 = world.getBlockState(p2);
                        if(s2.getBlock() instanceof WindingBlock w2 && w2.canConnect(s2, sideOut.getOpposite())
                                && s2.getValue(WindingBlock.AXIS) == rs.getValue(WindingBlock.AXIS))
                            todo.add(p2);
                    }
                }
            }
        }
        BlockPos owner = null;
        for(var m : mains) if(owner == null || m.toLong() < owner.toLong()) owner = m;
        boolean changed = !Objects.equals(owner, ownerPos) || totalCoilCount != all.size();
        ownerPos = owner;
        totalCoilCount = all.size();
        resistance = totalCoilCount * BlockValues.resistance(getBlockType());
        if(coilWire != null && effectiveOwner() == null)
            coilWire.setLR(resistance * 0.01f, resistance);
        if(changed && electricBehaviour instanceof ProxyElectricBehaviour proxy)
            proxy.targetChanged();
        if(changed && !world.isRemote) {
            markDirty();
            sendData();
        }
    }

    public void onNeighborChanged(BlockPos neighborPos) {
        rebuild = true;
    }

    @Override
    public void initialize() {
        recomputeGroup();
        rebuild = false;
        super.initialize();
    }

    @Override
    public void initializeClient() {
        recomputeGroup();
        rebuild = false;
        super.initializeClient();
    }

    @Override
    public void tick() {
        if(rebuild && world != null) {
            rebuild = false;
            recomputeGroup();
            // the whole group follows (their own tile entities recompute next tick)
        }
        super.tick();
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        if(world != null) recomputeGroup();
    }

    public int getCoilCount() {
        return totalCoilCount;
    }

    public float windingCurrent() {
        var owner = ownerTE();
        if(owner == null || owner.coilWire == null || !owner.coilWire.isConverged())
            return 0;
        return (float) owner.coilWire.current();
    }

    @Override
    public void electricalTick() {
        float current = windingCurrent();
        if(thermalBehaviour != null)
            thermalBehaviour.applyTickPower(current * current * resistance());
        markDirty();
    }

    @Override
    public void remove() {
        super.remove();
        // neighbours of the group recompute (the coil changes size)
        if(world != null && !world.isRemote && ownerPos != null && !ownerPos.equals(pos)) {
            var owner = ownerTE();
            if(owner != null) owner.rebuild = true;
        }
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        I = tag.getFloat("I");
        Vprev = tag.getFloat("Vprev");
        if(coilWire != null)
            coilWire.setCurrent(I, Vprev);
        fieldValue.setValue((float) fieldStrength(I));
        if(clientPacket) {
            ownerPos = tag.hasKey("Owner") ? BlockPos.fromLong(tag.getLong("Owner")) : null;
            totalCoilCount = tag.getInteger("Coils");
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(coilWire != null) {
            tag.setFloat("I", (float) coilWire.current());
            tag.setFloat("Vprev", (float) coilWire.getVprev());
        }
        if(clientPacket) {
            if(ownerPos != null) tag.setLong("Owner", ownerPos.toLong());
            tag.setInteger("Coils", totalCoilCount);
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        var R = Math.max(resistance, resistance());
        coilWire = new LRSeriesWire(R * 0.01f, R, builder.terminalNode(0), builder.terminalNode(1));
        coilWire.setCurrent(I, Vprev);
        I = 0;
        Vprev = 0;
        builder.add(coilWire);
    }
}
