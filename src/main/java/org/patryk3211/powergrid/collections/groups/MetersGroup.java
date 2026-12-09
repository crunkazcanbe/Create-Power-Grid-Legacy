package org.patryk3211.powergrid.collections.groups;

import net.minecraft.item.ItemBlock;
import net.minecraftforge.fml.relauncher.Side;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.crt.CRTBlock;
import org.patryk3211.powergrid.electricity.crt.CRTBlockEntity;
import org.patryk3211.powergrid.electricity.gauge.*;
import org.patryk3211.powergrid.electricity.info.customdisplay.SetCustomDisplayPacket;
import org.patryk3211.powergrid.electricity.modulardisplay.DisplayBurnoutPacket;
import org.patryk3211.powergrid.electricity.modulardisplay.DisplayModuleItem;
import org.patryk3211.powergrid.electricity.modulardisplay.ModularDisplayBlock;
import org.patryk3211.powergrid.electricity.modulardisplay.ModularDisplayBlockEntity;
import org.patryk3211.powergrid.equipment.thermometer.ThermometerBlock;
import org.patryk3211.powergrid.equipment.thermometer.ThermometerBlockEntity;
import org.patryk3211.powergrid.kinetics.plotter.PlotterBlock;
import org.patryk3211.powergrid.kinetics.plotter.PlotterBlockEntity;
import org.patryk3211.powergrid.network.PGNet;

/** registration of the Meters group: gauges, energy meter, plotter, thermometer, CRTs, modular display, multimeter (multimeter item itself is registered by PGRegistry) */
public final class MetersGroup {
    private MetersGroup() {}
    public static void init() {
        PGRegistry.block("voltage_gauge", new GaugeBlock(GaugeBlock.Kind.VOLTAGE));
        PGRegistry.block("current_gauge", new GaugeBlock(GaugeBlock.Kind.CURRENT));
        PGRegistry.block("power_gauge", new GaugeBlock(GaugeBlock.Kind.POWER));
        PGRegistry.tile(VoltageGaugeBlockEntity.class, "voltage_meter");
        PGRegistry.tile(CurrentGaugeBlockEntity.class, "current_meter");
        PGRegistry.tile(PowerGaugeBlockEntity.class, "power_meter");
        BlockValues.resistances("voltage_gauge", "range_2kv", 2e7, "range_200v", 2e6, "range_20v", 2e5, "range_2v", 2e4);
        BlockValues.resistance("current_gauge", 0.05f);
        BlockValues.maxPower("current_gauge", 35, 2.0f);
        BlockValues.resistances("power_gauge", "series", 0.05f, "shunt_range_20kw", 2e7, "shunt_range_2kw", 2e7, "shunt_range_200w", 2e6, "shunt_range_20w", 2e5);
        BlockValues.maxPower("power_gauge", 35, 2.0f);

        PGRegistry.block("energy_meter", new EnergyMeterBlock());
        PGRegistry.tile(EnergyMeterBlockEntity.class, "energy_meter");
        BlockValues.resistances("energy_meter", "series", 0.025f, "shunt", 2e6);
        BlockValues.maxPower("energy_meter", 100, 2.0f);

        PGRegistry.block("plotter", new PlotterBlock());
        PGRegistry.tile(PlotterBlockEntity.class, "plotter");
        BlockValues.impact("plotter", 2.0);

        PGRegistry.block("thermometer", new ThermometerBlock());
        PGRegistry.tile(ThermometerBlockEntity.class, "thermometer");

        PGRegistry.block("crt", new CRTBlock(CRTBlock.Casing.NONE));
        PGRegistry.block("andesite_encased_crt", new CRTBlock(CRTBlock.Casing.ANDESITE), false);
        PGRegistry.block("brass_encased_crt", new CRTBlock(CRTBlock.Casing.BRASS), false);
        PGRegistry.tile(CRTBlockEntity.class, "crt");
        BlockValues.resistances("crt", "heater", 12, "coils", 40);
        BlockValues.maxPower("crt", 100, 3.0f);

        PGRegistry.block("modular_display", new ModularDisplayBlock());
        PGRegistry.tile(ModularDisplayBlockEntity.class, "modular_display");
        PGRegistry.item("display_module", new DisplayModuleItem());

        PGNet.add(SetCustomDisplayPacket.Handler.class, SetCustomDisplayPacket.class, Side.SERVER);
        PGNet.add(EnergyMeterInteractionPacket.Handler.class, EnergyMeterInteractionPacket.class, Side.SERVER);
        PGNet.add(DisplayBurnoutPacket.Handler.class, DisplayBurnoutPacket.class, Side.CLIENT);
    }
}
