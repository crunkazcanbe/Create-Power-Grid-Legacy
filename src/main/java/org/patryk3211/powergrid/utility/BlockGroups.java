/*
 * Create: Power Grid Legacy (1.12.2 port). Apache License 2.0.
 */
package org.patryk3211.powergrid.utility;

import net.minecraft.block.Block;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.*;

/** Touching blocks of one kind (the 1.12 stand-in for Create's ConnectivityHandler multiblocks). */
public final class BlockGroups {
    private BlockGroups() {}

    /** loaded blocks of {@code block} face-connected to start, sorted (first = lowest position = owner); null if more than max */
    @Nullable
    public static List<BlockPos> connected(World world, BlockPos start, Block block, int max) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>();
        todo.add(start);
        seen.add(start);
        while(!todo.isEmpty()) {
            BlockPos p = todo.poll();
            for(EnumFacing f : EnumFacing.values()) {
                BlockPos n = p.offset(f);
                if(seen.contains(n) || !world.isBlockLoaded(n, false) || world.getBlockState(n).getBlock() != block) continue;
                seen.add(n);
                if(seen.size() > max) return null;
                todo.add(n);
            }
        }
        List<BlockPos> list = new ArrayList<>(seen);
        list.sort(Comparator.comparingLong(BlockPos::toLong));
        return list;
    }
}
