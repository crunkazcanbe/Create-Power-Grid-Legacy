/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.light.bulb;

import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.SmartBlockEntity;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;

/** Filament temperature / burn-out of a bulb in a fixture (upstream LightBulbState + LightBulb.SimpleState). */
public class LightBulbState implements ElectricBehaviour.SyncAppender {
    protected final LightBulb bulb;
    protected final IFixtureEntity fixtureLogic;
    protected final SmartBlockEntity fixtureBE;

    protected float temperature;
    protected boolean burned;
    private int overheatTicks;
    private boolean playEffect;
    private boolean cooldown;

    private Float cachedAmbientTemperature = null;

    @Nullable
    protected EnumDyeColor color;

    public <F extends SmartBlockEntity & IFixtureEntity> LightBulbState(LightBulb bulb, F fixture) {
        this.bulb = bulb;
        this.fixtureBE = fixture;
        this.fixtureLogic = fixture;
        this.burned = false;
    }

    protected void applyPower(double power) {
        if(burned)
            return;
        double energy = power / 20.0;
        temperature += (float) (energy / bulb.thermalMass);
        if(energy < 0 && temperature < cachedAmbientTemperature)
            temperature = cachedAmbientTemperature;
    }

    protected void updatePowerLevel(int newLevel) {
        newLevel = bulb.clampPowerLevel(newLevel);
        if(newLevel != fixtureLogic.getPowerLevel()) {
            fixtureLogic.setPowerLevel(newLevel);
        }
    }

    public int getPowerLevel() {
        return fixtureLogic.getPowerLevel();
    }

    private void burnEffect() {
        var world = fixtureBE.getLevel();
        if(world.isRemote) {
            var p = fixtureBE.getBlockPos();
            for(int i = 0; i < 6; i++)
                world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, p.getX() + .5, p.getY() + .5, p.getZ() + .5,
                        (world.rand.nextDouble() - .5) * .1, world.rand.nextDouble() * .1, (world.rand.nextDouble() - .5) * .1);
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, p.getX() + .5, p.getY() + .5, p.getZ() + .5, 0, .03, 0);
        }
    }

    public void tick() {
        if(burned)
            return;
        var world = fixtureBE.getLevel();
        if(cachedAmbientTemperature == null) {
            cachedAmbientTemperature = ThermalBehaviour.getAmbientTemperature(world, fixtureBE.getBlockPos());
        }
        if(!world.isRemote) {
            var filament = fixtureLogic.getFilament();
            float dissipatedPower = bulb.dissipationFactor * (temperature - cachedAmbientTemperature);
            if(filament.isConverged()) {
                applyPower(filament.power() - dissipatedPower);
                cooldown = false;
            } else if(filament.getNetwork() == null) {
                if(cooldown) {
                    applyPower(-dissipatedPower);
                } else {
                    cooldown = true;
                }
            }
            if(!Float.isFinite(temperature))
                temperature = cachedAmbientTemperature;
            filament.setResistance(bulb.resistanceFunction(temperature));

            if (isOverheated() && overheatTicks++ >= 4) {
                burned = true;
                playEffect = true;
                filament.setState(false);
                updatePowerLevel(0);
                fixtureBE.notifyUpdate();
                return;
            } else if (!isOverheated()) {
                overheatTicks = 0;
            }
            int powerLevel = 0;
            if(temperature > 1400f) {
                powerLevel = 2;
            } else if(temperature > 1200f) {
                powerLevel = 1;
            }
            updatePowerLevel(powerLevel);
        }
    }

    public void runSpecialEffects(World level, BlockPos pos, @Nullable EnumFacing facing) {
        if(burned || level.isRemote || getPowerLevel() == 0)
            return;
        bulb.specialEffects(level, pos, facing);
    }

    public boolean isOverheated() {
        return temperature >= bulb.overheatTemperature;
    }

    public boolean isBurned() {
        return burned;
    }

    public float resistance() {
        return bulb.resistanceFunction(temperature);
    }

    public float getTemperature() {
        return temperature;
    }

    public ItemStack toStack() {
        return new ItemStack(bulb);
    }

    public boolean isOf(Item item) {
        return this.bulb == item;
    }

    public LightBulb getBulb() {
        return bulb;
    }

    /** glow alpha (upstream SimpleState#getAlpha) */
    public float getAlpha() {
        int powerLevel = fixtureLogic.getPowerLevel();
        var x = Mth.clamp((temperature - 600f) / (1400f - 600f), 0, 1);
        float base = x * x;
        if(powerLevel == 2) return 1;
        if(powerLevel == 1) return Math.max(0.5625f, base);
        return base;
    }

    public void write(NBTTagCompound nbt) {
        nbt.setString("Bulb", bulb.getRegistryName().toString());
        nbt.setFloat("Temperature", temperature);
        if(burned)
            nbt.setBoolean("Burned", true);
        if(playEffect) {
            nbt.setBoolean("Effect", true);
            playEffect = false;
        }
        if(color != null)
            nbt.setInteger("Color", color.ordinal());
    }

    public void read(NBTTagCompound nbt) {
        if(getBulbItem(nbt) != bulb) {
            PowerGrid.LOGGER.error("Bulb item validation failed");
            return;
        }
        temperature = nbt.getFloat("Temperature");
        burned = nbt.getBoolean("Burned");
        fixtureLogic.getFilament().setState(!burned);
        if(nbt.getBoolean("Effect")) {
            burnEffect();
        }
        if(bulb.canBeDyed() && nbt.hasKey("Color")) {
            color = EnumDyeColor.values()[nbt.getInteger("Color")];
        } else {
            color = null;
        }
    }

    @Nullable
    public static LightBulb getBulbItem(NBTTagCompound nbt) {
        if(!nbt.hasKey("Bulb"))
            return null;
        var item = Item.REGISTRY.getObject(new ResourceLocation(nbt.getString("Bulb")));
        if(!(item instanceof LightBulb lb)) {
            PowerGrid.LOGGER.error("Tried to use a non light bulb item for light bulb state");
            return null;
        }
        return lb;
    }

    public boolean setColor(EnumDyeColor color) {
        if(bulb.canBeDyed()) {
            this.color = color;
            return true;
        }
        return false;
    }

    @Nullable
    public EnumDyeColor getColor() {
        return color;
    }

    @Override
    public void writeToSync(PacketBuffer buffer) {
        buffer.writeFloat(temperature);
    }

    @Override
    public void readFromSync(PacketBuffer buffer) {
        temperature = buffer.readFloat();
    }
}
