/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.light.fixture;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.light.bulb.IFixtureEntity;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulbState;

import javax.annotation.Nullable;

public abstract class AbstractLightFixtureBlockEntity extends ElectricBlockEntity implements IFixtureEntity {
    @Nullable
    protected LightBulbState bulbState;
    protected final boolean dyeable;

    protected AbstractLightFixtureBlockEntity(boolean dyeable) {
        this.dyeable = dyeable;
    }

    @Override
    public void initialize() {
        super.initialize();
        if(!world.isRemote)
            electricBehaviour.setSyncAppender(bulbState);
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        if(bulbState != null) {
            bulbState.tick();
            setUnsaved();
        }
    }

    protected void lightBulbChanged() {
        var filament = getFilament();
        if(bulbState == null) {
            filament.setState(false);
        } else {
            filament.setResistance(bulbState.resistance());
            filament.setState(!bulbState.isBurned());
        }
        electricBehaviour.setSyncAppender(bulbState);
        if(world != null && !world.isRemote) {
            notifyUpdate();
        }
    }

    @Nullable
    public LightBulbState getBulbState() {
        return bulbState;
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(bulbState != null) {
            bulbState.write(tag);
        }
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        var currentItem = bulbState != null ? bulbState.getBulb() : null;
        var nbtItem = LightBulbState.getBulbItem(tag);
        if(currentItem != nbtItem) {
            bulbState = nbtItem == null ? null : new LightBulbState(nbtItem, this);
        }
        if(bulbState != null) {
            bulbState.read(tag);
        }
        lightBulbChanged();
    }

    public boolean replaceBulb(EntityPlayer player, EnumHand hand, ItemStack usedStack) {
        boolean result = replaceBulbInternal(player, hand, usedStack);
        if(result) {
            lightBulbChanged();
            if(!world.isRemote) {
                setPowerLevel(0);
            }
        }
        return result;
    }

    private boolean replaceBulbInternal(EntityPlayer player, EnumHand hand, ItemStack usedStack) {
        if(usedStack == null || usedStack.isEmpty()) {
            if(bulbState == null)
                return false;
            if(!world.isRemote) {
                if(!bulbState.isBurned())
                    player.setHeldItem(hand, bulbState.toStack());
                bulbState = null;
            }
            return true;
        } else {
            if(bulbState == null) {
                if(!world.isRemote) {
                    if(usedStack.getItem() instanceof LightBulb bulb) {
                        bulbState = new LightBulbState(bulb, this);
                        ItemStack off = player.getHeldItemOffhand();
                        if(dyeable && bulb.canBeDyed() && off.getItem() == Items.DYE)
                            bulbState.setColor(EnumDyeColor.byDyeDamage(off.getMetadata()));
                        if (!player.isCreative())
                            usedStack.shrink(1);
                    }
                }
                return true;
            } else if(bulbState.isBurned()) {
                if(!world.isRemote) {
                    bulbState = null;
                }
                return true;
            } else if(bulbState.isOf(usedStack.getItem()) && usedStack.getCount() < usedStack.getMaxStackSize()) {
                if(!world.isRemote) {
                    if(!player.isCreative())
                        usedStack.grow(1);
                    bulbState = null;
                }
                return true;
            } else if(player.isCreative()) {
                bulbState = null;
                return true;
            }
        }
        return false;
    }

    public boolean setColor(EnumDyeColor color) {
        if(bulbState == null || !dyeable)
            return false;
        if(bulbState.setColor(color)) {
            notifyUpdate();
            return true;
        }
        return false;
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(pos);
    }
}
