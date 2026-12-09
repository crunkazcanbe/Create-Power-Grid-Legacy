package org.patryk3211.powergrid.client;

import java.util.HashMap;
import java.util.Map;

/** 1.20 vanilla texture names used by Create Big Cannons models -> the 1.12 texture that looks closest */
final class Remap {
    private static final Map<String, String> MC = new HashMap<>();

    static {
        String[][] t = {
                {"oak_planks", "planks_oak"}, {"spruce_planks", "planks_spruce"}, {"birch_planks", "planks_birch"},
                {"jungle_planks", "planks_jungle"}, {"acacia_planks", "planks_acacia"}, {"dark_oak_planks", "planks_big_oak"},
                {"mangrove_planks", "planks_jungle"}, {"cherry_planks", "planks_birch"}, {"bamboo_planks", "planks_birch"},
                {"bamboo_block", "planks_birch"}, {"crimson_planks", "nether_wart_block"}, {"warped_planks", "prismarine_dark"},
                {"blackstone", "obsidian"}, {"end_stone", "end_stone"}, {"glass", "glass"}, {"stone", "stone"},
                {"iron_bars", "iron_bars"}, {"oak_log", "log_oak"}, {"oak_log_top", "log_oak_top"}, {"barrel_top", "planks_spruce"}, {"amethyst_block", "purpur_block"},
        };
        for (String[] p : t) MC.put("minecraft:block/" + p[0], "minecraft:blocks/" + p[1]);
        String[] dye = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};
        for (String d : dye) MC.put("minecraft:block/" + d + "_wool", "minecraft:blocks/wool_colored_" + ("light_gray".equals(d) ? "silver" : d));
        MC.put("minecraft:entity/slime/slime", "minecraft:entity/slime/slime");
        MC.put("create:block/creative_casing", "powergrid:block/_create/creative_casing");
        MC.put("create:block/cardboard_block_side", "powergrid:block/_create/cardboard_block_side");
        MC.put("minecraft:block/coal_block", "minecraft:blocks/coal_block");
        for (String d : dye) {   // Create 1.20 seat textures (autocannon seats) -> 1.12 wool
            String w = "minecraft:blocks/wool_colored_" + ("light_gray".equals(d) ? "silver" : d);
            MC.put("create:block/seat/top_" + d, w);
            MC.put("create:block/seat/side_" + d, w);
        }
    }

    private Remap() {}

    static String texture(String id) {
        String m = MC.get(id);
        if (m != null) return m;
        if (id.startsWith("minecraft:block/")) return "minecraft:blocks/" + id.substring(16);
        if (id.startsWith("minecraft:item/")) return "minecraft:items/" + id.substring(15);
        return id;
    }
}
