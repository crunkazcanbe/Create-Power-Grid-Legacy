/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.redstoneconverter;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.base.CustomProperties;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.Rotation4ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;

/** Redstone converter: a redstone-controlled potentiometer (non-inverting / inverting halves, tap in the middle). */
public class RedstoneConverterBlock extends Rotation4ElectricBlock {
    public static final PropertyBool POWERED = CustomProperties.POWERED;

    private static final ITextComponent NINV = Lang.builder().translate("redconv.noninverting").style(TextFormatting.GRAY).component();
    private static final ITextComponent INV = Lang.builder().translate("redconv.inverting").style(TextFormatting.GRAY).component();

    private final TerminalBoundingBox[] TERMINALS_DOWN = new TerminalBoundingBox[] {
            new TerminalBoundingBox(NINV, 9, 0, 12, 11, 2, 14).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(INV, 5, 0, 12, 7, 2, 14).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.TAP, 7, 0, 2, 9, 2, 4).withColor(IDecoratedTerminal.GRAY)
    };

    private static final VoxelShape SHAPE_DOWN = VoxelShape.box(4, 0, 4, 12, 3, 12);

    public RedstoneConverterBlock() {
        super(Material.CIRCUITS);
        setHardness(0.5f);
        setDefaultState(getDefaultState().withProperty(POWERED, false));
        setTerminalCollection(rotation4DownTerminals(this, TERMINALS_DOWN, SHAPE_DOWN));
        tile(RedstoneConverterBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED);
    }
}
