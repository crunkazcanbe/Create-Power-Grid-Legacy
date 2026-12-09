/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.grounding;

import net.minecraft.block.material.Material;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;

/** Grounding rod: connects its terminal to ground through the soil below (more conductive blocks = lower resistance). */
public class GroundingRodBlock extends ElectricBlock {
    private static final TerminalBoundingBox[] TERMINALS_DOWN = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 0, 6, 10, 2, 10)
    };

    public GroundingRodBlock() {
        super(Material.IRON);
        setHardness(1.0f);
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> TERMINALS_DOWN)
                .withShapeMapper(state -> VoxelShape.EMPTY)
                .build());
        tile(GroundingRodBlockEntity::new);
    }
}
