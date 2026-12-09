package org.patryk3211.powergrid.collections.groups;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.battery.*;
import org.patryk3211.powergrid.electricity.febridge.FEInverterBlock;
import org.patryk3211.powergrid.electricity.febridge.FEInverterBlockEntity;
import org.patryk3211.powergrid.electricity.solarpanel.SolarPanelBlock;
import org.patryk3211.powergrid.electricity.solarpanel.SolarPanelBlockEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.CordItem;
import org.patryk3211.powergrid.electricity.wireconnector.CordJunctionBlock;
import org.patryk3211.powergrid.electricity.wireconnector.CordJunctionBlockEntity;
import org.patryk3211.powergrid.equipment.baton.ElectroBatonItem;
import org.patryk3211.powergrid.equipment.drill.DrillItem;
import org.patryk3211.powergrid.equipment.portablebattery.PortableBatteryBlock;
import org.patryk3211.powergrid.equipment.portablebattery.PortableBatteryBlockEntity;
import org.patryk3211.powergrid.equipment.portablebattery.PortableBatteryItem;
import org.patryk3211.powergrid.equipment.saw.SawItem;
import org.patryk3211.powergrid.equipment.zapper.ElectroZapperItem;
import org.patryk3211.powergrid.equipment.zapper.ZapProjectileEntity;

import static org.patryk3211.powergrid.collections.PGRegistry.*;

/** registration of the Storage device group: batteries, FE inverter, solar panel, power cords, portable battery + tools */
public final class StorageGroup {
    private StorageGroup() {}

    public static void init() {
        // ---- batteries
        block("battery", new BatteryBlock(SimpleBatterySpec.ACID_BATTERY));
        BlockValues.maxPower("battery", 100, 1.5f);
        tile(BatteryBlockEntity.class, "battery");
        block("potato_battery", new PotatoBatteryBlock());
        tile(PotatoBatteryBlockEntity.class, "potato_battery");

        // ---- FE inverter
        block("fe_inverter", new FEInverterBlock());
        tile(FEInverterBlockEntity.class, "fe_inverter");

        // ---- solar panel
        block("solar_panel", new SolarPanelBlock());
        tile(SolarPanelBlockEntity.class, "solar_panel");
        block("solar_panel_bearing", new org.patryk3211.powergrid.electricity.solarpanel.SolarPanelBearingBlock());
        tile(org.patryk3211.powergrid.electricity.solarpanel.SolarPanelBearingBlockEntity.class, "solar_panel_bearing");
        BlockValues.impact("solar_panel_bearing", 4);

        // ---- power cord
        item("copper_cord", new CordItem());
        block("cord_junction", new CordJunctionBlock());
        tile(CordJunctionBlockEntity.class, "cord_junction");

        // ---- portable battery (block without its own item: the worn battery item places it)
        block("portable_battery", new PortableBatteryBlock(() -> item("portable_battery")), false);
        item("portable_battery", new PortableBatteryItem(() -> block("portable_battery")));
        tile(PortableBatteryBlockEntity.class, "portable_battery");
        BlockValues.resistance("portable_battery", 25);
        BlockValues.maxPower("portable_battery", 100, 1.0f);

        // ---- tools
        item("electrozapper", new ElectroZapperItem());
        item("electrobaton", new ElectroBatonItem());
        item("portable_drill", new DrillItem());
        item("portable_saw", new SawItem());
        EntityRegistry.registerModEntity(PowerGrid.asResource("zap_projectile"), ZapProjectileEntity.class, "powergrid.zap_projectile",
                40, PowerGrid.instance, 64, 1, true);

        MinecraftForge.EVENT_BUS.register(new Events());
        MinecraftForge.EVENT_BUS.register(new DrillItem.Events());
    }

    public static final class Events {
        @SubscribeEvent
        public void worldTick(TickEvent.WorldTickEvent e) {
            if(e.phase == TickEvent.Phase.END)
                CordItem.tickPairs(e.world);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void blockBreak(BlockEvent.BreakEvent e) {
            if(!e.isCanceled())
                CordItem.beforeBreak(e.getWorld(), e.getPos());
        }
    }

}
