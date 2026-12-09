package org.patryk3211.powergrid.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.collections.PGRegistry;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;

/**
 * Client setup. Block models: our states are mapped onto upstream's generated 1.20 blockstates (assets/powergrid/pg_blockstates,
 * same property names) and their 1.20 models are baked as they are by {@link MM}. Flat items use their own 1.20 item JSON
 * (vanilla 1.12 reads "item/generated" models); block items use the upstream item model through MM.
 */
@SideOnly(Side.CLIENT)
public final class PGClient {
    private PGClient() {}

    /** per-block override: state -> {blockstate file, property string} (for blocks whose upstream state set differs) */
    public static final Map<Block, Function<IBlockState, String[]>> MODEL_OVERRIDES = new HashMap<>();
    /** blocks drawn only by a TESR (no static model) */
    public static final Set<Block> TESR_ONLY = new HashSet<>();

    public static void preInit() {
        ModelLoaderRegistry.registerLoader(MM.INSTANCE);
        MinecraftForge.EVENT_BUS.register(new PGClient.Events());
        MinecraftForge.EVENT_BUS.register(new WireRenderer());
        MinecraftForge.EVENT_BUS.register(new PGPonder());
        PGPonder.preInit();
        MinecraftForge.EVENT_BUS.register(new ClientInteractions());
        MinecraftForge.EVENT_BUS.register(new Object() {
            @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
            public void clientTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent e) {
                var w = net.minecraft.client.Minecraft.getMinecraft().world;
                if (e.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.START && w != null && !net.minecraft.client.Minecraft.getMinecraft().isGamePaused())
                    org.patryk3211.powergrid.electricity.GlobalElectricNetworks.getWorldNetworks(w).preTick();
            }
        });
        ClientGroups.preInit();
    }

    public static void init() {
        ClientGroups.init();
    }

    // ------------------------------------------------------------------ upstream blockstates
    private static final Map<String, JsonObject> BS = new HashMap<>();

    @Nullable
    static JsonObject bs(String name) {
        return BS.computeIfAbsent(name, n -> {
            try (InputStream in = PGClient.class.getResourceAsStream("/assets/powergrid/pg_blockstates/" + n + ".json")) {
                return in == null ? null : new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) { return null; }
        });
    }

    /** the upstream variant whose key holds every name=value asked for (first match); multipart: the parts that apply */
    @Nullable
    static List<JsonObject> variants(String name, String want) {
        JsonObject b = bs(name);
        if (b == null) return null;
        Set<String> need = new HashSet<>();
        for (String p : want.split(",")) if (!p.isEmpty()) need.add(p);
        List<JsonObject> out = new ArrayList<>();
        if (b.has("multipart")) {
            for (JsonElement partE : b.getAsJsonArray("multipart")) {
                JsonObject part = partE.getAsJsonObject();
                if (part.has("when") && !matches(part.getAsJsonObject("when"), need)) continue;
                JsonElement apply = part.get("apply");
                out.add(apply.isJsonArray() ? apply.getAsJsonArray().get(0).getAsJsonObject() : apply.getAsJsonObject());
            }
            return out;
        }
        if (!b.has("variants")) return null;
        for (int pass = 0; pass < 3; pass++) {
            for (Map.Entry<String, JsonElement> e : b.getAsJsonObject("variants").entrySet()) {
                Set<String> have = new HashSet<>(Arrays.asList(e.getKey().split(",")));
                if (e.getKey().isEmpty() || have.containsAll(need)) {
                    JsonElement v = e.getValue();
                    out.add(v.isJsonArray() ? v.getAsJsonArray().get(0).getAsJsonObject() : v.getAsJsonObject());
                    return out;
                }
            }
            // relax: keep only orientation properties, then nothing
            Set<String> keep = new HashSet<>();
            if (pass == 0) for (String p : need) if (p.startsWith("facing=") || p.startsWith("axis=") || p.startsWith("axis_along_first=") || p.startsWith("rotation=")) keep.add(p);
            need = keep;
        }
        return null;
    }

    private static boolean matches(JsonObject when, Set<String> need) {
        if (when.has("OR")) {
            for (JsonElement o : when.getAsJsonArray("OR")) if (matches(o.getAsJsonObject(), need)) return true;
            return false;
        }
        for (Map.Entry<String, JsonElement> e : when.entrySet()) {
            boolean any = false;
            for (String v : e.getValue().getAsString().split("\\|")) if (need.contains(e.getKey() + "=" + v)) any = true;
            if (!any) return false;
        }
        return true;
    }

    public static String specFor(String name, String want) {
        String key = name + "#" + want;
        if (MM.has(key)) return key;
        List<JsonObject> vs = variants(name, want);
        MM.Spec s = MM.spec(key);
        if (vs == null || vs.isEmpty()) {
            PowerGrid.LOGGER.warn("no Power Grid model for {} [{}]", name, want);
            s.part("powergrid:block/wire_connector");
            return key;
        }
        for (JsonObject v : vs)
            s.part(v.get("model").getAsString()).rot(v.has("x") ? v.get("x").getAsFloat() : 0, v.has("y") ? v.get("y").getAsFloat() : 0);
        return key;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static String propString(IBlockState s) {
        List<String> l = new ArrayList<>();
        for (IProperty p : s.getPropertyKeys()) l.add(p.getName() + "=" + p.getName(s.getValue(p)));
        Collections.sort(l);
        return String.join(",", l);
    }

    static String[] modelOf(IBlockState s) {
        var o = MODEL_OVERRIDES.get(s.getBlock());
        if (o != null) return o.apply(s);
        return new String[]{s.getBlock().getRegistryName().getPath(), propString(s)};
    }

    @Nullable
    static String itemParent(String name) {
        try (InputStream in = PGClient.class.getResourceAsStream("/assets/powergrid/models/item/" + name + ".json")) {
            if (in == null) return null;
            JsonObject o = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            return o.has("parent") ? o.get("parent").getAsString() : "";
        } catch (Exception e) { return null; }
    }

    public static final class Events {
        @SubscribeEvent
        public void models(ModelRegistryEvent e) {
            for (Block b : PGRegistry.BLOCKS) {
                if (b instanceof net.minecraftforge.fluids.BlockFluidClassic) {
                    String fluid = b.getRegistryName().getPath();
                    ModelLoader.setCustomStateMapper(b, new StateMapperBase() {
                        @Override
                        protected ModelResourceLocation getModelResourceLocation(IBlockState s) { return new ModelResourceLocation("powergrid:fluid", fluid); }
                    });
                    continue;
                }
                Map<IBlockState, String> keys = new HashMap<>();
                boolean tesrOnly = TESR_ONLY.contains(b);
                for (IBlockState s : b.getBlockState().getValidStates()) {
                    if (tesrOnly) { keys.put(s, "empty"); continue; }
                    String[] m = modelOf(s);
                    keys.put(s, specFor(m[0], m[1]));
                }
                if (tesrOnly && !MM.has("empty")) MM.spec("empty").part("powergrid:block/_empty");
                ModelLoader.setCustomStateMapper(b, new StateMapperBase() {
                    @Override
                    protected ModelResourceLocation getModelResourceLocation(IBlockState s) { return MM.mrl(keys.get(s)); }
                });
            }
            PGRender.registerPartials(PGRegistry.ITEMS.get(0));
            for (Item item : PGRegistry.ITEMS) {
                String n = item.getRegistryName().getPath();
                String parent = itemParent(n);
                if (parent != null && (parent.endsWith("item/generated") || parent.endsWith("item/handheld"))) {
                    ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation("powergrid:" + n, "inventory"));
                } else if (parent != null) {
                    MM.spec("item:" + n).part("powergrid:item/" + n);
                    ModelLoader.setCustomModelResourceLocation(item, 0, MM.mrl("item:" + n));
                } else if (item instanceof ItemBlock ib) {
                    IBlockState up = ib.getBlock().getDefaultState();
                    String[] m = modelOf(up);
                    ModelLoader.setCustomModelResourceLocation(item, 0, MM.mrl(specFor(m[0], m[1])));
                } else {
                    PowerGrid.LOGGER.warn("no item model for {}", n);
                }
            }
        }
    }
}
