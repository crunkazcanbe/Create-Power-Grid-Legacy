package org.patryk3211.powergrid.circuits.compat;

/** upstream electricity.fuse.FuseState (copied so the circuits group stands alone) */
public enum FuseState {
    OPEN, CLOSED, BLOWN;
    public String getSerializedName() { return name().toLowerCase(); }
}
