package org.patryk3211.powergrid.electricity.fuse;

import net.minecraft.util.IStringSerializable;

public enum FuseState implements IStringSerializable {
    OPEN, CLOSED, BLOWN;

    @Override
    public String getName() {
        return name().toLowerCase();
    }
}
