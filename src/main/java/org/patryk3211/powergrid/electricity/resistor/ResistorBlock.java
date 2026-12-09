/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.resistor;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.SurfaceElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

/** Power resistor and creative resistor (upstream AbstractResistorBlock): sits on a face, a terminal at each end. */
public class ResistorBlock extends SurfaceElectricBlock {
    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 7, 4, 0.5, 9, 6, 3),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 7, 4, 13, 9, 6, 15.5)
    };

    private static final VoxelShape SHAPE1 = VoxelShape.box(5, 2, 3, 11, 8, 13);
    private static final VoxelShape SHAPE2 = VoxelShape.box(3, 2, 5, 13, 8, 11);

    public final boolean creative;

    public ResistorBlock(boolean creative) {
        super(Material.IRON);
        this.creative = creative;
        setTerminalCollection(surfaceTerminals(this, TERMINALS, SHAPE1, SHAPE2));
        tile(creative ? CreativeResistorBlockEntity::new : ResistorBlockEntity::new);
        if(creative) { setBlockUnbreakable(); setResistance(3600000); }
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var state = super.getStateForPlacement(ctx);
        return state.cycleProperty(ALONG_FIRST_AXIS);
    }
}
