/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * heats a Create Legacy+ basin / boiler through IHeatProvider (kindled = heated, seething = superheated).
 */
package org.patryk3211.powergrid.electricity.basinheater;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import nl.melonstudios.create.util.interfaces.IHeatProvider;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.List;

/** TODO(merge): implement IAcceptConnector (not on the top face) once the device connector package is merged. */
public class BasinHeaterBlock extends ElectricBlock implements IHeatProvider, org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector {
    public static final VoxelShape SHAPE = VoxelShape.box(0, 0, 0, 16, 14, 16);

    /** Create's BlazeBurnerBlock.HeatLevel (property "blaze") */
    public enum HeatLevel implements IStringSerializable {
        NONE, SMOULDERING, FADING, KINDLED, SEETHING;
        @Override public String getName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final PropertyEnum<HeatLevel> HEAT_LEVEL = PropertyEnum.create("blaze", HeatLevel.class);

    public BasinHeaterBlock() {
        super(Material.IRON);
        setDefaultState(getDefaultState().withProperty(HEAT_LEVEL, HeatLevel.NONE));
        setShape(state -> SHAPE);
        tile(BasinHeaterBlockEntity::new);
    }

    @Override
    protected void createBlockStateDefinition(List<IProperty<?>> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEAT_LEVEL);
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        return switch(state.getValue(HEAT_LEVEL)) {
            case KINDLED -> 12;
            case SEETHING -> 15;
            default -> 0;
        };
    }

    @Override
    public int getHeat(World world, BlockPos pos, IBlockState state) {
        return switch(state.getValue(HEAT_LEVEL)) {
            case KINDLED -> 1;
            case SEETHING -> 2;
            default -> 0;
        };
    }

    /** Create Legacy+ boiler heat (newer IHeatProvider default method; not in the compile-time API jar) */
    public int boilerHeat(World world, BlockPos pos, IBlockState state) {
        return switch(state.getValue(HEAT_LEVEL)) {
            case KINDLED -> 4;
            case SEETHING -> 8;
            default -> 0;
        };
    }
}
