/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.ElectricKineticBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;
import java.util.List;

public class HvBreakerBlockEntity extends ElectricKineticBlockEntity implements IHaveGoggleInformation {
    @Nullable
    private SwitchedWire wire;
    private ScrollValueBehaviour setting;

    protected LinearChaser charge = new LinearChaser().startWithValue(0);
    protected boolean prevState, state, wasCharged;
    private boolean redstoneState;
    private int splitCooldown;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        // upstream HvBreakerScrollBehaviour: 0 = Off, else trip current in A
        setting = new ScrollValueBehaviour(Lang.translateDirect("gui.hv_breaker.setting"), this)
                .withFormatter(i -> i == 0 ? "Off" : Integer.toString(i))
                .between(0, 100)
                .unit("generic.unit.amp")
                .onFace((be, dir) -> {
                    var s = getBlockState();
                    return s == null || dir == s.getValue(HvBreakerBlock.HORIZONTAL_FACING);
                });
        behaviours.add(setting);
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public float calculateImpact() {
        return this.lastStressApplied = BlockValues.impact(getBlockType());
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        charge.chase(1, getChaseSpeed());
        if(state)
            return;
        sendData();
    }

    private float getChaseSpeed() {
        return Mth.clamp(Math.abs(getSpeed()) / 80 / 20, 0, 1);
    }

    @Override
    public void initialize() {
        super.initialize();
        redstoneState = world.getRedstonePowerFromNeighbors(pos) > 0;
    }

    public void trigger() {
        if(world == null || world.isRemote)
            return;
        var redstone = world.getRedstonePowerFromNeighbors(pos) > 0;
        if(redstone && !redstoneState && (charge.getValue() == 1 || state)) {
            state = !state;
            if(wire != null) {
                wire.setState(state);
            } else {
                electricBehaviour.rebuildCircuit(false);
            }
            charge.setValueNoUpdate(state ? 1 : 0);
            (state ? ModdedSoundEvents.BREAKER_ON : ModdedSoundEvents.BREAKER_OFF).playOnServer(world, pos);
            markDirty(); sendData();
        }
        redstoneState = redstone;
    }

    @Override
    public void tick() {
        if(!world.isRemote)
            applyPower(wire);

        super.tick();
        prevState = state;
        charge.tickChaser();

        if(world.isRemote)
            return;
        if(getChaseSpeed() != 0 && !charge.settled()) {
            int soundRate = (int) (1 / (getChaseSpeed() * 10)) + 1;
            float pitch = charge.getValue() + 0.5f;
            if(((int) world.getTotalWorldTime()) % soundRate == 0)
                world.playSound(null, pos, SoundEvents.BLOCK_WOOD_BUTTON_CLICK_OFF, SoundCategory.BLOCKS, .25f, pitch);
            wasCharged = false;
        } else if(charge.getValue() == 1 && !wasCharged) {
            world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS, .25f, 1.5f);
            world.updateComparatorOutputLevel(pos, getBlockType());
            wasCharged = true;
        }

        if(wire != null) {
            if(state && setting.getValue() != 0 && wire.isConverged()) {
                if(Math.abs(wire.current()) > setting.getValue()) {
                    state = false;
                    wire.setState(false);
                    charge.setValueNoUpdate(0);
                    ModdedSoundEvents.BREAKER_OFF.playOnServer(world, pos);
                    markDirty(); sendData();
                }
            }
            if(!state && splitCooldown++ >= 100) {
                GlobalElectricNetworks.getWorldNetworks(world).scheduleIslandDiscovery(wire.getNetwork());
                electricBehaviour.rebuildCircuit(false);
            }
        }
    }

    public int getSignal() {
        if(state)
            return 15;
        if(charge.getValue() == 1)
            return 1;
        return 0;
    }

    public float getCharge(float pt) { return charge.getValue(pt); }
    public float getStateLerp(float pt) { return (prevState ? 1 : 0) + ((state ? 1 : 0) - (prevState ? 1 : 0)) * pt; }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setTag("Charge", charge.writeNBT());
        compound.setBoolean("State", state);
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        charge.readNBT(compound.getCompoundTag("Charge"), clientPacket);
        if(compound.hasKey("Charge"))
            charge.setValueNoUpdate(compound.getCompoundTag("Charge").getFloat("Value"));
        state = compound.getBoolean("State");
        if(wire != null) {
            wire.setState(state);
        } else if(state) {
            electricBehaviour.rebuildCircuit(false);
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        if(state) {
            splitCooldown = 0;
            wire = builder.connectSwitch(resistance(), builder.terminalNode(0), builder.terminalNode(1), state);
        } else {
            wire = null;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.hv_breaker.status").style(TextFormatting.GRAY).forGoggles(tooltip);
        Lang.Builder line;
        if(state) {
            line = Lang.translate("gui.hv_breaker.closed").style(TextFormatting.RED);
        } else {
            line = Lang.translate("gui.hv_breaker.open").style(TextFormatting.GREEN);
        }
        if(charge.getValue() == 1) {
            line.text(" - ").add(Lang.translate("gui.hv_breaker.charged"));
        }
        line.forGoggles(tooltip, 1);
        return true;
    }
}
