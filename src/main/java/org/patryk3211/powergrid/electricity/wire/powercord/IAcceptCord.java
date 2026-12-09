/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.wire.powercord;

/**
 * A device a power cord plugs into (terminal 0 = live / positive, terminal 1 = return / negative of its electric
 * behaviour). Upstream IAcceptCord / IAcceptConnector; the 1.12 cord also accepts any electric block without wire
 * terminals that has at least two nodes.
 */
public interface IAcceptCord {
    default boolean isPolarized() {
        return false;
    }
}
