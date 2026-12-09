package org.patryk3211.powergrid.general.deco;

import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;

public class PlatingStairsBlock extends BlockStairs {
    public PlatingStairsBlock(IBlockState base) {
        super(base);
        setHarvestLevel("pickaxe", 0);
        useNeighborBrightness = true;
    }
}
