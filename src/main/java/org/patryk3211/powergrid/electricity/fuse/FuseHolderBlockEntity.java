/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.fuse;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.SurfaceElectricBlock;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;

import java.util.List;

public class FuseHolderBlockEntity extends ElectricBlockEntity {
    private ScrollValueBehaviour setting;
    private SwitchedWire fuseWire;

    private FuseState state = FuseState.OPEN;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        setting = new ScrollValueBehaviour(Lang.translateDirect("devices.fuse.setting"), this)
                .withFormatter(i -> Integer.toString(Math.max(1, i)))
                .between(1, 100)
                .unit("generic.unit.amp")
                .onFace((be, dir) -> {
                    var s = getBlockState();
                    return s == null || dir.getOpposite() == s.getValue(SurfaceElectricBlock.FACING);
                });
        setting.setValueSilently(10);
        behaviours.add(setting);
    }

    public FuseState getFuseState() {
        return state;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        fuseWire = builder.connectSwitch(resistance(), builder.terminalNode(0), builder.terminalNode(1), state == FuseState.CLOSED);
    }

    public void playEffect() {
        if(world == null)
            return;
        for(int i = 0; i < 5; i++)
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + .5, pos.getY() + .3, pos.getZ() + .5,
                    (world.rand.nextFloat() - .5f) * .1f, .05f, (world.rand.nextFloat() - .5f) * .1f);
        world.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, pos.getX() + .5, pos.getY() + .3, pos.getZ() + .5, 0, 0, 0);
        ModdedSoundEvents.FUSE_POPS.playClient(world, pos, 1, 1);
    }

    @Override
    public void electricalTick() {
        if(fuseWire.getState()) {
            if(fuseWire.isConverged() && Math.abs(fuseWire.current()) > setting.getValue()) {
                setState(FuseState.BLOWN);
            }
        }
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        var prevState = state;
        state = FuseState.values()[Math.max(0, Math.min(2, tag.getInteger("State")))];
        if(clientPacket && state == FuseState.BLOWN && prevState == FuseState.CLOSED)
            playEffect();
        if(clientPacket && prevState != state && world != null)
            world.markBlockRangeForRenderUpdate(pos, pos);
        fuseWire.setState(state == FuseState.CLOSED);
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setInteger("State", state.ordinal());
    }

    public boolean resetFuse() {
        if(state == FuseState.OPEN || state == FuseState.BLOWN) {
            if(!world.isRemote) {
                setState(FuseState.CLOSED);
                ModdedSoundEvents.FUSE_INSTALL.playOnServer(world, pos);
            }
            return true;
        }
        return false;
    }

    public boolean removeBlown() {
        if(state == FuseState.BLOWN) {
            if(!world.isRemote)
                setState(FuseState.OPEN);
            return true;
        }
        return false;
    }

    public void setState(FuseState state) {
        if(this.state != state) {
            this.state = state;
            if(world != null && !world.isRemote) {
                notifyUpdate();
                var bs = world.getBlockState(pos);
                world.notifyBlockUpdate(pos, bs, bs, 3);
            }
            fuseWire.setState(state == FuseState.CLOSED);
        }
    }
}
