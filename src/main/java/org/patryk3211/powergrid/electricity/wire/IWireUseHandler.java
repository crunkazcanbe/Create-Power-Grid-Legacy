package org.patryk3211.powergrid.electricity.wire;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** A block that handles wire items itself before the normal terminal connection (upstream IElectric#onWire override). PASS = normal handling. */
public interface IWireUseHandler {
    EnumActionResult onWire(IBlockState state, World world, BlockPos pos, EntityPlayer player, EnumHand hand, Vec3d hitLocal);
}
