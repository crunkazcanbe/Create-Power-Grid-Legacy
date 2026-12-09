/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * the design table menus (AbstractCircuitDesignTableMenu + table / edit / load / board edit menus) as 1.12 containers.
 */
package org.patryk3211.powergrid.circuits.editor;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.patryk3211.powergrid.circuits.CircuitItems;

public class CircuitContainer<T extends TileEntity> extends Container {
    public enum Kind { TABLE, EDIT, LOAD }

    public final T contentHolder;
    public final EntityPlayer player;
    public final Kind kind;

    public CircuitContainer(EntityPlayer player, T contentHolder, Kind kind) {
        this.player = player;
        this.contentHolder = contentHolder;
        this.kind = kind;
        switch (kind) {
            case TABLE -> addTableSlots();
            case EDIT -> addPlayerSlots(3, 182);
            case LOAD -> { }
        }
    }

    private void addTableSlots() {
        final int X_OFFSET = -11;
        final int Y_OFFSET = 0;
        var beInv = ((CircuitDesignTableBlockEntity) contentHolder).getInventory();
        addSlotToContainer(new Slot(beInv, 0, X_OFFSET + 16, Y_OFFSET + 44) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return stack.getItem() == CircuitItems.CIRCUIT_SCHEMATIC || stack.getItem() == net.minecraft.item.Item.getItemFromBlock(CircuitItems.CIRCUIT_BOARD);
            }
        });
        addSlotToContainer(new Slot(beInv, 1, X_OFFSET + 117, Y_OFFSET + 21) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                var id = stack.getItem().getRegistryName();
                return stack.getItem() == CircuitItems.CIRCUIT_SCHEMATIC || id != null && id.toString().equals("create:empty_schematic");
            }
        });
        addSlotToContainer(new Slot(beInv, 2, X_OFFSET + 145, Y_OFFSET + 44) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return false;
            }
        });
        addPlayerSlots(-1, 114);
    }

    protected void addPlayerSlots(int xOffset, int yOffset) {
        for(int row = 0; row < 3; ++row)
            for(int col = 0; col < 9; ++col)
                addSlotToContainer(new Slot(player.inventory, col + row * 9 + 9, xOffset + col * 18, yOffset + row * 18));
        for(int hotbarSlot = 0; hotbarSlot < 9; ++hotbarSlot)
            addSlotToContainer(new Slot(player.inventory, hotbarSlot, xOffset + hotbarSlot * 18, yOffset + 18 * 3 + 4));
    }

    @Override
    public boolean canInteractWith(EntityPlayer playerIn) {
        return !contentHolder.isInvalid() && playerIn.getDistanceSq(contentHolder.getPos()) <= 64;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if(kind != Kind.TABLE)
            return ItemStack.EMPTY;
        var clicked = inventorySlots.get(index);
        if(!clicked.getHasStack())
            return ItemStack.EMPTY;
        var stack = clicked.getStack();
        if(index < 3) {
            mergeItemStack(stack, 3, inventorySlots.size(), false);
        } else {
            mergeItemStack(stack, 0, 2, false);
        }
        clicked.onSlotChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public void onContainerClosed(EntityPlayer playerIn) {
        super.onContainerClosed(playerIn);
        if(kind == Kind.TABLE && !playerIn.world.isRemote) {
            IInventory inv = ((CircuitDesignTableBlockEntity) contentHolder).getInventory();
            clearContainer(playerIn, playerIn.world, inv);
        }
    }
}
