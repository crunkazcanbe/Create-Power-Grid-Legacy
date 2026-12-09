/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.kinetics.variac;

import net.minecraft.block.material.Material;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.kinetics.base.TunedBlock;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.VoxelShape;

public class VariacBlock extends TunedBlock {
    private static final VoxelShape SHAPE_NORTH = VoxelShape.box(0, 0, 0, 16, 2, 16)
            .or(VoxelShape.box(2, 2, 2, 14, 10, 14), VoxelShape.box(5, 10, 5, 11, 16, 11));
    private static final VoxelShape SHAPE_NORTH_BASELESS = VoxelShape.box(5, 0, 5, 11, 2, 11)
            .or(VoxelShape.box(2, 2, 2, 14, 10, 14), VoxelShape.box(5, 10, 5, 11, 16, 11));

    private static final ITextComponent PRIMARY = Lang.builder().translate("variac.primary").style(TextFormatting.GRAY).component();

    private static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
            new TerminalBoundingBox(PRIMARY, 10, 2, 0, 12, 4, 1),
            new TerminalBoundingBox(IDecoratedTerminal.COMMON, 7, 2, 0, 9, 4, 1).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.TAP, 4, 2, 0, 6, 4, 1)
    };

    public VariacBlock() {
        super(Material.IRON);
        setTerminalCollection(tunedNorthTerminals(this, TERMINALS_NORTH, SHAPE_NORTH, SHAPE_NORTH_BASELESS));
        tile(VariacBlockEntity::new);
    }
}
