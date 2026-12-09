/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.punchcard;

import net.minecraft.block.Block;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricKineticBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Mth;

import javax.annotation.Nullable;
import java.util.List;

/** Punch card reader: terminal 0 = common, 1..8 = the bits of the row under the read head (switch closed = hole). */
public class PunchCardReaderBlockEntity extends ElectricKineticBlockEntity {
    private SwitchedWire[] wires;
    public float prevAngle;
    public float angle;
    private int oldIndex = -1;
    private ItemStack card = ItemStack.EMPTY;

    public ItemStack currentItem() {
        return card;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        electricBehaviour.reducedSync();
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    private float getChaseSpeed() {
        float speed = getSpeed();
        var s = getBlockState();
        var facing = s == null ? EnumFacing.NORTH : s.getValue(PunchCardReaderBlock.HORIZONTAL_FACING);
        if(facing == EnumFacing.NORTH || facing == EnumFacing.EAST)
            speed = -speed;
        return speed / 256f;
    }

    public int getRedstoneOutput() {
        return card.isEmpty() ? 0 : Math.min(Mth.floor(angle), 15);
    }

    @Override
    public void electricalTick() {
        if(wires == null) return;
        for(int i = 0; i < 8; ++i)
            applyPower(wires[i]);
        var index = card.isEmpty() ? -1 : Math.min(Mth.floor(angle), 15);
        if(index != oldIndex) {
            byte value = index < 0 ? 0 : PunchCardItem.data(card)[index];
            for(int i = 0; i < 8; ++i)
                wires[i].setState((value & (1 << i)) != 0);
            world.playSound(null, pos, SoundEvents.BLOCK_WOOD_BUTTON_CLICK_OFF, SoundCategory.BLOCKS, 0.25f, 1.5f);
            world.updateComparatorOutputLevel(pos, getBlockType());
            oldIndex = index;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if(!card.isEmpty()) {
            prevAngle = angle;
            angle += getChaseSpeed();
            if(angle > 16) angle = 16;
            if(angle < 0) angle = 0;
        }
    }

    @Override
    protected void read(NBTTagCompound compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        prevAngle = angle = compound.getFloat("Angle");
        card = compound.hasKey("Card") ? new ItemStack(compound.getCompoundTag("Card")) : ItemStack.EMPTY;
    }

    @Override
    protected void write(NBTTagCompound compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.setFloat("Angle", angle);
        if(!card.isEmpty()) compound.setTag("Card", card.writeToNBT(new NBTTagCompound()));
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(9);
        wires = new SwitchedWire[8];
        var common = builder.terminalNode(0);
        for(int i = 0; i < 8; ++i)
            wires[i] = builder.connectSwitch(resistance(), common, builder.terminalNode(i + 1), false);
    }

    public boolean insertCard(ItemStack stack) {
        if(!card.isEmpty()) return false;
        card = stack.copy();
        card.setCount(1);
        angle = prevAngle = 0;
        oldIndex = -2;
        markDirty();
        sendData();
        return true;
    }

    public ItemStack extractCard() {
        var c = card;
        card = ItemStack.EMPTY;
        oldIndex = -2;
        markDirty();
        sendData();
        return c;
    }

    public void dropItems() {
        if(!card.isEmpty() && world != null && !world.isRemote)
            Block.spawnAsEntity(world, pos, card);
        card = ItemStack.EMPTY;
    }
}
