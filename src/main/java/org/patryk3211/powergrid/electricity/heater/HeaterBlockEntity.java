/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.electricity.heater;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import nl.melonstudios.create.block.actor.BlockEncasedFan;
import nl.melonstudios.create.tileentity.actor.TileEntityEncasedFan;
import org.patryk3211.powergrid.base.IHaveGoggleInformation;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.fan.AirStream;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.Unit;

import javax.annotation.Nullable;
import java.util.List;

/** Heating coil: a resistor that gets hot; a fan blowing through it smokes (200..400 C) or blasts (400+ C) items. */
public class HeaterBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public enum State {
        COLD,
        SMOKING,
        BLASTING
    }

    private ElectricWire wire;
    private State state = State.COLD;

    @Override
    public void electricalTick() {
        applyPower(wire);
    }

    @Override
    public void tick() {
        super.tick();
        if(thermalBehaviour == null)
            return;
        var temperature = thermalBehaviour.getTemperature();
        if(temperature < 200f) {
            updateState(State.COLD);
        } else if(temperature < 400f) {
            updateState(State.SMOKING);
        } else {
            updateState(State.BLASTING);
        }
        if(!world.isRemote && state != State.COLD)
            processForCreateFans();
    }

    /**
     * 1.12: Create Legacy+'s encased fan has no processing-type registry, so the coil processes the items in a Create fan's
     * stream that passed through it (upstream does this through Create's fan processing types).
     */
    private void processForCreateFans() {
        AirStream.Kind kind = state == State.SMOKING ? AirStream.Kind.HEATER_SMOKING : AirStream.Kind.HEATER_BLASTING;
        for(EnumFacing dir : EnumFacing.values()) {
            for(int i = 1; i <= AirStream.MAX_RANGE; i++) {
                BlockPos p = pos.offset(dir, -i);
                var te = world.getTileEntity(p);
                if(te instanceof TileEntityEncasedFan fan) {
                    var s = world.getBlockState(p);
                    if(s.getBlock() instanceof BlockEncasedFan && s.getValue(BlockEncasedFan.FACING) == dir && fan.getSpeed() > 0) {
                        int reach = Math.max(2, Math.min(AirStream.MAX_RANGE, Math.round(Math.abs(fan.getSpeed()) / 256.0F * AirStream.MAX_RANGE))) - i;
                        if(reach <= 0) break;
                        AxisAlignedBB box = new AxisAlignedBB(pos).union(new AxisAlignedBB(pos.offset(dir, reach)));
                        for(EntityItem item : world.getEntitiesWithinAABB(EntityItem.class, box))
                            AirStream.process(world, item, kind, fan.getSpeed());
                    }
                    break;
                }
                var bs = world.getBlockState(p);
                if(bs.isFullCube() && bs.isOpaqueCube()) break;
            }
        }
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        var block = world.getBlockState(pos).getBlock();
        return ThermalBehaviour.always(this, BlockValues.thermalMass(block), BlockValues.thermalPower(block) / 600f, 600f);
    }

    private void updateState(State state) {
        if(this.state != state) {
            this.state = state;
            world.notifyNeighborsOfStateChange(pos, getBlockType(), false);
        }
    }

    public State getHeaterState() {
        return state;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = builder.connect(resistance(), builder.terminalNode(0), builder.terminalNode(1));
    }

    protected TextFormatting temperatureColor(float value) {
        if(value < 200f)
            return TextFormatting.DARK_GRAY;
        else if(value < 400f)
            return TextFormatting.GREEN;
        else if(value < 550f)
            return TextFormatting.YELLOW;
        else
            return TextFormatting.RED;
    }

    @Override
    public boolean addToGoggleTooltip(List<String> tooltip, boolean isPlayerSneaking) {
        Lang.translate("gui.heater.info_header").forGoggles(tooltip);
        Lang.builder().translate("gui.heater.title").style(TextFormatting.GRAY).forGoggles(tooltip);
        var temperature = Math.round(thermalBehaviour.getTemperature() * 100f) / 100f;
        Lang.builder().text(String.format("%.2f", temperature)).text(" ").add(Unit.TEMPERATURE.get())
                .style(temperatureColor(temperature)).forGoggles(tooltip, 1);
        return true;
    }
}
