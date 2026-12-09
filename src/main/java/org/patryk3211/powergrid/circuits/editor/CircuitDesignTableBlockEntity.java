/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.editor;

import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.translation.I18n;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.CircuitItems;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.ISchematicHolder;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public class CircuitDesignTableBlockEntity extends ElectricBlockEntity implements ISchematicHolder {
    /** gui ids: main table, editor, files (+ the board editor in CircuitBoardBlock) */
    public static final int GUI_MAIN = 100, GUI_EDIT = 101, GUI_LOAD = 102;

    private final InventoryBasic inventory = new InventoryBasic("Circuit Designer", false, 3);

    private ElectricWire wire;
    CircuitSchematic schematic = new CircuitSchematic();
    public boolean schematicChanged = false;

    private boolean wasPowered;

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.fromConfig(this);
    }

    @Override
    public void initialize() {
        super.initialize();
        var s = world.getBlockState(pos);
        wasPowered = s.getBlock() instanceof CircuitDesignTableBlock && s.getValue(CircuitDesignTableBlock.POWERED);
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        applyPower(wire);
        var state = world.getBlockState(pos);
        if(!(state.getBlock() instanceof CircuitDesignTableBlock))
            return;
        if(wasPowered && !isPowered()) {
            world.setBlockState(pos, state.withProperty(CircuitDesignTableBlock.POWERED, false), 3);
            wasPowered = false;
        } else if(!wasPowered && isPowered()) {
            world.setBlockState(pos, state.withProperty(CircuitDesignTableBlock.POWERED, true), 3);
            wasPowered = true;
        }
    }

    public boolean isPowered() {
        return wire != null && wire.power() >= 30;
    }

    public float power() {
        return wire == null ? 0 : (float) wire.power();
    }

    @Override
    protected void write(NBTTagCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.setTag("Schematic", schematic.serializeNbt());
    }

    @Override
    protected void read(NBTTagCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        schematic.deserializeNbt(tag.getCompoundTag("Schematic"));
        if(clientPacket)
            schematicChanged = true;
    }

    public void writeToItem(boolean isCreative) {
        if(world.isRemote)
            return;
        if(!isCreative) {
            var stack = inventory.getStackInSlot(1);
            if (stack.isEmpty())
                return;
            stack.shrink(1);
        }
        var result = schematic.toItemStack();
        inventory.setInventorySlotContents(2, result);
        schematic.clear();
        notifyUpdate();
    }

    public void readFromItem() {
        var stack = inventory.getStackInSlot(0);
        if(stack.isEmpty() || world.isRemote || !stack.hasTagCompound())
            return;
        if(inventory.getStackInSlot(1).isEmpty() && stack.getItem() == CircuitItems.CIRCUIT_SCHEMATIC) {
            // Move to save slot
            inventory.setInventorySlotContents(0, ItemStack.EMPTY);
            inventory.setInventorySlotContents(1, stack);
        }
        try {
            schematic.deserializeNbt(stack.getTagCompound().getCompoundTag("Schematic"));
        } catch(RuntimeException e) {
            PowerGrid.LOGGER.error("Failed to load schematic from item: ", e);
        }
        notifyUpdate();
    }

    @Override
    @Nonnull
    public String getSchematicName() {
        var name = schematic.getName();
        return name != null ? name : I18n.translateToLocal("item.powergrid.circuit_schematic.empty");
    }

    @Override
    public void setSchematicName(String name) {
        schematic.setName(name);
        if(!world.isRemote)
            notifyUpdate();
    }

    public InventoryBasic getInventory() {
        return inventory;
    }

    @Override
    public CircuitSchematic getSchematic() {
        return schematic;
    }

    @Override
    public void setSchematic(CircuitSchematic schematic) {
        this.schematic = schematic;
        if(!world.isRemote)
            notifyUpdate();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }
}
