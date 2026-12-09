/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.modulardisplay;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.EnumHand;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import nl.melonstudios.create.item.ItemWrench;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;

/**
 * Split-flap style display: 4 module slots; a coil per slot advances its sheet one character per current pulse (>= 0.5 A
 * through the coil to the common), the reset terminal brings it back to the first page (upstream ModularDisplayBlockEntity).
 */
public class ModularDisplayBlockEntity extends ElectricBlockEntity {
    public static final int SLOT_COUNT = 4;
    private AbstractElectricWire[] wires;
    public final DisplayModule[] modules = new DisplayModule[SLOT_COUNT];
    private DisplaySlotThermal[] slotThermals;
    private final ScrollValueBehaviour[] typeValues = new ScrollValueBehaviour[SLOT_COUNT];
    private final boolean[] removeBlankingPage = new boolean[SLOT_COUNT];

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        slotThermals = new DisplaySlotThermal[SLOT_COUNT];
        for(int i = 0; i < SLOT_COUNT; i++) {
            final int slot = i;
            // module type of each slot (upstream: one ScrollOptionBehaviour following the last hit slot)
            var v = new ScrollValueBehaviour(Lang.builder().translate("devices.modular_display.module_type").text(" " + (i + 1)).component(), this);
            v.between(0, DisplayModuleType.values().length - 1);
            v.withFormatter(t -> Lang.translate(DisplayModuleType.byId(t).langKey).string());
            v.nbtKey("ModuleType" + i);
            v.onFace((t, dir) -> {
                var s = getBlockState();
                return s != null && s.getBlock() instanceof ModularDisplayBlock && dir == s.getValue(ModularDisplayBlock.HORIZONTAL_FACING) && modules[slot] != null;
            });
            v.withCallback(value -> onSlotTypeChanged(slot, value));
            typeValues[i] = v;
            behaviours.add(v);

            slotThermals[i] = new DisplaySlotThermal(this, slot, .15f, 25 / (125 - 22f),
                    () -> {
                        modules[slot] = null;
                        emptySlotWires(slot);
                        markUpdated();
                        if(!world.isRemote)
                            PGNet.CHANNEL.sendToAllAround(new DisplayBurnoutPacket(pos, slot),
                                    new NetworkRegistry.TargetPoint(world.provider.getDimension(), pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 64));
                    },
                    Arrays.asList(wires[slot * 3], wires[slot * 3 + 1], wires[slot * 3 + 2]));
            behaviours.add(slotThermals[i]);
        }
    }

    private void onSlotTypeChanged(int slot, int value) {
        if(modules[slot] == null) return;
        DisplayModuleType type = DisplayModuleType.byId(value);
        if(modules[slot].type == type) return;
        modules[slot] = new DisplayModule(type, 0, false, modules[slot].getColor());
        markUpdated();
        defaultSlotWires(slot);
    }

    @Nullable
    public DisplayModule getModule(int index) {
        return index < 0 || index >= SLOT_COUNT ? null : modules[index];
    }

    public void interact(int slotIndex, EntityPlayer player) {
        if(slotIndex < 0 || slotIndex >= SLOT_COUNT) return;
        ItemStack held = player.getHeldItemMainhand();
        DisplayModule current = modules[slotIndex];
        if(held.isEmpty() && player.isSneaking()) {
            if(current == null) return;
            ItemStack drop = new ItemStack(PGRegistry.item("display_module"));
            if(!player.inventory.addItemStackToInventory(drop))
                player.dropItem(drop, false);
            modules[slotIndex] = null;
            slotThermals[slotIndex].resetTemperature();
            emptySlotWires(slotIndex);
            markUpdated();
            return;
        }
        if(held.getItem() != PGRegistry.item("display_module")) {
            if(held.getItem() instanceof ItemWrench) {
                removeBlankingPage[slotIndex] = !removeBlankingPage[slotIndex];
                setIndex(slotIndex, 0);
                setHalfClick(slotIndex, false);
                defaultSlotWires(slotIndex);
                markUpdated();
            }
            return;
        }
        if(current != null) return;
        modules[slotIndex] = new DisplayModule(DisplayModuleType.ZERO_TO_NINE, 0, false, EnumDyeColor.WHITE);
        typeValues[slotIndex].setValueSilently(0);
        if(!player.isCreative()) held.shrink(1);
        defaultSlotWires(slotIndex);
        markUpdated();
    }

    public void setColor(int slotIndex, EnumDyeColor color) {
        if(modules[slotIndex] == null) return;
        modules[slotIndex] = modules[slotIndex].withColor(color);
        markUpdated();
    }

    private void markUpdated() {
        markDirty();
        if(world != null && !world.isRemote)
            sendData();
    }

    private void defaultSlotWires(int slotIndex) {
        var negative = (SwitchedWire) wires[slotIndex * 3 + 1];
        var reset = (SwitchedWire) wires[slotIndex * 3 + 2];
        reset.setState(false);
        negative.setState(true);
    }

    private void emptySlotWires(int slotIndex) {
        var negative = (SwitchedWire) wires[slotIndex * 3 + 1];
        var reset = (SwitchedWire) wires[slotIndex * 3 + 2];
        reset.setState(false);
        negative.setState(false);
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        NBTTagList slotList = new NBTTagList();
        for(int i = 0; i < SLOT_COUNT; i++)
            slotList.appendTag(new NBTTagString(modules[i] != null ? modules[i].serialize() : ""));
        int[] rbp = new int[SLOT_COUNT];
        for(int i = 0; i < SLOT_COUNT; i++) rbp[i] = removeBlankingPage[i] ? 1 : 0;
        tag.setTag("slots", slotList);
        tag.setIntArray("rbp", rbp);
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if(tag.hasKey("slots", Constants.NBT.TAG_LIST)) {
            NBTTagList slotList = tag.getTagList("slots", Constants.NBT.TAG_STRING);
            for(int i = 0; i < Math.min(slotList.tagCount(), SLOT_COUNT); i++) {
                modules[i] = DisplayModule.deserialize(slotList.getStringTagAt(i));
                if(modules[i] != null) {
                    typeValues[i].setValueSilently(modules[i].type.ordinal());
                    if(!clientPacket) defaultSlotWires(i);
                }
            }
        }
        if(tag.hasKey("rbp", Constants.NBT.TAG_INT_ARRAY)) {
            var rbp = tag.getIntArray("rbp");
            for(int i = 0; i < Math.min(rbp.length, SLOT_COUNT); i++)
                removeBlankingPage[i] = rbp[i] == 1;
        }
    }

    public void setIndex(int slotIndex, int digit) {
        if(modules[slotIndex] != null)
            modules[slotIndex] = modules[slotIndex].withIndex(digit);
    }

    public void add1ToIndex(int slotIndex) {
        if(modules[slotIndex] != null)
            modules[slotIndex] = modules[slotIndex].withIndex(modules[slotIndex].getIndex() + 1);
    }

    public void setHalfClick(int slotIndex, boolean halfClick) {
        if(modules[slotIndex] != null)
            modules[slotIndex] = modules[slotIndex].withHalfClick(halfClick);
    }

    @Override
    public void tick() {
        super.tick();
        if(ThermalBehaviour.shouldOverheat() && slotThermals != null) {
            for(int i = 0; i < SLOT_COUNT; i++)
                if(modules[i] != null)
                    slotThermals[i].thermalTick();
        }
    }

    @Override
    public void electricalTick() {
        if(wires == null) return;
        for(AbstractElectricWire wire : wires) applyPower(wire);
        boolean updated = false;
        boolean playSound = false;
        for(int i = 0; i < SLOT_COUNT; i++) {
            var coilNodeToNegative = (SwitchedWire) wires[i * 3 + 1];
            var coilNodeToReset = (SwitchedWire) wires[i * 3 + 2];
            var negCurrent = Math.abs(coilNodeToNegative.current());
            var resetCurrent = Math.abs(coilNodeToReset.current());
            var module = modules[i];
            if(module == null) continue;
            // every sheet has its characters + a blank page + the first character again (smooth wrap)
            var charCount = removeBlankingPage[i] ? module.getDisplayTextureCharacterCount() - 1 : module.getDisplayTextureCharacterCount();
            if(negCurrent >= .5 && module.getIndex() != charCount + 1 && !module.getHalfClick()) {
                add1ToIndex(i);
                setHalfClick(i, true);
                playSound = true;
                updated = true;
            }
            module = modules[i];
            if(negCurrent < .5 && module.getIndex() == charCount + 1 && coilNodeToNegative.getState()) {
                playSound = true;
                coilNodeToNegative.setState(false);
                coilNodeToReset.setState(true);
                setHalfClick(i, false);
                updated = true;
            }
            module = modules[i];
            if(negCurrent < .5 && coilNodeToNegative.getState() && module.getHalfClick()) {
                playSound = true;
                setHalfClick(i, false);
                updated = true;
            }
            module = modules[i];
            if(coilNodeToReset.getState() && resetCurrent >= .5 && module.getIndex() == charCount + 1) {
                playSound = true;
                add1ToIndex(i);
                setHalfClick(i, true);
                coilNodeToNegative.setState(true);
                coilNodeToReset.setState(false);
                updated = true;
            }
            module = modules[i];
            if(module.getIndex() >= charCount + 2 && !module.getHalfClick()) {
                setIndex(i, 0);
                updated = true;
            }
        }
        if(playSound)
            ModdedSoundEvents.RELAY_CLICK.playOnServer(world, pos, .75f, 2f);
        if(updated)
            markUpdated();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2 * SLOT_COUNT + 1);
        wires = new AbstractElectricWire[3 * SLOT_COUNT];
        var negative = builder.terminalNode(8);
        int p = 0, r = 1;
        for(int s = 0; s < SLOT_COUNT; s++) {
            var coilNode = builder.addInternalNode();
            wires[s * 3] = builder.connect(25, builder.terminalNode(p), coilNode);
            wires[s * 3 + 1] = builder.connectSwitch(0.1f, negative, coilNode, false);
            wires[s * 3 + 2] = builder.connectSwitch(0.1f, builder.terminalNode(r), coilNode, false);
            p += 2;
            r += 2;
        }
    }

    public boolean getRemovedBlankingPage(int index) {
        return removeBlankingPage[index];
    }

    /** slot under a hit on the front face (upstream ModularDisplayBlock#use) */
    public static int slotAt(net.minecraft.util.EnumFacing facing, double localX, double localY, double localZ) {
        double faceU, faceV;
        switch(facing) {
            case NORTH -> { faceU = localX; faceV = 1.0 - localY; }
            case SOUTH -> { faceU = 1.0 - localX; faceV = 1.0 - localY; }
            case WEST -> { faceU = 1.0 - localZ; faceV = 1.0 - localY; }
            case EAST -> { faceU = localZ; faceV = 1.0 - localY; }
            default -> { return -1; }
        }
        int col = Math.max(0, Math.min(1, (int) (faceU * 2)));
        int row = Math.max(0, Math.min(1, (int) (faceV * 2)));
        return row * 2 + col;
    }
}
