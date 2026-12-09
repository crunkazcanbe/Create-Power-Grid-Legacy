/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.modulardisplay;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.BehaviourType;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;

import java.util.Collection;
import java.util.Random;

/** Heat of one display module (its coil burns out when overdriven). */
public class DisplaySlotThermal extends BlockEntityBehaviour {
    public static final float BASE_TEMPERATURE = 22.0f;
    public static final float OVERHEAT_TEMPERATURE = 175.0f;
    public static final float SMOKE_START_TEMPERATURE = OVERHEAT_TEMPERATURE - 50f;
    public static final int OVERHEAT_TICKS = 2;

    private final BehaviourType<DisplaySlotThermal> type;
    private final int slotIndex;
    private final Runnable burnoutCallback;

    private float temperature = BASE_TEMPERATURE;
    private int overheatTicks = 0;
    private float lastSyncedTemperature = BASE_TEMPERATURE;
    private final Collection<AbstractElectricWire> heatSources;

    private final float thermalMass;
    private final float dissipationFactor;

    public DisplaySlotThermal(ISmartTile be, int slotIndex, float thermalMass, float dissipationFactor,
                              Runnable burnoutCallback, Collection<AbstractElectricWire> heatSources) {
        super(be);
        this.slotIndex = slotIndex;
        this.type = new BehaviourType<>("display_slot_thermal_" + slotIndex);
        this.thermalMass = thermalMass;
        this.dissipationFactor = dissipationFactor;
        this.burnoutCallback = burnoutCallback;
        this.heatSources = heatSources;
    }

    @Override
    public BehaviourType<?> getType() {
        return type;
    }

    public boolean hasOverheated() {
        return temperature >= OVERHEAT_TEMPERATURE && overheatTicks >= OVERHEAT_TICKS;
    }

    @Override
    public void tick() {
        thermalTick();
    }

    /** upstream ticks this both as a behaviour and again from the display tile (while overheating is on) */
    public void thermalTick() {
        if(hasOverheated())
            return;
        if(!getWorld().isRemote) {
            if(!(blockEntity instanceof ModularDisplayBlockEntity be) || be.getModule(slotIndex) == null)
                return;
            float power = -dissipationFactor * (temperature - BASE_TEMPERATURE);
            for(var source : heatSources) {
                if(!source.isConverged())
                    return;
                power += source.power();
            }
            temperature += power / 20f / thermalMass;
            if(!Float.isFinite(temperature))
                temperature = BASE_TEMPERATURE;
            if(temperature > OVERHEAT_TEMPERATURE + 10)
                temperature = OVERHEAT_TEMPERATURE + 10;
            if(power < 0 && temperature < 22f)
                temperature = 22f;
            if(temperature >= OVERHEAT_TEMPERATURE && power > 0) {
                ++overheatTicks;
            } else if(power < 0) {
                overheatTicks = 0;
            }
            if(hasOverheated()) {
                if(burnoutCallback != null)
                    burnoutCallback.run();
                resetTemperature();
            }
            boolean crossedSmokeThreshold = (lastSyncedTemperature >= SMOKE_START_TEMPERATURE) != (temperature >= SMOKE_START_TEMPERATURE);
            if(crossedSmokeThreshold || Math.abs(temperature - lastSyncedTemperature) > 1f) {
                lastSyncedTemperature = temperature;
                blockEntity.sendData();
            }
        }
        if(temperature >= SMOKE_START_TEMPERATURE)
            spawnSmokeParticles(getWorld(), getPos(), getWorld().rand);
    }

    private void spawnSmokeParticles(World world, BlockPos pos, Random random) {
        float cellX = (slotIndex % 2 * 8 + 4) / 16f;
        float cellY = ((1 - slotIndex / 2) * 8 + 4) / 16f;
        float chance = (temperature - SMOKE_START_TEMPERATURE) / 50f;
        if(random.nextFloat() > chance) return;
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof ModularDisplayBlock)) return;
        EnumFacing facing = state.getValue(ModularDisplayBlock.HORIZONTAL_FACING);
        float x, z, y = pos.getY() + cellY + random.nextFloat() * 0.1f;
        float offset = 2 / 16f;
        switch(facing) {
            case NORTH -> { x = pos.getX() + cellX; z = pos.getZ() - offset + random.nextFloat() * 0.05f; }
            case SOUTH -> { x = pos.getX() + (1 - cellX); z = pos.getZ() + offset + 1 - random.nextFloat() * 0.05f; }
            case WEST -> { x = pos.getX() - offset + random.nextFloat() * 0.05f; z = pos.getZ() + (1 - cellX); }
            case EAST -> { x = pos.getX() + offset + 1 - random.nextFloat() * 0.05f; z = pos.getZ() + cellX; }
            default -> { x = pos.getX() + .5f; z = pos.getZ() + .5f; }
        }
        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0f, 0.05f, 0.0f);
    }

    public float getTemperature() {
        return temperature;
    }

    public void resetTemperature() {
        temperature = BASE_TEMPERATURE;
        overheatTicks = 0;
    }

    @Override
    public void write(NBTTagCompound nbt, boolean clientPacket) {
        nbt.setFloat("SlotTemp_" + slotIndex, temperature);
    }

    @Override
    public void read(NBTTagCompound nbt, boolean clientPacket) {
        if(nbt.hasKey("SlotTemp_" + slotIndex))
            temperature = nbt.getFloat("SlotTemp_" + slotIndex);
    }
}
