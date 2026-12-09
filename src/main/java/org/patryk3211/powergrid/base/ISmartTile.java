package org.patryk3211.powergrid.base;

import net.minecraft.tileentity.TileEntity;

import javax.annotation.Nullable;

/** A tile entity that carries Create-style behaviours (implemented by {@link SmartBlockEntity} and {@link SmartKineticBlockEntity}). */
public interface ISmartTile {
    BehaviourHolder behaviours();

    default TileEntity self() { return (TileEntity) this; }

    @Nullable
    default <T extends BlockEntityBehaviour> T getBehaviour(BehaviourType<T> type) { return behaviours().get(type); }

    /** structural / NBT sync to clients (Create sendData) */
    void sendData();

    boolean isVirtual();

    /** chat / log id of the block */
    default String describe() { return self().getClass().getSimpleName() + "@" + self().getPos(); }
}
