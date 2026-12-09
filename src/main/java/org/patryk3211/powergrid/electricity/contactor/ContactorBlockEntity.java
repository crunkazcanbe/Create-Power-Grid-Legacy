/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.contactor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

import javax.annotation.Nullable;
import java.util.*;

public class ContactorBlockEntity extends ElectricBlockEntity {
    protected ElectricWire coil;

    @Nullable
    protected SwitchedWire switch1;
    protected SwitchedWire switch2;

    protected int splitCooldown;

    protected boolean state;
    protected final Set<ContactorBlockEntity> external = new HashSet<>();

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        electricBehaviour.reducedSync();
    }

    private void checkPos(BlockPos pos, boolean newState, List<BlockPos> checkQueue) {
        if(pos.equals(this.pos))
            return;
        if(world.getTileEntity(pos) instanceof ContactorBlockEntity be) {
            if(newState) {
                be.addExternal(this);
            } else {
                be.removeExternal(this);
            }
            checkQueue.add(pos);
        }
    }

    private void setState(boolean newState) {
        if(newState || external.isEmpty()) {
            if(switch1 != null) {
                switch1.setState(newState);
                switch2.setState(newState);
            } else if(newState) {
                electricBehaviour.rebuildCircuit(false);
            }
        }
        if(state != newState) {
            if(!world.isRemote) {
                if(newState) {
                    ModdedSoundEvents.CONTACTOR_ON.playOnServer(world, pos);
                } else {
                    ModdedSoundEvents.CONTACTOR_OFF.playOnServer(world, pos);
                }
            }

            var checkQueue = new ArrayList<BlockPos>();
            checkQueue.add(pos);
            var checkedSet = new HashSet<BlockPos>();
            var bs = getBlockState();
            var axis = bs == null || !(bs.getBlock() instanceof ContactorBlock) ? EnumFacing.Axis.X : bs.getValue(ContactorBlock.HORIZONTAL_AXIS);
            axis = axis == EnumFacing.Axis.X ? EnumFacing.Axis.Z : EnumFacing.Axis.X;
            var plus = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis);

            while(!checkQueue.isEmpty()) {
                var checkPos = checkQueue.remove(0);
                if(!checkedSet.add(checkPos))
                    continue;
                checkPos(checkPos.offset(plus), newState, checkQueue);
                checkPos(checkPos.offset(plus.getOpposite()), newState, checkQueue);
            }
        }
        state = newState;
        markDirty();
        updateComparators();
    }

    private void addExternal(ContactorBlockEntity be) {
        external.add(be);
        if(!state) {
            if(switch1 == null) {
                electricBehaviour.rebuildCircuit(false);
            } else {
                splitCooldown = 0;
            }
            if(switch1 != null) {
                switch1.setState(true);
                switch2.setState(true);
            }
            updateComparators();
        }
    }

    private void removeExternal(ContactorBlockEntity be) {
        external.remove(be);
        if(external.isEmpty() && !state && switch1 != null) {
            switch1.setState(false);
            switch2.setState(false);
            updateComparators();
        }
    }

    private void updateComparators() {
        if(world != null)
            world.updateComparatorOutputLevel(pos, getBlockType());
    }

    @Override
    public void initialize() {
        super.initialize();
        // Apply state read from NBT
        var state = this.state;
        this.state = false;
        setState(state);
    }

    @Override
    public void electricalTick() {
        applyPower(switch1);
        applyPower(switch2);
        applyPower(coil);

        var I = Math.abs(coil.current());
        if(coil.isConverged()) {
            if(I > 2.0f) {
                setState(true);
                splitCooldown = 0;
            } else if(I < 2.0f * ModdedConfigs.server().electricity.holdingCurrentPercent.getF()) {
                setState(false);
            }
        }
        if(!state && external.isEmpty() && switch1 != null && splitCooldown++ >= 100) {
            electricBehaviour.rebuildCircuit(false);
        }
    }

    public int getSignal() {
        return switch1 == null || !switch1.getState() ? 0 : 15;
    }

    @Override
    public void remove() {
        // Removed contactor as external holder of state
        if(world != null && !world.isRemote && electricBehaviour != null)
            setState(false);
        super.remove();
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if(!clientPacket) {
            state = tag.getBoolean("State");
        } else {
            setState(tag.getBoolean("State"));
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setBoolean("State", state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(6);
        coil = builder.connect(resistance("coil"), builder.terminalNode(0), builder.terminalNode(1));

        if(state || (external != null && !external.isEmpty())) {
            splitCooldown = 0;
            switch1 = builder.connectSwitch(resistance("switch"), builder.terminalNode(2), builder.terminalNode(3), state);
            switch2 = builder.connectSwitch(resistance("switch"), builder.terminalNode(4), builder.terminalNode(5), state);
        } else {
            switch1 = null;
            switch2 = null;
        }
    }
}
