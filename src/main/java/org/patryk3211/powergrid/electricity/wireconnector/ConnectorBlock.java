/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.wireconnector;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

/** Wire connector (light) and heavy wire connector (any wire): a single terminal on a face. */
public class ConnectorBlock extends DirectionalElectricBlock {
    private final boolean heavy;

    public ConnectorBlock(boolean heavy) {
        super(Material.IRON);
        this.heavy = heavy;
        var TERMINAL_DOWN = heavy
                ? new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 5, 0, 5, 11, 13, 11).withOrigin(8, 12, 8)
                : new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 5, 0, 5, 11, 10, 11).withOrigin(8, 8, 8);
        setTerminalCollection(BlockStateTerminalCollection
                .builder(this)
                .forAllStates(state -> {
                    var terminal = switch(state.getValue(FACING)) {
                        case UP -> TERMINAL_DOWN.rotateAroundX(180);
                        case DOWN -> TERMINAL_DOWN;
                        case NORTH -> TERMINAL_DOWN.rotateAroundX(-90);
                        case SOUTH -> TERMINAL_DOWN.rotateAroundX(90);
                        case EAST -> TERMINAL_DOWN.rotateAroundX(90).rotateAroundY(-90);
                        case WEST -> TERMINAL_DOWN.rotateAroundX(90).rotateAroundY(90);
                    };
                    return new TerminalBoundingBox[] { terminal };
                })
                .withShapeMapper(state -> org.patryk3211.powergrid.utility.VoxelShape.EMPTY)
                .build()
        );
        tile(ConnectorBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        return getDefaultState().withProperty(FACING, ctx.getClickedFace().getOpposite());
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return heavy || super.accepts(wireStack);
    }
}
