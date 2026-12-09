/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.electricswitch;

import net.minecraft.block.material.Material;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

public class MvSwitchBlock extends SwitchBlock {
    private static final TerminalBoundingBox[] DOWN_TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6.5, 0, 2.5, 9.5, 2, 4.5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6.5, 0, 11.5, 9.5, 2, 13.5)
    };

    private static final VoxelShape SHAPE_DOWN = VoxelShape.box(4.5, 0, 4.5, 11.5, 3, 11.5);

    public MvSwitchBlock() {
        super(Material.IRON);
        setHardness(1.0f);
        this.maxVoltage = 640;
        setTerminalCollection(switchDownTerminals(this, DOWN_TERMINALS, SHAPE_DOWN));
    }

    @Override
    public void useSound(World world, BlockPos pos, boolean open) {
        world.playSound(null, pos, ModdedSoundEvents.MV_SWITCH_CLICK.getMainEvent(), SoundCategory.BLOCKS, 0.3F, open ? 1.25f : 1.5f);
    }
}
