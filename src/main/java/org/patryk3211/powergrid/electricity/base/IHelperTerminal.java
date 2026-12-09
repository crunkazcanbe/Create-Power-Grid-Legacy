package org.patryk3211.powergrid.electricity.base;

import net.minecraft.util.math.BlockPos;
import net.minecraft.block.state.IBlockState;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public interface IHelperTerminal {
    @Nullable
    ITerminalPlacement connectedTerminal(IBlockState state, int index);

    @Nonnull
    default BlockPos connectedTerminalPosition(BlockPos pos, IBlockState state, int index) {
        return pos;
    }
}
