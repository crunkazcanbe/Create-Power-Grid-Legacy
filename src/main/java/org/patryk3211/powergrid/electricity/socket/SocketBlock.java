/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 * The cord plug-in side (SocketEndpoint / power cords) belongs to the power cord port; socket(state) gives the plug spot.
 */
package org.patryk3211.powergrid.electricity.socket;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

public class SocketBlock extends Rotation4ElectricBlock implements org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord {
    private final TerminalBoundingBox[] TERMINALS_DOWN = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 0, 3, 10, 2, 4).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 0, 12, 10, 2, 13).withColor(IDecoratedTerminal.BLUE)
    };

    private final TerminalBoundingBox SOCKET_DOWN = new TerminalBoundingBox(IDecoratedTerminal.SOCKET, 6, 2, 6, 10, 4, 10);
    private final TerminalBoundingBox SOCKET_UP = SOCKET_DOWN.rotateAroundX(180);
    private final TerminalBoundingBox SOCKET_NORTH = SOCKET_DOWN.rotateAroundX(-90);
    private final TerminalBoundingBox SOCKET_SOUTH = SOCKET_DOWN.rotateAroundX(90);
    private final TerminalBoundingBox SOCKET_EAST = SOCKET_DOWN.rotateAroundX(90).rotateAroundY(-90);
    private final TerminalBoundingBox SOCKET_WEST = SOCKET_DOWN.rotateAroundX(90).rotateAroundY(90);

    private static final VoxelShape SHAPE_DOWN = VoxelShape.box(4, 0, 4, 12, 3, 12);

    public SocketBlock() {
        super(Material.CIRCUITS);
        setHardness(0.5f);
        var shaper = VoxelShaper.forDirectional(SHAPE_DOWN, EnumFacing.DOWN);
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(TERMINALS_DOWN,
                        terminal -> {
                            var facing = state.getValue(FACING);
                            terminal = switch(facing) {
                                case DOWN -> terminal;
                                case UP -> terminal.rotateAroundX(180);
                                case EAST -> terminal.rotateAroundZ(90).rotateAroundY(180);
                                case WEST -> terminal.rotateAroundZ(90);
                                case NORTH -> terminal.rotateAroundZ(90).rotateAroundY(90);
                                case SOUTH -> terminal.rotateAroundZ(90).rotateAroundY(-90);
                            };
                            return terminal.rotate(facing.getAxis(), 90 * state.getValue(ROTATION) - 90);
                        }))
                .withShapeMapper(state -> shaper.get(state.getValue(FACING)))
                .build());
        tile(SocketBlockEntity::new);
    }

    /** where a power cord plugs in (upstream ISocketElectric#socket) */
    public ITerminalPlacement socket(IBlockState state) {
        return switch(state.getValue(FACING)) {
            case DOWN -> SOCKET_DOWN;
            case UP -> SOCKET_UP;
            case NORTH -> SOCKET_NORTH;
            case SOUTH -> SOCKET_SOUTH;
            case EAST -> SOCKET_EAST;
            case WEST -> SOCKET_WEST;
        };
    }
}
