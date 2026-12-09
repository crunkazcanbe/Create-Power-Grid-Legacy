/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * STATE is kept in the tile entity (FACING x ALONG x STATE = 36 states > 16 metadata values).
 */
package org.patryk3211.powergrid.electricity.fuse;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.SurfaceElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.WireItem;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;

/** Fuse holder: right-click with iron wire to put in a fuse; it blows above the set current; empty hand takes the blown fuse out. */
public class FuseHolderBlock extends SurfaceElectricBlock {
    public static final PropertyEnum<FuseState> STATE = PropertyEnum.create("state", FuseState.class);

    private static final TerminalBoundingBox[] TERMINALS_DOWN = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 7, 1, 2.5, 9, 3, 3.5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 7, 1, 12.5, 9, 3, 13.5)
    };

    private static final VoxelShape SHAPE_DOWN_1 = VoxelShape.box(6.5, 0, 3.5, 9.5, 4, 12.5);
    private static final VoxelShape SHAPE_DOWN_2 = VoxelShape.box(3.5, 0, 6.5, 12.5, 4, 9.5);

    public FuseHolderBlock() {
        super(Material.CIRCUITS);
        setHardness(0.5f);
        setDefaultState(getDefaultState().withProperty(STATE, FuseState.OPEN));
        setTerminalCollection(surfaceTerminals(this, TERMINALS_DOWN, SHAPE_DOWN_1, SHAPE_DOWN_2, STATE));
        tile(FuseHolderBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STATE);
    }

    @Override
    protected boolean isMetaProperty(IProperty<?> p) {
        return p != STATE;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return world.getTileEntity(pos) instanceof FuseHolderBlockEntity be ? state.withProperty(STATE, be.getFuseState()) : state;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if(!(world.getTileEntity(pos) instanceof FuseHolderBlockEntity be))
            return false;
        var stack = player.getHeldItem(hand);
        if(WireItem.isHeavyWire(stack)) {   // upstream FUSE_RESETTING tag = iron wire
            if(be.resetFuse()) {
                if(!player.isCreative() && !world.isRemote)
                    stack.shrink(1);
                return true;
            }
        } else if(stack.isEmpty()) {
            return be.removeBlown();
        }
        return false;
    }
}
