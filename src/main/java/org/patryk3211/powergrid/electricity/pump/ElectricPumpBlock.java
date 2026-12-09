/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * moves fluid through Create Legacy+ pipes (IPipe). Powered through a Device Connector on any side but its pipe ends (upstream).
 */
package org.patryk3211.powergrid.electricity.pump;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import nl.melonstudios.create.block.fluid.IPipe;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

/** Electric pump: pushes fluid out of FACING, pulls from the back; speed from the electrical power it takes. */
public class ElectricPumpBlock extends DirectionalElectricBlock implements IPipe, org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    private static final VoxelShape NORTH = VoxelShape.union(
            VoxelShape.box(2, 2, 0, 14, 14, 3), VoxelShape.box(0, 0, 3, 16, 16, 13), VoxelShape.box(2, 2, 13, 14, 14, 16));

    public ElectricPumpBlock() {
        super(Material.IRON);
        setTerminalCollection(directionalNorthTerminals(this, new TerminalBoundingBox[0], NORTH));   // wired through a Device Connector
        tile(ElectricPumpBlockEntity::new);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        var look = ctx.getNearestLookingDirection();
        return getDefaultState().withProperty(FACING, ctx.isSneaking() ? look : look.getOpposite());
    }

    /** upstream: a Device Connector fits on any face except the two pipe ends */
    @Override
    public boolean canConnect(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side) {
        return state.getValue(FACING).getAxis() != side.getAxis();
    }

    @Override
    public boolean connectsTowards(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }
}
