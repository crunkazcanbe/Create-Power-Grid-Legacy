/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.wireconnector;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.utility.VoxelShape;
import org.patryk3211.powergrid.utility.VoxelShaper;

/** A small box where several power cords meet (both conductors joined). */
public class CordJunctionBlock extends DirectionalElectricBlock implements IAcceptCord {
    private static final VoxelShaper SHAPER = VoxelShaper.forDirectional(VoxelShape.box(4, 0, 4, 12, 3, 12), EnumFacing.DOWN);

    public CordJunctionBlock() {
        super(Material.IRON);
        setShape(state -> SHAPER.get(state.getValue(FACING)));
        tile(CordJunctionBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        return getDefaultState().withProperty(FACING, ctx.getClickedFace().getOpposite());
    }
}
