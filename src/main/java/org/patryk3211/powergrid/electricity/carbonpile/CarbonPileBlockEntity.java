/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.carbonpile;

import net.minecraft.util.EnumFacing;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.base.SmartBlockEntity;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;

import java.util.List;

public class CarbonPileBlockEntity extends SmartBlockEntity {
    protected ThermalBehaviour thermal;
    protected ScrollValueBehaviour trim;
    private CarbonPileCoilBlockEntity coil;
    private int size;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> list) {
        thermal = ThermalBehaviour.fromConfig(this);
        if(thermal != null) {
            thermal.particleGenerator((consumer, random) -> {
                for(int i = 0; i < Math.ceil(size / 2.0f); ++i) {
                    double x = pos.getX() + random.nextDouble();
                    double z = pos.getZ() + random.nextDouble();
                    double y = pos.getY() - size + 1 + random.nextDouble() * size;
                    consumer.accept(x, y, z);
                }
            });
            list.add(thermal);
        }
        // upstream TrimValueBehaviour: -100..100 = -50%..+50%
        trim = new ScrollValueBehaviour(Lang.translateDirect("gui.carbon_pile.trim"), this)
                .between(-100, 100)
                .withFormatter(v -> NumberFormats.formatConstant(v * 0.5f) + "%")
                .onFace((be, dir) -> dir == EnumFacing.UP);
        trim.withCallback(i -> {
            if(coil != null)
                coil.setTrim(1.0f + i / 200f);
        });
        list.add(trim);
    }

    @Override
    public void initialize() {
        super.initialize();
        if(world.isRemote)
            return;
        var p = pos.down();
        size = 1;
        while(world.getBlockState(p).getBlock() instanceof CarbonPileBlock) {
            p = p.down();
            ++size;
        }
        if(!(world.getTileEntity(p) instanceof CarbonPileCoilBlockEntity c)) {
            world.destroyBlock(pos, true);
            return;
        }
        this.coil = c;
        trim.setValueSilently((int) ((this.coil.getTrim() - 1.0f) * 200));
        if(thermal != null) {
            var block = getBlockType();
            thermal.setThermalMass(BlockValues.thermalMass(block) * size);
            thermal.setDissipationFactor(ThermalBehaviour.dissipationFactor(BlockValues.thermalPower(block) * size, 175.0f));
        }
    }

    @Override
    public boolean shouldRefresh(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos, net.minecraft.block.state.IBlockState oldState, net.minecraft.block.state.IBlockState newState) {
        return oldState.getBlock() != newState.getBlock() || !newState.getValue(CarbonPileBlock.TOP);
    }

    @Override
    public void tick() {
        if(thermal != null && coil != null && !world.isRemote)
            thermal.applyWirePower(coil.getPileWire());
        super.tick();
    }
}
