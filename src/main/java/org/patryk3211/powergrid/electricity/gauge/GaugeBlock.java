/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * voltage / current / power meter blocks (upstream GaugeBlock + PowerGaugeBlock).
 */
package org.patryk3211.powergrid.electricity.gauge;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.base.PlaceContext;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.info.ElectricTooltips;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.customdisplay.CustomDisplayBehaviour;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

public class GaugeBlock extends HorizontalElectricBlock implements IGaugeBlock, IHaveElectricProperties {
    public enum Kind { VOLTAGE, CURRENT, POWER }

    private static final TerminalBoundingBox[] TERMINALS_NORTH = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 14, 13, 6, 16, 15, 10)
                    .withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 0, 13, 6, 2, 15, 10)
                    .withColor(IDecoratedTerminal.BLUE)
    };

    private static final TerminalBoundingBox[] POWER_TERMINALS_NORTH = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.INPUT, 14, 13, 6, 16, 15, 10),
            new TerminalBoundingBox(IDecoratedTerminal.OUTPUT, 0, 13, 6, 2, 15, 10),
            new TerminalBoundingBox(IDecoratedTerminal.COMMON, 6, 13, 13, 10, 15, 15)
                    .withColor(IDecoratedTerminal.BLUE)
    };

    private static final VoxelShape SHAPE = VoxelShape.box(1, 0, 2, 15, 14, 14);

    public final Kind kind;

    public GaugeBlock(Kind kind) {
        super(Material.IRON);
        this.kind = kind;
        setTerminalCollection(horizontalNorthTerminals(this, kind == Kind.POWER ? POWER_TERMINALS_NORTH : TERMINALS_NORTH, SHAPE));
        Supplier<? extends TileEntity> f = switch(kind) {
            case VOLTAGE -> VoltageGaugeBlockEntity::new;
            case CURRENT -> CurrentGaugeBlockEntity::new;
            case POWER -> PowerGaugeBlockEntity::new;
        };
        tile(f);
    }

    @Override
    public IBlockState getStateForPlacement(PlaceContext ctx) {
        if(kind != Kind.POWER)
            return super.getStateForPlacement(ctx);
        var player = !ctx.isSneaking() ? ctx.getHorizontalDirection().getOpposite() : ctx.getHorizontalDirection();
        return getDefaultState().withProperty(HORIZONTAL_FACING, player);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        return CustomDisplayBehaviour.use(world, pos, player, hand);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return world.getTileEntity(pos) instanceof GaugeBlockEntity be ? be.redstoneOutput : 0;
    }

    @Override
    public boolean shouldRenderHeadOnFace(World world, BlockPos pos, IBlockState state, EnumFacing dir) {
        var facing = state.getValue(HORIZONTAL_FACING);
        return dir.getAxis() == facing.getAxis();
    }

    @Override
    public void appendProperties(ItemStack stack, @Nullable EntityPlayer player, List<String> tooltip) {
        switch(kind) {
            case VOLTAGE -> ElectricTooltips.voltageMax(2000, tooltip);
            case CURRENT -> ElectricTooltips.currentMax(20, tooltip);
            case POWER -> ElectricTooltips.currentMax(this, "series", tooltip);
        }
    }
}
