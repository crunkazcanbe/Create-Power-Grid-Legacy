package org.patryk3211.powergrid.client.groups;

import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.client.lights.BulbRender;
import org.patryk3211.powergrid.client.lights.LightFixtureRenderer;
import org.patryk3211.powergrid.electricity.light.fixture.LightFixtureBlockEntity;

/** client side of the Lights group */
@SideOnly(Side.CLIENT)
public final class LightsClient {
    private LightsClient() {}

    public static void preInit() {
        BulbRender.registerPartials();
        ClientRegistry.bindTileEntitySpecialRenderer(LightFixtureBlockEntity.class, new LightFixtureRenderer());
        org.patryk3211.powergrid.client.PGRender.partial("electric_fan/propeller", "powergrid:block/electric_fan/propeller");
        ClientRegistry.bindTileEntitySpecialRenderer(org.patryk3211.powergrid.electricity.fan.ElectricFanBlockEntity.class, new org.patryk3211.powergrid.client.lights.ElectricFanRenderer());
        org.patryk3211.powergrid.client.PGRender.partial("spark_gap/arm", "powergrid:block/spark_gap/arm");
        ClientRegistry.bindTileEntitySpecialRenderer(org.patryk3211.powergrid.electricity.sparkgap.SparkGapBlockEntity.class, new org.patryk3211.powergrid.client.lights.SparkGapRenderer());
        org.patryk3211.powergrid.client.lights.FactoryLightRenderer.registerPartials();
        org.patryk3211.powergrid.client.PGRender.partial("ceiling_tile/ceiling_tile_light_light", "powergrid:block/ceiling_tile/ceiling_tile_light_light");
        ClientRegistry.bindTileEntitySpecialRenderer(org.patryk3211.powergrid.general.ceilingtile.lamp.CeilingTileLampBlockEntity.class, new org.patryk3211.powergrid.client.lights.CeilingTileLampRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(org.patryk3211.powergrid.electricity.light.factorylight.FactoryLightBlockEntity.class, new org.patryk3211.powergrid.client.lights.FactoryLightRenderer());
    }

    public static void init() {
    }
}
