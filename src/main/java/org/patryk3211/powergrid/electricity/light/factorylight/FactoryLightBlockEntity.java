/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * the strip's controller (negative edge / single) owns the shared filament; the other segments add their filament
 * conductance to it (upstream SharedFilamentWire). Instead of swapping in a ProxyElectricBehaviour, a non-controller
 * keeps an idle circuit and the block hands out the controller's behaviour (FactoryLightBlock#getBehaviour).
 */
package org.patryk3211.powergrid.electricity.light.factorylight;

import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.light.fixture.AbstractLightFixtureBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

import javax.annotation.Nullable;

public class FactoryLightBlockEntity extends AbstractLightFixtureBlockEntity {
    private final SharedFilamentWire filament = new SharedFilamentWire();
    private TopLevelSharedFilamentWire masterFilament;
    private BlockPos effectsPos;
    @Nullable
    private BlockPos lastHitBlock;
    /** upstream POWER: 0 = no bulb, 1 = bulb off, 2 = low, 3 = full */
    private int power;

    public FactoryLightBlockEntity() {
        super(false);
        setTickRateLazy(20);
    }

    public static int projectionDistance() {
        return ModdedConfigs.server().electricity.factoryLightProjectionRange.get();
    }

    /** the strip's controller tile (this one when it is a single light or the negative edge) */
    public FactoryLightBlockEntity getController() {
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof FactoryLightBlock block))
            return this;
        var axis = state.getValue(FactoryLightBlock.HORIZONTAL_AXIS);
        BlockPos p = pos;
        FactoryLightBlockEntity found = this;
        for(int i = 0; i < 64; i++) {
            p = FactoryLightBlock.step(p, axis, -1);
            if(!world.isBlockLoaded(p) || !block.joins(world.getBlockState(p), axis))
                break;
            if(world.getTileEntity(p) instanceof FactoryLightBlockEntity f)
                found = f;
        }
        return found;
    }

    public void relink() {
        if(world == null)
            return;
        var controller = getController();
        filament.setSimWire(controller.masterFilament);
    }

    @Override
    public void tick() {
        if(filament.getSimWire() == null && masterFilament != null)
            relink();
        super.tick();
    }

    @Override
    public void tickLazy() {
        super.tickLazy();
        relink();
        if(!world.isRemote)
            projectDown();
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        if(bulbState != null)
            bulbState.runSpecialEffects(world, effectsPos == null ? pos : effectsPos, null);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        masterFilament = new TopLevelSharedFilamentWire(builder.terminalNode(0), builder.terminalNode(1));
        builder.add(masterFilament);
    }

    @Override
    protected void lightBulbChanged() {
        super.lightBulbChanged();
        if(world != null && !world.isRemote)
            setPower(bulbState == null ? 0 : 1);
    }

    @Override
    public SwitchedWire getFilament() {
        return filament;
    }

    @Override
    public int getPowerLevel() {
        return Math.max(power - 1, 0);
    }

    public int getPowerState() {
        return power;
    }

    @Override
    public void setPowerLevel(int bulbPower) {
        setPower(bulbState != null ? bulbPower + 1 : 0);
        projectDown();
    }

    private void setPower(int p) {
        if(p == power)
            return;
        power = p;
        markDirty();
        sendData();
        world.checkLight(pos);
    }

    private void projectDown() {
        var bulbPower = getPowerLevel();
        effectsPos = pos;
        if(lastHitBlock == null)
            lastHitBlock = pos;
        var lightBlock = PGRegistry.block("factory_light_light");
        if(bulbPower > 0) {
            for(int i = 1; i < projectionDistance(); ++i) {
                var p = pos.down(i);
                var state = world.getBlockState(p);
                if(state.getBlock() instanceof FactoryLightLightBlock) {
                    if(state.getValue(FactoryLightLightBlock.POWER) != bulbPower - 1)
                        world.setBlockState(p, state.withProperty(FactoryLightLightBlock.POWER, bulbPower - 1), 3);
                } else if(state.getBlock().isAir(state, world, p) && state.getBlock() == Blocks.AIR) {
                    world.setBlockState(p, lightBlock.getDefaultState().withProperty(FactoryLightLightBlock.POWER, bulbPower - 1), 3);
                } else {
                    if(!lastHitBlock.equals(p)) {
                        lastHitBlock = p;
                        removeLights();
                    }
                    break;
                }
                effectsPos = p;
            }
        } else {
            for(int i = 1; i < projectionDistance(); ++i) {
                var p = pos.down(i);
                if(world.getBlockState(p).getBlock() instanceof FactoryLightLightBlock) {
                    world.setBlockToAir(p);
                } else {
                    break;
                }
            }
        }
    }

    public void removeLights() {
        for(int i = 1; i < projectionDistance(); ++i) {
            var p = pos.down(i);
            var state = world.getBlockState(p);
            if(state.getBlock() instanceof FactoryLightLightBlock)
                world.setBlockToAir(p);
            if(state.getBlock() instanceof FactoryLightBlock)
                break;
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setByte("Power", (byte) power);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        int old = power;
        power = tag.getByte("Power");
        super.read(tag, clientPacket);
        if(clientPacket && old != power && world != null) {
            world.checkLight(pos);
            world.markBlockRangeForRenderUpdate(pos, pos);
        }
    }
}
