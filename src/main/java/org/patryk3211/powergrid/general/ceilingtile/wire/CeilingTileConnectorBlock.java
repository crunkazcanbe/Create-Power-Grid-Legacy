/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2:
 * also the ceiling tile cord junction (junction=true, upstream CeilingTileJunctionBlock: two cord nodes, no wire terminal).
 * TODO(merge): the junction implements IAcceptCord once the cord package is merged.
 */
package org.patryk3211.powergrid.general.ceilingtile.wire;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;
import org.patryk3211.powergrid.utility.VoxelShape;

public class CeilingTileConnectorBlock extends ElectricBlock implements CeilingBlock.ICeiling {
    private static final VoxelShape SHAPE = VoxelShape.box(0, 0, 0, 16, 2, 16).or(VoxelShape.box(5, 2, 5, 11, 5, 11), VoxelShape.box(6, 5, 6, 10, 12, 10));
    private static final VoxelShape JUNCTION_SHAPE = VoxelShape.box(0, 0, 0, 16, 2, 16).or(VoxelShape.box(4, 2, 4, 12, 5, 12));

    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 5, 6, 10, 12, 10).withOrigin(8, 10, 8)
    };

    public final boolean junction;

    public CeilingTileConnectorBlock(boolean junction) {
        super(Material.ROCK);
        this.junction = junction;
        if(junction) {
            setShape(state -> JUNCTION_SHAPE);
            tile(Junction::new);
        } else {
            setTerminalCollection(BlockStateTerminalCollection.builder(this)
                    .forAllStates(state -> TERMINALS)
                    .withShapeMapper(state -> SHAPE)
                    .build());
            tile(Connector::new);
        }
    }

    private String attachment() { return junction ? "cord_junction" : "wire_connector"; }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        return CeilingBlock.placementHelper(world, pos, player, hand, side, hx, hz);
    }

    @Override
    public boolean onWrenched(World world, BlockPos pos, IBlockState state, EnumFacing side, float hitX, float hitY, float hitZ) {
        return CeilingBlock.removeCeilingAttachment(world, pos, null, attachment());
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        Item tile = PGRegistry.item("ceiling_tile"), a = PGRegistry.item(attachment());
        if(tile != null) drops.add(new ItemStack(tile));
        if(a != null) drops.add(new ItemStack(a));
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        Item a = PGRegistry.item(attachment());
        return a == null ? ItemStack.EMPTY : new ItemStack(a);
    }

    public static class Connector extends ElectricBlockEntity {
        @Override
        public void buildCircuit(CircuitBuilder builder) {
            builder.setTerminalCount(1);
        }
    }

    public static class Junction extends ElectricBlockEntity {
        @Override
        public void buildCircuit(CircuitBuilder builder) {
            builder.setTerminalCount(2);
        }
    }
}
