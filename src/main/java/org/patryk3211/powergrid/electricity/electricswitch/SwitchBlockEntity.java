/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2
 * (also stores the switch's ROTATION, which does not fit in metadata).
 */
package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

public class SwitchBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    private SwitchedWire wire;
    private float maxVoltage;
    private boolean switchState;
    private Float overvoltResistance;
    private boolean isButton;
    private boolean isNormallyClosed;
    private int buttonTimeout = 0;
    private boolean playEffect = false;
    private int rotation;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    public int getRotation4() { return rotation; }

    public void setRotation4(int rotation) {
        this.rotation = rotation & 3;
        markDirty();
        sendData();
        if(world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
    }

    private void overvoltEffect() {
        for(int i = 0; i < 7; i++)
            world.spawnParticle(EnumParticleTypes.CRIT, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
                    (world.rand.nextFloat() - .5f) * .4f, world.rand.nextFloat() * .3f, (world.rand.nextFloat() - .5f) * .4f);
        ModdedSoundEvents.COMPONENT_EXPLODE.playClient(world, pos, 1, 1);
    }

    @Override
    public void electricalTick() {
        applyPower(wire);
        if(wire.isConverged() && Math.abs(wire.potentialDifference()) > maxVoltage && overvoltResistance == null) {
            wire.setState(true);
            // Pick a random resistance for failed switches to spice things up.
            overvoltResistance = world.rand.nextFloat() * 1000f;
            wire.setResistance(overvoltResistance);
            playEffect = true;
            notifyUpdate();
        }
    }

    @Override
    public void tick() {
        super.tick();

        if(isButton && buttonTimeout > 0) {
            --buttonTimeout;
            if(buttonTimeout == 0 && !world.isRemote) {
                var state = world.getBlockState(pos);
                if(state.getBlock() instanceof SwitchBlock block) {
                    world.setBlockState(pos, state.withProperty(SwitchBlock.OPEN, true), 3);
                    block.useSound(world, pos, true);
                }
                setState(false);
            }
        }
    }

    public void setState(boolean state) {
        switchState = state;
        if(overvoltResistance == null)
            wire.setState(state != isNormallyClosed);
        if(isButton && state)
            buttonTimeout = 10;
        if(!world.isRemote)
            notifyUpdate();
    }

    public void setNormallyClosed(boolean normallyClosed) {
        isNormallyClosed = normallyClosed;
    }

    public boolean isNormallyClosed() {
        return isNormallyClosed;
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        int oldRot = rotation;
        rotation = tag.getInteger("Rotation") & 3;
        if(clientPacket && oldRot != rotation && world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
        if(isButton) {
            buttonTimeout = tag.getByte("Timeout");
            isNormallyClosed = tag.getBoolean("NormallyClosed");
            wire.setState(switchState != isNormallyClosed);
        }
        if(tag.hasKey("Overvolted")) {
            overvoltResistance = tag.getFloat("Overvolted");
            if(overvoltResistance <= 0)
                overvoltResistance = 1f;
            wire.setResistance(overvoltResistance);
            wire.setState(true);
            if(tag.getBoolean("Effect") && clientPacket)
                overvoltEffect();
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setInteger("Rotation", rotation);
        if(overvoltResistance != null) {
            tag.setFloat("Overvolted", overvoltResistance);
            if(playEffect && clientPacket) {
                tag.setBoolean("Effect", true);
                playEffect = false;
            }
        }
        if(isButton) {
            tag.setByte("Timeout", (byte) buttonTimeout);
            tag.setBoolean("NormallyClosed", isNormallyClosed);
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        var state = getBlockState();
        if(state == null || !(state.getBlock() instanceof SwitchBlock block))
            throw new IllegalArgumentException("Blocks with SwitchBlockEntity must inherit from SwitchBlock");
        isButton = block.isButton();
        maxVoltage = block.getMaxVoltage();
        switchState = !state.getValue(SwitchBlock.OPEN);
        wire = builder.connectSwitch(resistance(), builder.terminalNode(0), builder.terminalNode(1), switchState);
        if(overvoltResistance != null) {
            wire.setResistance(overvoltResistance);
            wire.setState(true);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        if(overvoltResistance == null)
            return false;
        Lang.translate("gui.damage_header").forGoggles(tooltip);
        Lang.translate("gui.switch.overvolted").style(TextFormatting.GRAY).forGoggles(tooltip);
        return true;
    }
}
