package org.patryk3211.powergrid.collections;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.config.BlockValues;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.resistor.CreativeResistorBlockEntity;
import org.patryk3211.powergrid.electricity.resistor.ResistorBlock;
import org.patryk3211.powergrid.electricity.resistor.ResistorBlockEntity;
import org.patryk3211.powergrid.electricity.wire.WireCutterItem;
import org.patryk3211.powergrid.electricity.wire.WireItem;
import org.patryk3211.powergrid.electricity.wire.WireType;
import org.patryk3211.powergrid.electricity.wireconnector.ConnectorBlock;
import org.patryk3211.powergrid.electricity.wireconnector.ConnectorBlockEntity;
import org.patryk3211.powergrid.equipment.MultimeterItem;

import java.util.*;
import java.util.function.Supplier;

/**
 * All Power Grid blocks / items / tile entities (upstream ModdedBlocks + ModdedItems + ModdedBlockEntities, same ids).
 * Groups add themselves through {@link #block} / {@link #item} from {@link #init()}.
 */
public final class PGRegistry {
    private PGRegistry() {}

    public static final List<Block> BLOCKS = new ArrayList<>();
    public static final List<Item> ITEMS = new ArrayList<>();
    public static final Map<String, Block> BLOCK_BY_ID = new LinkedHashMap<>();
    public static final Map<String, Item> ITEM_BY_ID = new LinkedHashMap<>();
    private static final Map<Class<? extends TileEntity>, String> TILES = new LinkedHashMap<>();

    public static final CreativeTabs TAB = new CreativeTabs("powergrid") {
        @Override
        public ItemStack createIcon() {
            Item i = ITEM_BY_ID.get("lv_light_bulb");
            if(i == null) i = ITEM_BY_ID.get("wire");
            return new ItemStack(i);
        }
    };

    public static <B extends Block> B block(String id, B block) {
        return block(id, block, true);
    }

    public static <B extends Block> B block(String id, B block, boolean withItem) {
        block.setRegistryName(PowerGrid.MOD_ID, id);
        block.setTranslationKey(PowerGrid.MOD_ID + "." + id);
        block.setCreativeTab(TAB);
        BLOCKS.add(block);
        BLOCK_BY_ID.put(id, block);
        if(withItem) {
            ItemBlock ib = new ItemBlock(block);
            ib.setRegistryName(block.getRegistryName());
            ITEMS.add(ib);
            ITEM_BY_ID.put(id, ib);
        }
        return block;
    }

    public static <I extends Item> I item(String id, I item) {
        item.setRegistryName(PowerGrid.MOD_ID, id);
        item.setTranslationKey(PowerGrid.MOD_ID + "." + id);
        item.setCreativeTab(TAB);
        ITEMS.add(item);
        ITEM_BY_ID.put(id, item);
        return item;
    }

    public static void tile(Class<? extends TileEntity> cls, String id) {
        TILES.put(cls, id);
    }

    public static Block block(String id) { return BLOCK_BY_ID.get(id); }
    public static Item item(String id) { return ITEM_BY_ID.get(id); }

    /** create every block / item (preInit) */
    public static void init() {
        org.patryk3211.powergrid.compat.ModdedFluids.register();
        // ---- wires
        for(WireType t : WireType.TYPES.values()) {
            if(t.id.equals("string_light_cord") || t.id.equals("cord")) continue;   // cords: see later groups
            item(t.id, new WireItem(t));
        }
        item("wire_cutter", new WireCutterItem());
        item("multimeter", new MultimeterItem());

        // ---- connectors
        block("wire_connector", new ConnectorBlock(false));
        block("heavy_wire_connector", new ConnectorBlock(true));
        tile(ConnectorBlockEntity.class, "wire_connector");

        // ---- creative
        block("creative_voltage_source", new CreativeSourceBlock(true));
        block("creative_current_source", new CreativeSourceBlock(false));
        tile(CreativeSourceBlockEntity.class, "creative_source");
        block("creative_resistor", new ResistorBlock(true));
        tile(CreativeResistorBlockEntity.class, "creative_resistor");

        // ---- resistor
        block("power_resistor", new ResistorBlock(false));
        tile(ResistorBlockEntity.class, "resistor");
        BlockValues.maxPower("power_resistor", 1000, 2.0f);

        Groups.init();
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> e) {
        e.getRegistry().registerAll(BLOCKS.toArray(new Block[0]));
        for(var t : TILES.entrySet())
            GameRegistry.registerTileEntity(t.getKey(), PowerGrid.asResource(t.getValue()));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> e) {
        e.getRegistry().registerAll(ITEMS.toArray(new Item[0]));
    }

    /** ore names before the JSON crafting recipes load (items exist, Create Legacy+'s ore dict is in) */
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.HIGHEST)
    public static void registerRecipes(RegistryEvent.Register<net.minecraft.item.crafting.IRecipe> e) {
        org.patryk3211.powergrid.compat.CreateCompat.registerOres();
        org.patryk3211.powergrid.compat.CreateCompat.registerCraftingRecipes(e.getRegistry());
        e.getRegistry().register(new org.patryk3211.powergrid.electricity.light.string.StringLightCordRecipe());
    }
}
