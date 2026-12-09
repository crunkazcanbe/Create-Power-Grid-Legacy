/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.base.terminals;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.utility.VoxelShape;

import java.util.*;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Terminals (and the outline shape) for every state of a block. */
public class BlockStateTerminalCollection {
    private final Map<IBlockState, TerminalBoundingBox[]> terminals;
    private final Set<IProperty<?>> ignored;
    private Function<IBlockState, VoxelShape> shapeMapper;
    private final int count;

    private BlockStateTerminalCollection(Map<IBlockState, TerminalBoundingBox[]> terminals, Set<IProperty<?>> ignored, int count) {
        this.terminals = terminals;
        this.ignored = ignored;
        this.count = count;
    }

    private IBlockState key(IBlockState state) {
        for (IProperty<?> p : ignored) state = reset(state, p);
        return state;
    }

    private static <T extends Comparable<T>> IBlockState reset(IBlockState state, IProperty<T> p) {
        if (!state.getPropertyKeys().contains(p)) return state;
        return state.withProperty(p, state.getBlock().getDefaultState().getValue(p));
    }

    public TerminalBoundingBox get(IBlockState state, int index) {
        var value = terminals.get(key(state));
        if(value == null)
            return null;
        if(index < 0 || index >= value.length)
            return null;
        return value[index];
    }

    public int count() {
        return count;
    }

    public Function<IBlockState, VoxelShape> shapeMapper() {
        if(shapeMapper == null)
            return null;
        return state -> {
            var baseShape = shapeMapper.apply(state);
            var terms = this.terminals.get(key(state));
            if (terms != null)
                for(var terminal : terms) {
                    if(terminal == null)
                        continue;
                    baseShape = baseShape.or(terminal.getShape());
                }
            return baseShape;
        };
    }

    public static TerminalBoundingBox[] each(TerminalBoundingBox[] input, UnaryOperator<TerminalBoundingBox> func) {
        var copy = new TerminalBoundingBox[input.length];
        for(var i = 0; i < input.length; ++i) {
            if(input[i] == null) {
                copy[i] = null;
                continue;
            }
            copy[i] = func.apply(input[i]);
        }
        return copy;
    }

    public static class Builder implements TerminalCollectionBuilder<BlockStateTerminalCollection> {
        private final Block block;
        private final Map<IBlockState, TerminalBoundingBox[]> terminals = new HashMap<>();
        private final Set<IProperty<?>> ignored = new HashSet<>();
        private Function<IBlockState, VoxelShape> shapeMapper = null;

        private Builder(Block block) {
            this.block = block;
        }

        public Builder forAllStates(Function<IBlockState, TerminalBoundingBox[]> mapper) {
            return forAllStatesExcept(mapper);
        }

        public Builder forAllStatesExcept(Function<IBlockState, TerminalBoundingBox[]> mapper, IProperty<?>... ignored) {
            Collections.addAll(this.ignored, ignored);
            for(var state : block.getBlockState().getValidStates()) {
                IBlockState k = state;
                for (IProperty<?> p : ignored) k = reset(k, p);
                if (!terminals.containsKey(k)) terminals.put(k, mapper.apply(k));
            }
            return this;
        }

        public Builder withShapeMapper(Function<IBlockState, VoxelShape> mapper) {
            this.shapeMapper = mapper;
            return this;
        }

        @Override
        public BlockStateTerminalCollection build() {
            int count = -1;
            for (TerminalBoundingBox[] t : terminals.values()) {
                if (count == -1) count = t.length;
                else if (t.length != count) throw new IllegalStateException("All states must map the same number of terminals");
            }
            var collection = new BlockStateTerminalCollection(terminals, ignored, Math.max(count, 0));
            collection.shapeMapper = shapeMapper;
            return collection;
        }
    }

    public static Builder builder(Block block) {
        return new Builder(block);
    }
}
