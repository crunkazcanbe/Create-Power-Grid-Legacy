/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * upstream powers the table through a plug socket (power cord); the port gives the socket two wire terminals instead
 * (cords are another device group) - the table still needs 30 W, as upstream.
 */
package org.patryk3211.powergrid.circuits.editor;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;

public class CircuitDesignTableBlock extends HorizontalElectricBlock {
    public static final PropertyBool POWERED = CustomProperties.POWERED;

    private static final VoxelShape SHAPE = VoxelShape.box(3, 0, 3, 13, 12, 13)
            .or(VoxelShape.box(0, 11, 2, 16, 14, 14), VoxelShape.box(4, 3, 12, 12, 11, 14));

    // the plug socket on the back (upstream SOCKET_NORTH 6,5,12 - 10,9,16) split into two terminals
    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 8, 5, 14, 10, 9, 16),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 5, 14, 8, 9, 16)
    };

    public CircuitDesignTableBlock() {
        super(Material.WOOD);
        setHardness(2f);
        setDefaultState(getDefaultState().withProperty(POWERED, false));
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, SHAPE));
        tile(CircuitDesignTableBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED);
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getBlock() == this && state.getValue(POWERED) ? 7 : 0;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if(hand != EnumHand.MAIN_HAND)
            return false;
        var held = player.getHeldItem(hand);
        if(!held.isEmpty() && (held.getItem().getRegistryName().toString().equals("create:wrench") || held.getItem() instanceof org.patryk3211.powergrid.electricity.wire.WireItem))
            return false;
        if(world.isRemote)
            return true;
        if(!(world.getTileEntity(pos) instanceof CircuitDesignTableBlockEntity be))
            return true;
        if(!player.isCreative() && !be.isPowered()) {
            player.sendStatusMessage(Lang.translate("message.circuit_table.no_power").style(TextFormatting.RED).component(), true);
            return true;
        }
        be.sendData();
        player.openGui(PowerGrid.instance, CircuitDesignTableBlockEntity.GUI_MAIN, world, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }
}
