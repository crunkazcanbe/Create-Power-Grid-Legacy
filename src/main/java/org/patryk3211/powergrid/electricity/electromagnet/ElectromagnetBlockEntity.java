/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream ElectromagnetBlockEntity + MagnetizingBehaviour (world mode: items lying under the magnet; Create Legacy+ has
 * no belt processing hooks, so belt mode is left out). Items with Forge Energy get charged instead.
 */
package org.patryk3211.powergrid.electricity.electromagnet;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.energy.CapabilityEnergy;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;

public class ElectromagnetBlockEntity extends ElectricBlockEntity {
    public static final int CYCLE = 240;
    public static final int COLLAPSE_TIME = 220;
    public static final int ENTITY_SCAN = 10;

    private ElectricWire wire;
    public int prevRunningTicks, runningTicks;
    public boolean running;
    private int entityScanCooldown;
    @Nullable
    public Vec3d target;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void electricalTick() {
        applyPower(wire);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }

    public float getFieldStrength() {
        if(wire == null) return 0;
        double I = wire.current();
        if(isVirtual())
            I = wire.potentialDifference() * wire.conductance();
        double field = Math.abs(I * 0.1);
        if(field < 0.25)
            return 0;
        return (float) field;
    }

    public int getRunningTickSpeed() {
        float speed = getFieldStrength();
        if(speed == 0)
            return 0;
        return Mth.lerpInt(Mth.clamp(Math.abs(speed) / 32f, 0, 1), 1, 60);
    }

    private boolean tryProcessInWorld(EntityItem itemEntity, boolean simulate) {
        var item = itemEntity.getItem();
        var recipe = MagnetizingRecipes.find(item);
        if(recipe == null) {
            int power = (int) (wire.power() * ModdedConfigs.server().electricity.forgeEnergyPerWatt.getF()) * Math.max(1, runningTicks);
            return tryTransferPower(item, power, simulate) > 0;
        }
        if(simulate)
            return true;
        for(ItemStack result : recipe.roll(world.rand)) {
            var created = new EntityItem(world, itemEntity.posX, itemEntity.posY, itemEntity.posZ, result);
            created.setDefaultPickupDelay();
            created.motionX = (world.rand.nextDouble() - .5) * .1;
            created.motionZ = (world.rand.nextDouble() - .5) * .1;
            world.spawnEntity(created);
        }
        item.shrink(1);
        if(item.isEmpty()) itemEntity.setDead();
        return true;
    }

    public static int tryTransferPower(ItemStack item, int power, boolean simulate) {
        if(item.getCount() != 1 || !item.hasCapability(CapabilityEnergy.ENERGY, null))
            return 0;
        var storage = item.getCapability(CapabilityEnergy.ENERGY, null);
        return storage == null || !storage.canReceive() ? 0 : storage.receiveEnergy(Math.max(power, 0), simulate);
    }

    @Override
    public void tick() {
        super.tick();
        if(wire != null) {
            float R = resistance();
            wire.setResistance(running ? R * 0.5f : R);
        }

        if(!running) {
            if(!world.isRemote || isVirtual()) {
                if(getFieldStrength() == 0)
                    return;
                if(entityScanCooldown > 0)
                    entityScanCooldown--;
                if(entityScanCooldown <= 0) {
                    entityScanCooldown = ENTITY_SCAN;
                    for(var itemEntity : world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(pos.down()).shrink(.125f))) {
                        if(itemEntity.isDead || !itemEntity.onGround)
                            continue;
                        if(!tryProcessInWorld(itemEntity, true))
                            continue;
                        start(itemEntity.getPositionVector().add(0, 0.25f, 0));
                        return;
                    }
                }
            }
            return;
        }

        if(world.isRemote && runningTicks == -COLLAPSE_TIME) {
            prevRunningTicks = COLLAPSE_TIME;
            return;
        }

        if(world.isRemote) {
            var r = world.rand;
            float particleChance = getFieldStrength() / 8f;
            if(runningTicks < COLLAPSE_TIME - 10 && r.nextFloat() < particleChance) {
                Vec3d p0 = new Vec3d(pos.getX() + .5, pos.getY() - .6, pos.getZ() + .5);
                Vec3d p1 = target != null ? target.add(0, 0.1, 0) : p0.add(0, -1, 0);
                double t = r.nextFloat();
                world.spawnParticle(EnumParticleTypes.ENCHANTMENT_TABLE, p0.x + (p1.x - p0.x) * t + (r.nextFloat() - .5) * .2,
                        p0.y + (p1.y - p0.y) * t + (r.nextFloat() - .5) * .2, p0.z + (p1.z - p0.z) * t + (r.nextFloat() - .5) * .2, 0, 0.05, 0);
            }
        }

        if(runningTicks == COLLAPSE_TIME && getFieldStrength() != 0) {
            applyInWorld();
            if(!world.isRemote)
                sendData();
        }

        if((!world.isRemote || isVirtual()) && runningTicks > CYCLE) {
            running = false;
            sendData();
            return;
        }

        prevRunningTicks = runningTicks;
        runningTicks += getRunningTickSpeed();
        if(prevRunningTicks < COLLAPSE_TIME && runningTicks >= COLLAPSE_TIME) {
            runningTicks = COLLAPSE_TIME;
            if(world.isRemote && !isVirtual())
                runningTicks = -COLLAPSE_TIME;
        }

        if(!world.isRemote && prevRunningTicks < COLLAPSE_TIME - 5 && runningTicks >= COLLAPSE_TIME - 5)
            ModdedSoundEvents.MAGNETIZING.playOnServer(world, pos, 0.5f, 1);

        if(running && getFieldStrength() == 0 && !world.isRemote) {
            running = false;
            sendData();
        }
    }

    private void start(Vec3d target) {
        running = true;
        prevRunningTicks = 0;
        runningTicks = 0;
        this.target = target;
        sendData();
    }

    private void applyInWorld() {
        if(world.isRemote)
            return;
        for(var itemEntity : world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(pos.down()))) {
            if(itemEntity.isDead || !itemEntity.onGround)
                continue;
            entityScanCooldown = 0;
            if(tryProcessInWorld(itemEntity, false)) {
                target = itemEntity.getPositionVector();
                sendData();
            }
            break;
        }
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setBoolean("Running", running);
        tag.setInteger("Ticks", runningTicks);
        if(target != null) {
            var t = new NBTTagCompound();
            t.setFloat("X", (float) target.x);
            t.setFloat("Y", (float) target.y);
            t.setFloat("Z", (float) target.z);
            tag.setTag("Target", t);
        }
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        running = tag.getBoolean("Running");
        prevRunningTicks = runningTicks = tag.getInteger("Ticks");
        if(tag.hasKey("Target")) {
            var t = tag.getCompoundTag("Target");
            target = new Vec3d(t.getFloat("X"), t.getFloat("Y"), t.getFloat("Z"));
        } else {
            target = null;
        }
    }
}
