package org.patryk3211.powergrid.compat;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.melonstudios.melonlib.recipe.FluidIngredient;
import com.melonstudios.melonlib.recipe.Ingredient;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import nl.melonstudios.create.init.BlockInit;
import nl.melonstudios.create.init.ItemInit;
import nl.melonstudios.create.item.ItemIngredient;
import nl.melonstudios.create.recipe.DeployerRecipe;
import nl.melonstudios.create.recipe.MixingRecipe;
import nl.melonstudios.create.recipe.sequence.SequenceResult;
import nl.melonstudios.create.recipe.sequence.SequenceStep;
import nl.melonstudios.create.recipe.sequence.SequencedRecipes;
import nl.melonstudios.create.recipe.server.CuttingRecipes;
import nl.melonstudios.create.recipe.server.DeployerRecipes;
import nl.melonstudios.create.recipe.server.MixingRecipes;
import nl.melonstudios.create.recipe.server.PressingRecipes;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.PGRegistry;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Power Grid's Create recipes on Create Legacy+ (upstream data/powergrid/recipes/<type>, bundled as
 * assets/powergrid/pg_recipes): pressing, cutting, deploying, item application (as deploying), mixing, sequenced assembly
 * and mechanical crafting (registered as a big shaped recipe, which Create Legacy+'s mechanical crafters craft like
 * Create does). Also maps 1.20 Create / vanilla item ids and forge tags to their 1.12 counterparts.
 */
public final class CreateCompat {
    private CreateCompat() {}

    private static final Map<String, String> VANILLA = new HashMap<>();
    static {
        String[][] m = {
                {"terracotta", "hardened_clay"}, {"lapis_lazuli", "dye@4"}, {"copper_block", "#blockCopper"},
                {"amethyst_shard", "#gemQuartz"}, {"dried_kelp", "#slimeball"}, {"glass_pane", "glass_pane"},
                {"iron_nugget", "iron_nugget"}, {"slime_ball", "slime_ball"}, {"stone_button", "stone_button"},
        };
        for (String[] p : m) VANILLA.put(p[0], p[1]);
    }

    /** a 1.20 item id as a 1.12 stack (EMPTY = unknown) */
    public static ItemStack stack(String id) {
        ResourceLocation rl = new ResourceLocation(id);
        String path = rl.getPath();
        if ("create".equals(rl.getNamespace())) {
            String p = path.equals("crushed_raw_iron") ? "crushed_iron_ore" : path.equals("crushed_raw_gold") ? "crushed_gold_ore"
                    : path.equals("crushed_raw_copper") ? "crushed_copper_ore" : path.equals("crushed_raw_zinc") ? "crushed_zinc_ore" : path;
            int i = Arrays.asList(ItemIngredient.NAME_LOOKUP).indexOf(p);
            if (i >= 0) return new ItemStack(ItemInit.INGREDIENT, 1, i);
            switch (path) {
                case "shaft": return new ItemStack(BlockInit.SHAFT);
                case "cogwheel": return new ItemStack(BlockInit.COG_SMALL);
                case "large_cogwheel": return new ItemStack(BlockInit.COG_LARGE);
                case "andesite_casing": return new ItemStack(BlockInit.CASING);
                case "copycat_panel": return new ItemStack(BlockInit.COPYCAT_PANEL);
                case "display_board": { Item it = Item.getByNameOrId("create:flap_display"); if (it != null) return new ItemStack(it); break; }
                default: break;
            }
            Item it = Item.getByNameOrId(id);
            return it == null ? ItemStack.EMPTY : new ItemStack(it);
        }
        if ("minecraft".equals(rl.getNamespace())) {
            String v = VANILLA.get(path);
            if (v != null) {
                if (v.startsWith("#")) {
                    List<ItemStack> ores = OreDictionary.getOres(v.substring(1));
                    return ores.isEmpty() ? ItemStack.EMPTY : ores.get(0).copy();
                }
                int meta = 0;
                if (v.contains("@")) { meta = Integer.parseInt(v.substring(v.indexOf('@') + 1)); v = v.substring(0, v.indexOf('@')); }
                Item it = Item.getByNameOrId("minecraft:" + v);
                return it == null ? ItemStack.EMPTY : new ItemStack(it, 1, meta);
            }
        }
        Item it = Item.getByNameOrId(id);
        return it == null ? ItemStack.EMPTY : new ItemStack(it);
    }

    /** forge / minecraft tag -> ore dictionary name (null = special) */
    @Nullable
    public static String ore(String tag) {
        ResourceLocation rl = new ResourceLocation(tag);
        String p = rl.getPath();
        if (p.contains("/")) {
            String kind = p.substring(0, p.indexOf('/')), mat = p.substring(p.indexOf('/') + 1);
            String cap = Character.toUpperCase(mat.charAt(0)) + mat.substring(1);
            switch (kind) {
                case "plates": return "plate" + cap;
                case "ingots": return "ingot" + cap;
                case "nuggets": return "nugget" + cap;
                case "wires": return "wire" + cap;
                case "storage_blocks": return "block" + cap;
                case "dusts": return "dust" + cap;
                case "gems": return "gem" + cap;
                case "rods": return "stick" + cap;
                default: return kind + cap;
            }
        }
        switch (p) {
            case "copper_coils": return "coilCopper";
            case "wooden_slabs": return "slabWood";
            case "coals": return "powergridCoals";
            default: return p;
        }
    }

    public static Object oreOrStack(JsonObject o) {
        if (o.has("tag")) return ore(o.get("tag").getAsString());
        ItemStack s = stack(o.get("item").getAsString());
        if (s.isEmpty()) throw new IllegalArgumentException("unknown item " + o.get("item"));
        return s;
    }

    public static Ingredient ingredient(JsonElement e) {
        if (e.isJsonArray()) e = e.getAsJsonArray().get(0);
        JsonObject o = e.getAsJsonObject();
        if (o.has("tag")) return Ingredient.of(ore(o.get("tag").getAsString()));
        ItemStack s = stack(o.get("item").getAsString());
        if (s.isEmpty()) throw new IllegalArgumentException("unknown item " + o.get("item"));
        return Ingredient.of(s, false);
    }

    public static ItemStack result(JsonObject o) {
        ItemStack s = stack(o.get("item").getAsString()).copy();
        if (s.isEmpty()) throw new IllegalArgumentException("unknown item " + o.get("item"));
        if (o.has("count")) s.setCount(o.get("count").getAsInt());
        return s;
    }

    @Nullable
    public static FluidStack fluid(JsonObject o) {
        String id = o.get("fluid").getAsString();
        String name = id.equals("minecraft:water") ? "water" : id.equals("minecraft:lava") ? "lava" : id.equals("powergrid:acid") ? "powergrid_acid" : new ResourceLocation(id).getPath();
        var f = FluidRegistry.getFluid(name);
        return f == null ? null : new FluidStack(f, o.has("amount") ? o.get("amount").getAsInt() : 1000);
    }

    /** ore names our items belong to (upstream forge tags) + the coal stand-in */
    public static void registerOres() {
        oreItem("wireCopper", "wire");
        oreItem("wireIron", "iron_wire");
        oreItem("wireGold", "golden_wire");
        oreItem("plateZinc", "zinc_sheet");
        oreItem("coilCopper", "copper_coil");
        OreDictionary.registerOre("powergridCoals", new ItemStack(Items.COAL, 1, 0));
        OreDictionary.registerOre("powergridCoals", new ItemStack(Items.COAL, 1, 1));
        // Create Legacy+ sheets / nuggets under the common ore names when it does not already do so
        for (String[] p : new String[][]{{"plateCopper", "copper_sheet"}, {"plateIron", "iron_sheet"}, {"plateGold", "gold_sheet"},
                {"plateBrass", "brass_sheet"}, {"nuggetCopper", "copper_nugget"}, {"ingotZinc", "zinc_ingot"}, {"ingotCopper", "copper_ingot"}}) {
            ItemStack s = stack("create:" + p[1]);
            if (!s.isEmpty() && !hasOre(p[0], s)) OreDictionary.registerOre(p[0], s);
        }
    }

    private static boolean hasOre(String ore, ItemStack s) {
        for (ItemStack o : OreDictionary.getOres(ore)) if (OreDictionary.itemMatches(o, s, false)) return true;
        return false;
    }

    private static void oreItem(String ore, String id) {
        Item it = PGRegistry.item(id);
        if (it != null) OreDictionary.registerOre(ore, it);
    }

    // ------------------------------------------------------------------ loading
    private static net.minecraftforge.registries.IForgeRegistry<IRecipe> craftingRegistry;

    /** mechanical crafting -> big shaped recipes (from RegistryEvent.Register<IRecipe>) */
    public static void registerCraftingRecipes(net.minecraftforge.registries.IForgeRegistry<IRecipe> registry) {
        craftingRegistry = registry;
        load(true);
        craftingRegistry = null;
    }

    /** the Create machine recipes (post init, after Create Legacy+'s own) */
    public static void registerRecipes() {
        load(false);
    }

    private static void load(boolean crafting) {
        List<String> files = new ArrayList<>();
        try (InputStream in = CreateCompat.class.getResourceAsStream("/assets/powergrid/pg_recipes/index.txt")) {
            if (in == null) return;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String l; (l = r.readLine()) != null; ) if (!l.trim().isEmpty()) files.add(l.trim());
        } catch (Exception e) { PowerGrid.LOGGER.error("recipe index", e); return; }
        int ok = 0;
        for (String f : files) {
            if (f.startsWith("mechanical_crafting/") != crafting) continue;
            try (InputStream in = CreateCompat.class.getResourceAsStream("/assets/powergrid/pg_recipes/" + f)) {
                JsonObject o = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                String id = "powergrid:" + f.substring(0, f.length() - 5);
                if (register(id, o)) ok++;
            } catch (Exception e) {
                PowerGrid.LOGGER.warn("Power Grid recipe {} skipped: {}", f, e.toString());
            }
        }
        PowerGrid.LOGGER.info("Power Grid: {} {} recipes registered", ok, crafting ? "mechanical crafting" : "Create machine");
    }

    private static boolean register(String id, JsonObject o) {
        String type = o.get("type").getAsString();
        JsonArray ins = o.has("ingredients") ? o.getAsJsonArray("ingredients") : new JsonArray();
        JsonArray outs = o.has("results") ? o.getAsJsonArray("results") : new JsonArray();
        switch (type) {
            case "create:pressing":
                PressingRecipes.instance.addRecipe(id, ingredient(ins.get(0)), result(outs.get(0).getAsJsonObject()));
                return true;
            case "create:cutting":
                CuttingRecipes.instance.addRecipe(id, ingredient(ins.get(0)), result(outs.get(0).getAsJsonObject()),
                        o.has("processingTime") ? o.get("processingTime").getAsInt() : 100);
                return true;
            case "create:deploying":
            case "create:item_application": {
                boolean keep = o.has("keepHeldItem") && o.get("keepHeldItem").getAsBoolean();
                DeployerRecipes.instance.addRecipe(id, ingredient(ins.get(0)), ingredient(ins.get(1)), result(outs.get(0).getAsJsonObject()),
                        keep ? DeployerRecipe.InputType.KEEP : DeployerRecipe.InputType.CONSUME);
                if (type.equals("create:item_application")) ItemApplication.add(ins.get(0), ins.get(1), outs.get(0).getAsJsonObject());
                return true;
            }
            case "powergrid:boost_recipe": {
                // upstream BoostRecipe: a deployer applies an integrated circuit -> the tool comes out boosted (fresh, Damage 0)
                ItemStack out = result(outs.get(0).getAsJsonObject());
                org.patryk3211.powergrid.equipment.ItemBoostUtils.setBoosted(out, true);
                DeployerRecipes.instance.addRecipe(id, ingredient(ins.get(0)), ingredient(ins.get(1)), out, DeployerRecipe.InputType.CONSUME);
                return true;
            }
            case "create:mixing": {
                List<Ingredient> items = new ArrayList<>();
                List<FluidIngredient> fluids = new ArrayList<>();
                for (JsonElement e : ins) {
                    JsonObject io = e.isJsonObject() ? e.getAsJsonObject() : null;
                    if (io != null && io.has("fluid")) {
                        FluidStack fs = fluid(io);
                        if (fs == null) throw new IllegalArgumentException("fluid " + io.get("fluid"));
                        fluids.add(FluidIngredient.of(fs));
                    } else items.add(ingredient(e));
                }
                List<ItemStack> itemOut = new ArrayList<>();
                List<FluidStack> fluidOut = new ArrayList<>();
                for (JsonElement e : outs) {
                    JsonObject ro = e.getAsJsonObject();
                    if (ro.has("fluid")) { FluidStack fs = fluid(ro); if (fs == null) throw new IllegalArgumentException("fluid " + ro.get("fluid")); fluidOut.add(fs); }
                    else itemOut.add(result(ro));
                }
                String heat = o.has("heatRequirement") ? o.get("heatRequirement").getAsString() : "none";
                int h = heat.equals("superheated") ? 2 : heat.equals("heated") ? 1 : 0;
                MixingRecipes.instance.addRecipe(id, new MixingRecipe(items, fluids, itemOut, fluidOut, h, 100));
                return true;
            }
            case "create:sequenced_assembly": {
                ItemStack transitional = result(o.getAsJsonObject("transitionalItem"));
                List<SequenceStep> steps = new ArrayList<>();
                for (JsonElement se : o.getAsJsonArray("sequence")) {
                    JsonObject so = se.getAsJsonObject();
                    String st = so.get("type").getAsString();
                    JsonArray sin = so.getAsJsonArray("ingredients");
                    switch (st) {
                        case "create:pressing": steps.add(SequenceStep.pressing()); break;
                        case "create:cutting": steps.add(SequenceStep.cutting()); break;
                        case "create:deploying": steps.add(SequenceStep.deploying(ingredient(sin.get(1)))); break;
                        case "create:filling": {
                            // Create Legacy+ has no filling step: deploy a bucket of the fluid instead (port stand-in)
                            FluidStack fs = fluid(sin.get(1).getAsJsonObject());
                            if (fs == null) throw new IllegalArgumentException("fluid");
                            ItemStack bucket = FluidUtil.getFilledBucket(new FluidStack(fs.getFluid(), 1000));
                            steps.add(SequenceStep.deploying(Ingredient.of(bucket, true)));
                            break;
                        }
                        default: throw new IllegalArgumentException("step " + st);
                    }
                }
                JsonArray res = o.getAsJsonArray("results");
                List<Object> chances = new ArrayList<>();
                ItemStack main = result(res.get(0).getAsJsonObject());
                for (int i = 1; i < res.size(); i++) {
                    JsonObject ro = res.get(i).getAsJsonObject();
                    ItemStack s = stack(ro.get("item").getAsString());
                    if (s.isEmpty()) continue;
                    chances.add(s);
                    chances.add(ro.has("chance") ? ro.get("chance").getAsFloat() : 1f);
                }
                SequenceResult result = sequenceResult(main, res.get(0).getAsJsonObject().has("chance") ? res.get(0).getAsJsonObject().get("chance").getAsFloat() : 100f, chances);
                SequencedRecipes.instance.addRecipe(id, ingredient(o.get("ingredient")), transitional, ImmutableList.copyOf(steps),
                        o.has("loops") ? o.get("loops").getAsInt() : 1, result);
                return true;
            }
            case "create:mechanical_crafting": {
                JsonArray pat = o.getAsJsonArray("pattern");
                List<Object> args = new ArrayList<>();
                int width = 0;
                for (JsonElement p : pat) width = Math.max(width, p.getAsString().length());
                for (JsonElement p : pat) {
                    StringBuilder sb = new StringBuilder(p.getAsString());
                    while (sb.length() < width) sb.append(' ');
                    args.add(sb.toString());
                }
                for (Map.Entry<String, JsonElement> k : o.getAsJsonObject("key").entrySet()) {
                    args.add(k.getKey().charAt(0));
                    args.add(oreOrStack(k.getValue().getAsJsonObject()));
                }
                ShapedOreRecipe r = new ShapedOreRecipe(new ResourceLocation(id), result(o.getAsJsonObject("result")), args.toArray());
                r.setRegistryName(new ResourceLocation(id));
                if (craftingRegistry != null) craftingRegistry.register(r); else ForgeRegistries.RECIPES.register(r);
                MECHANICAL.add(r);
                return true;
            }
            case "powergrid:magnetization":
                Magnetization.add(id, ingredient(ins.get(0)), result(outs.get(0).getAsJsonObject()));
                return true;
            default:
                throw new IllegalArgumentException("type " + type);
        }
    }

    /** big (> 3x3) shaped recipes for Create's mechanical crafters, for JEI */
    public static final List<IRecipe> MECHANICAL = new ArrayList<>();

    private static SequenceResult sequenceResult(ItemStack main, float mainChance, List<Object> extra) {
        return extra.isEmpty() ? new SequenceResult(main) : new SequenceResult(main, mainChance, extra.toArray());
    }

    /** item application (Create: right-click a block with an item to turn it into another block) */
    public static final class ItemApplication {
        public static final List<Object[]> RECIPES = new ArrayList<>();

        static void add(JsonElement block, JsonElement item, JsonObject result) {
            ItemStack b = block.getAsJsonObject().has("item") ? stack(block.getAsJsonObject().get("item").getAsString()) : ItemStack.EMPTY;
            ItemStack r = result(result);
            if (b.isEmpty() || !(b.getItem() instanceof net.minecraft.item.ItemBlock) || !(r.getItem() instanceof net.minecraft.item.ItemBlock)) return;
            RECIPES.add(new Object[]{((net.minecraft.item.ItemBlock) b.getItem()).getBlock(), ingredient(item), ((net.minecraft.item.ItemBlock) r.getItem()).getBlock()});
        }

        @Nullable
        public static Block apply(Block target, ItemStack held) {
            for (Object[] r : RECIPES) if (r[0] == target && ((Ingredient) r[1]).matches(held)) return (Block) r[2];
            return null;
        }
    }

    /** Power Grid's magnetization recipes (electromagnet / lightning), read by the electromagnet */
    public static final class Magnetization {
        public static final Map<String, Object[]> RECIPES = new LinkedHashMap<>();
        static void add(String id, Ingredient in, ItemStack out) { RECIPES.put(id, new Object[]{in, out}); }

        @Nullable
        public static ItemStack result(ItemStack input) {
            for (Object[] r : RECIPES.values()) if (((Ingredient) r[0]).matches(input)) return ((ItemStack) r[1]).copy();
            return null;
        }
    }

    public static boolean blockIs(Block b, String id) { return b.getRegistryName() != null && b.getRegistryName().toString().equals(id); }
}
