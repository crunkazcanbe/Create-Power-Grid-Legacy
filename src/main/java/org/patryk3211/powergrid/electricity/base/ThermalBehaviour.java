/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy).
 */
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.BehaviourType;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ISmartTile;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;

public class ThermalBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<ThermalBehaviour> TYPE = new BehaviourType<>("thermal");
    public static final float STANDARD_TEMPERATURE = 22.0f;
    public static final float ABSOLUTE_ZERO = -273.15f;
    public static final int OVERHEAT_TICKS = 2;

    public static final int OVERHEAT_PARTICLES = 1;
    public static final int OVERHEAT_EXPLOSION = 2;
    public static final int IGNORE_EXTRA_COOLING = 4;

    private float temperature;
    private float prevTemperature;
    private int overheatTicks;

    private float cachedAmbientTemperature;

    // thermalMass = dE/dT
    private float thermalMass;
    // dissipation coefficient * area
    private float dissipationFactor;
    private final float overheatTemperature;

    /** cooling air streams (1.12: Create Legacy+ encased fans), keyed by their source; the supplier says if it still blows */
    private final Map<Object, Float> coolingAir = new HashMap<>();
    private final Map<Object, BooleanSupplier> coolingAlive = new HashMap<>();
    private float totalCoolingFactorMultiplier;

    private BlockPos trackedBehaviour;

    private int behaviourFlags = OVERHEAT_PARTICLES | OVERHEAT_EXPLOSION;
    private Runnable overheatCallback;
    private boolean firstTick = true;

    private IParticleGenerator particleGenerator = null;

    protected ThermalBehaviour(ISmartTile be, float thermalMass, float dissipationFactor, float overheatTemperature) {
        super(be);
        this.thermalMass = thermalMass;
        this.dissipationFactor = dissipationFactor;
        this.overheatTemperature = overheatTemperature;

        this.temperature = -1000;
        this.totalCoolingFactorMultiplier = 1.0f;

        if(!shouldOverheat()) {
            // Overheating disabled but some devices still need the temperature in their behaviour.
            behaviourFlags = 0;
        }
    }

    public static float getAmbientTemperature(World level, BlockPos pos) {
        return 13.65f * level.getBiome(pos).getDefaultTemperature() + 7.1f;
    }

    @Nullable
    public static ThermalBehaviour simple(ISmartTile be, float thermalMass, float dissipationFactor, float overheatTemperature) {
        if(!shouldOverheat())
            return null;
        return new ThermalBehaviour(be, thermalMass, dissipationFactor, overheatTemperature);
    }

    @Nonnull
    public static ThermalBehaviour always(ISmartTile be, float thermalMass, float dissipationFactor, float overheatTemperature) {
        return new ThermalBehaviour(be, thermalMass, dissipationFactor, overheatTemperature);
    }

    @Nullable
    public static ThermalBehaviour simple(ISmartTile be, float thermalMass, float dissipationFactor) {
        return simple(be, thermalMass, dissipationFactor, 175.0f);
    }

    @Nullable
    public static ThermalBehaviour forMaxPower(ISmartTile be, float thermalMass, float power) {
        return forMaxPower(be, thermalMass, power, 175.0f);
    }

    @Nullable
    public static ThermalBehaviour fromConfig(ISmartTile be) {
        var block = be.self().getWorld().getBlockState(be.self().getPos()).getBlock();
        return forMaxPower(be, BlockValues.thermalMass(block), BlockValues.thermalPower(block));
    }

    @Nullable
    public static ThermalBehaviour fromConfig(ISmartTile be, float overheatTemperature) {
        var block = be.self().getWorld().getBlockState(be.self().getPos()).getBlock();
        return forMaxPower(be, BlockValues.thermalMass(block), BlockValues.thermalPower(block), overheatTemperature);
    }

    public static float dissipationFactor(float power, float temperature) {
        return power / (temperature - STANDARD_TEMPERATURE);
    }

    @Nullable
    public static ThermalBehaviour forMaxPower(ISmartTile be, float thermalMass, float power, float overheatTemperature) {
        var targetTemperature = overheatTemperature - 25;
        return simple(be, thermalMass, dissipationFactor(power, targetTemperature), overheatTemperature);
    }

    @Nullable
    public static <T extends ISmartTile & IElectricEntity> ThermalBehaviour forVoltageAtResistance(T be, float voltage, float thermalMass) {
        return forVoltageAtResistance(be, voltage, be.resistance(), thermalMass, 175);
    }

    @Nullable
    public static <T extends ISmartTile & IElectricEntity> ThermalBehaviour forVoltageAtResistance(T be, float voltage, float resistance, float thermalMass) {
        return forMaxPower(be, thermalMass, voltage * voltage / resistance, 175);
    }

    @Nullable
    public static <T extends ISmartTile & IElectricEntity> ThermalBehaviour forVoltageAtResistance(T be, float voltage, float resistance, float thermalMass, float overheatTemperature) {
        return forMaxPower(be, thermalMass, voltage * voltage / resistance, overheatTemperature);
    }

    public static boolean shouldExplode() {
        return ModdedConfigs.server().electricity.explosiveDeconstruction.get();
    }

    public static boolean shouldOverheat() {
        return ModdedConfigs.server().electricity.overheating.get();
    }

    public ThermalBehaviour behaviourFlags(int flags) {
        behaviourFlags = flags;
        return this;
    }

    public ThermalBehaviour overheatCallback(Runnable callback) {
        this.overheatCallback = callback;
        return this;
    }

    public ThermalBehaviour particleGenerator(IParticleGenerator generator) {
        this.particleGenerator = generator;
        return this;
    }

    public void track(@Nullable ThermalBehaviour other) {
        if(other == this || other == null) {
            this.trackedBehaviour = null;
            return;
        }
        this.trackedBehaviour = other.getPos();
    }

    public float maxPower() {
        return (overheatTemperature - cachedAmbientTemperature) * dissipationFactor;
    }

    public float getOverheatTemperature() {
        return overheatTemperature;
    }

    public void resetTemperature() {
        this.temperature = cachedAmbientTemperature;
    }

    public void setDissipationFactor(float dissipationFactor) {
        this.dissipationFactor = dissipationFactor;
    }

    public void setThermalMass(float mass) {
        this.thermalMass = mass;
    }

    /** an air stream (fan) cools this device; {@code alive} tells when it stops */
    public void addCoolingMultiplier(Object current, float value, BooleanSupplier alive) {
        if((behaviourFlags & IGNORE_EXTRA_COOLING) != 0)
            return;
        var tracked = trackedBehaviour != null ? get(getWorld(), trackedBehaviour, TYPE) : null;
        if(tracked != null) {
            tracked.addCoolingMultiplier(current, value, alive);
        } else {
            var currentValue = coolingAir.get(current);
            if (currentValue != null) {
                totalCoolingFactorMultiplier -= currentValue;
                if (totalCoolingFactorMultiplier < 1)
                    totalCoolingFactorMultiplier = 1;
            }
            coolingAir.put(current, value);
            coolingAlive.put(current, alive);
            totalCoolingFactorMultiplier += value;
        }
    }

    public void removeCoolingMultiplier(Object current) {
        if((behaviourFlags & IGNORE_EXTRA_COOLING) != 0)
            return;
        var tracked = trackedBehaviour != null ? get(getWorld(), trackedBehaviour, TYPE) : null;
        if(tracked != null) {
            tracked.removeCoolingMultiplier(current);
        } else {
            var currentValue = coolingAir.remove(current);
            coolingAlive.remove(current);
            if (currentValue != null)
                totalCoolingFactorMultiplier -= currentValue;
        }
    }

    @Override
    public void tick() {
        super.tick();

        if(firstTick) {
            firstTick = false;
            cachedAmbientTemperature = getAmbientTemperature(getWorld(), getPos());
            return;
        }
        if(temperature < ABSOLUTE_ZERO) {
            temperature = cachedAmbientTemperature;
        }

        var world = getWorld();
        var pos = getPos();
        if(!world.isRemote || blockEntity.isVirtual()) {
            var tracked = trackedBehaviour != null ? get(world, trackedBehaviour, TYPE) : null;
            if (tracked != null) {
                this.temperature = tracked.temperature;
            }

            Iterator<Map.Entry<Object, Float>> iter = coolingAir.entrySet().iterator();
            while(iter.hasNext()) {
                var entry = iter.next();
                var alive = coolingAlive.get(entry.getKey());
                if(alive == null || !alive.getAsBoolean()) {
                    totalCoolingFactorMultiplier -= entry.getValue();
                    coolingAlive.remove(entry.getKey());
                    iter.remove();
                }
            }

            if (tracked == null) {
                // Dissipate energy
                float dissipatedPower = dissipationFactor * totalCoolingFactorMultiplier * (temperature - cachedAmbientTemperature);
                temperature -= dissipatedPower / 20f / thermalMass;
                if (dissipatedPower > 0 && temperature < cachedAmbientTemperature)
                    temperature = cachedAmbientTemperature;
                if (dissipatedPower != 0)
                    blockEntity.self().markDirty();
            }
            if (!Float.isFinite(temperature)) {
                // Reset if something went wrong.
                temperature = cachedAmbientTemperature;
                prevTemperature = cachedAmbientTemperature;
            }
            var temperatureDelta = temperature - prevTemperature;
            prevTemperature = temperature;

            if(isOverheated()) {
                if(temperatureDelta > 0 && overheatTicks++ >= OVERHEAT_TICKS) {
                    // Overheated for 3 ticks and temperature keeps rising,
                    // no more excuses, this device is exploding.
                    if (overheatCallback != null)
                        overheatCallback.run();
                    if ((behaviourFlags & OVERHEAT_EXPLOSION) != 0 && !blockEntity.isVirtual()) {
                        explode(world, pos, world.getBlockState(pos), 1.0f);
                    }
                } else if(temperatureDelta <= 0) {
                    // Overheated but temperature is falling, the device is safe this time.
                    overheatTicks = 0;
                    if(temperature > overheatTemperature + 10) {
                        temperature = overheatTemperature + 10;
                        blockEntity.sendData();
                    }
                }
            }
        } else {
            var tracked = trackedBehaviour != null ? get(world, trackedBehaviour, TYPE) : null;
            if (tracked != null) {
                this.temperature = tracked.temperature;
            }

            if(((behaviourFlags & OVERHEAT_PARTICLES) != 0) && temperature >= overheatTemperature - 50) {
                var random = world.rand;
                float chance = (temperature - overheatTemperature + 100) / 100;
                if (random.nextFloat() < chance) {
                    if (particleGenerator == null) {
                        double x = pos.getX() + random.nextDouble();
                        double y = pos.getY() + random.nextDouble();
                        double z = pos.getZ() + random.nextDouble();
                        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0f, 0.05f, 0.0f);
                    } else {
                        particleGenerator.generate((x, y, z) ->
                                        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0f, 0.05f, 0.0f),
                                random);
                    }
                }
            }
        }
    }

    public static void explode(World world, BlockPos pos, IBlockState state, float power) {
        if(shouldExplode()) {
            // This block must be broken first to allow for damage to propagate.
            world.destroyBlock(pos, false);
            world.newExplosion(null, pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f, power, false, true);
        } else {
            // Break block without exploding.
            world.destroyBlock(pos, false);
        }
    }

    public boolean isOverheated() {
        return temperature >= overheatTemperature;
    }

    public void applyTickPower(double power) {
        if(Double.isFinite(power)) {
            var energy = power / 20f;
            temperature += (float) (energy / thermalMass);
        }
    }

    public void applyWirePower(@Nullable AbstractElectricWire wire) {
        if(wire == null)
            return;
        if(wire.isConverged()) {
            var network = wire.getNetwork();
            if(network != null) {
                if(wire.getNode1() != null && network.isLeaf(wire.getNode1()))
                    return;
                if(wire.getNode2() != null && network.isLeaf(wire.getNode2()))
                    return;
            }
            applyTickPower(wire.power());
        }
    }

    @Override
    public void read(NBTTagCompound nbt, boolean clientPacket) {
        super.read(nbt, clientPacket);
        temperature = nbt.getFloat("Temperature");
    }

    @Override
    public void write(NBTTagCompound nbt, boolean clientPacket) {
        super.write(nbt, clientPacket);
        nbt.setFloat("Temperature", temperature);
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    public float getTemperature() {
        return temperature;
    }

    public void setTemperature(float temperature) {
        this.temperature = temperature;
    }

    /** "X was blown up by an overloaded Y" (death.attack.powergrid.overloaded_machine) */
    public static class MachineOverloadDamageSource extends DamageSource {
        private final String machineKey;

        public MachineOverloadDamageSource(String machineKey) {
            super("overloaded_machine");
            this.machineKey = machineKey;
            setExplosion();
        }

        @Override
        public ITextComponent getDeathMessage(EntityLivingBase killed) {
            return new TextComponentTranslation("death.attack." + damageType, killed.getDisplayName(), new TextComponentTranslation(machineKey));
        }
    }

    @FunctionalInterface
    public interface IParticleGenerator {
        void generate(IParticleConsumer consumer, Random random);
    }

    @FunctionalInterface
    public interface IParticleConsumer {
        void accept(double x, double y, double z);
    }
}
