/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.creative;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

/** Creative voltage source / creative current source. */
public class CreativeSourceBlock extends HorizontalElectricBlock {
    private static final VoxelShape SHAPE = VoxelShape.box(1, 0, 2, 15, 14, 14);

    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 9.5, 14, 6.5, 12.5, 16, 9.5)
                    .withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 3.5, 14, 6.5, 6.5, 16, 9.5)
                    .withColor(IDecoratedTerminal.BLUE)
    };

    public final boolean voltage;

    public CreativeSourceBlock(boolean voltage) {
        super(Material.IRON);
        this.voltage = voltage;
        setBlockUnbreakable();
        setResistance(3600000);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, SHAPE));
        tile(CreativeSourceBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var player = !ctx.isSneaking() ? ctx.getHorizontalDirection().getOpposite() : ctx.getHorizontalDirection();
        return getDefaultState().withProperty(HORIZONTAL_FACING, player);
    }
}
