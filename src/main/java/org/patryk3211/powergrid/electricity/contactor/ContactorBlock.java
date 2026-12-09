/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.contactor;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.base.IHelperTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;

/** Contactor: a 24 V coil (terminals 0/1, through a device connector) closes two heavy switches; side by side contactors gang up. */
public class ContactorBlock extends HorizontalAxisElectricBlock implements IAcceptConnector, IHelperTerminal {
    public static final VoxelShape SHAPE_NORTH = VoxelShape.box(0, 0, 0, 16, 12, 16)
            .or(VoxelShape.box(0, 12, 4, 16, 14, 12), VoxelShape.box(6, 12, 0, 10, 13, 4), VoxelShape.box(6, 12, 12, 10, 13, 16));

    public static final ITextComponent SWITCH1 = Lang.builder().translate("contactor.switch1").style(TextFormatting.GRAY).component();
    public static final ITextComponent SWITCH2 = Lang.builder().translate("contactor.switch2").style(TextFormatting.GRAY).component();

    public static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
            null, null,
            new TerminalBoundingBox(SWITCH1, 2, 10, 0, 6, 12, 4),
            new TerminalBoundingBox(SWITCH1, 2, 10, 12, 6, 12, 16),
            new TerminalBoundingBox(SWITCH2, 10, 10, 0, 14, 12, 4),
            new TerminalBoundingBox(SWITCH2, 10, 10, 12, 14, 12, 16)
    };

    public ContactorBlock() {
        super(Material.IRON);
        setHardness(1.5f);
        setTerminalCollection(horizontalZTerminals(this, TERMINALS_NORTH, SHAPE_NORTH));
        tile(ContactorBlockEntity::new);
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public boolean canConnect(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side) {
        return side.getAxis() != EnumFacing.Axis.Y && state.getValue(HORIZONTAL_AXIS) != side.getAxis();
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return world.getTileEntity(pos) instanceof ContactorBlockEntity be ? be.getSignal() : 0;
    }

    @Nullable
    @Override
    public ITerminalPlacement connectedTerminal(IBlockState state, int index) {
        return switch(index) {
            case 2 -> terminal(state, 3);
            case 3 -> terminal(state, 2);
            case 4 -> terminal(state, 5);
            case 5 -> terminal(state, 4);
            default -> null;
        };
    }
}
