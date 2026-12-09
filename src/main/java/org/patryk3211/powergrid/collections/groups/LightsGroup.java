package org.patryk3211.powergrid.collections.groups;

import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;
import org.patryk3211.powergrid.electricity.light.fixture.LightFixtureBlock;
import org.patryk3211.powergrid.electricity.light.fixture.LightFixtureBlockEntity;

import static org.patryk3211.powergrid.collections.PGRegistry.*;

/** lights, heaters and other powered devices (upstream ids + numbers) */
public final class LightsGroup {
    private LightsGroup() {}

    public static void init() {
        // deco (upstream general/*)
        block("conductive_casing", new org.patryk3211.powergrid.general.deco.CasingBlock());
        var plating = block("copper_plating", new org.patryk3211.powergrid.general.deco.CasingBlock());
        block("copper_plating_stairs", new org.patryk3211.powergrid.general.deco.PlatingStairsBlock(plating.getDefaultState()));
        var slab = block("copper_plating_slab", new org.patryk3211.powergrid.general.deco.PlatingSlabBlock(), false);
        item("copper_plating_slab", new org.patryk3211.powergrid.general.deco.PlatingSlabBlock.Item(slab));

        // bulbs: rated power, rated voltage, cold resistance, thermal mass (upstream LightBulb.setProperties)
        item("lv_light_bulb", new LightBulb(LightBulb.Kind.LV, 3, 12, 20, 0.001f));
        item("light_bulb", new LightBulb(LightBulb.Kind.NORMAL, 30, 120, 120, 0.005f));
        item("growth_lamp", new LightBulb(LightBulb.Kind.GROWTH, 120, 240, 120, 0.01f));

        block("light_fixture", new LightFixtureBlock());
        tile(LightFixtureBlockEntity.class, "light_fixture");

        block("heating_coil", new org.patryk3211.powergrid.electricity.heater.HeaterBlock());
        tile(org.patryk3211.powergrid.electricity.heater.HeaterBlockEntity.class, "heating_coil");
        BlockValues.resistance("heating_coil", 25);
        BlockValues.maxPower("heating_coil", 60, 1.0f);

        block("basin_heater", new org.patryk3211.powergrid.electricity.basinheater.BasinHeaterBlock());
        tile(org.patryk3211.powergrid.electricity.basinheater.BasinHeaterBlockEntity.class, "basin_heater");
        BlockValues.resistance("basin_heater", 10);

        block("electric_fan", new org.patryk3211.powergrid.electricity.fan.ElectricFanBlock());
        tile(org.patryk3211.powergrid.electricity.fan.ElectricFanBlockEntity.class, "electric_fan");
        BlockValues.resistance("electric_fan", 20);

        block("alarm_bell", new org.patryk3211.powergrid.electricity.bell.AlarmBellBlock());
        tile(org.patryk3211.powergrid.electricity.bell.AlarmBellBlockEntity.class, "alarm_bell");
        BlockValues.resistance("alarm_bell", 20);
        BlockValues.maxPower("alarm_bell", 50, 1.5f);

        block("electromagnet", new org.patryk3211.powergrid.electricity.electromagnet.ElectromagnetBlock());
        tile(org.patryk3211.powergrid.electricity.electromagnet.ElectromagnetBlockEntity.class, "electromagnet");
        BlockValues.resistance("electromagnet", 15);
        BlockValues.maxPower("electromagnet", 1500, 4.0f);

        block("spark_gap", new org.patryk3211.powergrid.electricity.sparkgap.SparkGapBlock());
        tile(org.patryk3211.powergrid.electricity.sparkgap.SparkGapBlockEntity.class, "spark_gap");

        block("factory_light", new org.patryk3211.powergrid.electricity.light.factorylight.FactoryLightBlock());
        tile(org.patryk3211.powergrid.electricity.light.factorylight.FactoryLightBlockEntity.class, "factory_light");
        block("factory_light_light", new org.patryk3211.powergrid.electricity.light.factorylight.FactoryLightLightBlock(), false)
                .setCreativeTab(null);

        block("ceiling_tile", new org.patryk3211.powergrid.general.ceilingtile.CeilingTileBlock());
        block("ceiling_tile_solar", new org.patryk3211.powergrid.general.ceilingtile.solar.CeilingTileSolarBlock(), false);
        // ---- string lights
        item("string_light_cord", new org.patryk3211.powergrid.electricity.light.string.StringLightCordItem());
        block("string_light_block", new org.patryk3211.powergrid.electricity.light.string.StringLightBlock(), false);
        block("ceiling_tile_lamp", new org.patryk3211.powergrid.general.ceilingtile.lamp.CeilingTileLampBlock(), false);
        tile(org.patryk3211.powergrid.general.ceilingtile.lamp.CeilingTileLampBlockEntity.class, "ceiling_tile_lamp");
        block("ceiling_tile_connector", new org.patryk3211.powergrid.general.ceilingtile.wire.CeilingTileConnectorBlock(false), false);
        tile(org.patryk3211.powergrid.general.ceilingtile.wire.CeilingTileConnectorBlock.Connector.class, "ceiling_tile_connector");
        block("ceiling_tile_junction", new org.patryk3211.powergrid.general.ceilingtile.wire.CeilingTileConnectorBlock(true), false);
        tile(org.patryk3211.powergrid.general.ceilingtile.wire.CeilingTileConnectorBlock.Junction.class, "ceiling_tile_junction");
    }
}
