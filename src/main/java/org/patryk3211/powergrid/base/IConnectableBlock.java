/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy).
 */
package org.patryk3211.powergrid.base;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import net.minecraft.block.state.IBlockState;

import java.util.ArrayList;
import java.util.List;

public interface IConnectableBlock {
    boolean connects(IBlockState state, EnumFacing side, IBlockState checkState);
    boolean canPropagate(IBlockState state, EnumFacing direction);

    static List<BlockPos> gatherBlocks(World world, BlockPos firstPos) {
        List<BlockPos> allBlocks = new ArrayList<>();
        List<BlockPos> visitQueue = new ArrayList<>();

        visitQueue.add(firstPos);
        while(!visitQueue.isEmpty()) {
            var pos = visitQueue.remove(0);

            var state = world.getBlockState(pos);
            if(!(state.getBlock() instanceof IConnectableBlock connectable))
                continue;

            allBlocks.add(pos);
            for(var dir : EnumFacing.values()) {
                if(!connectable.canPropagate(state, dir))
                    continue;
                var neighborPos = pos.offset(dir);
                if(allBlocks.contains(neighborPos))
                    continue;
                var neighbor = world.getBlockState(neighborPos);
                if(connectable.connects(state, dir, neighbor))
                    visitQueue.add(neighborPos);
            }
        }

        return allBlocks;
    }
}
