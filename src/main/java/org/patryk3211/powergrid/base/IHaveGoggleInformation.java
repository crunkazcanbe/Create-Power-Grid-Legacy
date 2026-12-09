package org.patryk3211.powergrid.base;

import java.util.List;

/** Create's IHaveGoggleInformation: a tile that adds lines to the engineer's goggles overlay (Create Legacy+ IGoggleInfo). */
public interface IHaveGoggleInformation {
    boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking);
}
