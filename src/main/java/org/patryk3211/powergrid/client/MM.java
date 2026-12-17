package org.patryk3211.powergrid.client;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ICustomModelLoader;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.PerspectiveMapWrapper;
import net.minecraftforge.common.model.IModelState;
import net.minecraftforge.common.model.TRSRTransformation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.Pair;
import org.lwjgl.util.vector.Vector3f;

import javax.annotation.Nullable;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;

/**
 * "Modern model" baker: reads Power Grid / Create 1.20 block models (JSON elements and Blockbench OBJ) as they are
 * and bakes them for 1.12 - no -16..32 bounds limit, any element rotation angle, parents, texture variables.
 * A model is asked for as {@code new ModelResourceLocation("powergrid:mm", key)}; the key names a {@link Spec}
 * (one or more parts, each a model id + texture overrides + rotation/offset).
 */
@SideOnly(Side.CLIENT)
public final class MM implements ICustomModelLoader {
    public static final MM INSTANCE = new MM();
    private static final Map<String, Spec> SPECS = new HashMap<>();
    private static final Map<String, JsonObject> JSON = new HashMap<>();
    private static IResourceManager resources;

    private MM() {}

    // ------------------------------------------------------------------ specs
    public static final class Part {
        final ResourceLocation model; final Map<String, String> tex = new HashMap<>();
        float rx, ry, rz; float tx, ty, tz; float scale = 1;
        Part(ResourceLocation m) { this.model = m; }
    }

    public static final class Spec {
        final List<Part> parts = new ArrayList<>();
        float guiScale = 1; boolean flatItem;
        Part last() { return this.parts.get(this.parts.size() - 1); }
        public Spec part(String model) { this.parts.add(new Part(new ResourceLocation(model))); return this; }
        /** rotation in degrees about the block centre, applied x then y (blockstate style) */
        public Spec rot(float x, float y) { this.last().rx = x; this.last().ry = y; return this; }
        public Spec rotZ(float z) { this.last().rz = z; return this; }
        /** offset in pixels (1/16 block), applied before rotation */
        public Spec move(float x, float y, float z) { Part p = this.last(); p.tx = x; p.ty = y; p.tz = z; return this; }
        public Spec scale(float s) { this.last().scale = s; return this; }
        public Spec tex(String var, String tex) { this.last().tex.put(var, tex); return this; }
        public Spec gui(float s) { this.guiScale = s; return this; }
    }

    public static Spec spec(String key) { Spec s = new Spec(); SPECS.put(key, s); return s; }
    public static boolean has(String key) { return SPECS.containsKey(key); }
    public static java.util.Set<String> keys() { return new java.util.HashSet<>(SPECS.keySet()); }
    public static ModelResourceLocation mrl(String key) { return new ModelResourceLocation("powergrid:mm", key); }

    /** the baked model of a spec (for TESRs); null before models are baked */
    @Nullable
    public static IBakedModel get(String key) {
        IBakedModel m = Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getModelManager().getModel(mrl(key));
        return m == Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getModelManager().getMissingModel() ? null : m;
    }

    // ------------------------------------------------------------------ loader
    @Override
    public void onResourceManagerReload(IResourceManager rm) { resources = rm; JSON.clear(); FIT = null; }

    @Override
    public boolean accepts(ResourceLocation rl) {
        return rl instanceof ModelResourceLocation && "powergrid".equals(rl.getNamespace()) && "mm".equals(rl.getPath());
    }

    @Override
    public IModel loadModel(ResourceLocation rl) {
        Spec s = SPECS.get(((ModelResourceLocation) rl).getVariant());
        if (s == null) throw new IllegalStateException("no powergrid model spec " + rl);
        return new Unbaked(s, ((ModelResourceLocation) rl).getVariant());
    }

    // ------------------------------------------------------------------ json
    @Nullable
    static JsonObject json(ResourceLocation id) {
        String key = id.toString();
        if (JSON.containsKey(key)) return JSON.get(key);
        JsonObject o = null;
        List<ResourceLocation> tries = new ArrayList<>();
        if (!"powergrid".equals(id.getNamespace()))   // bundled 1.20 copies of other mods' models (Create)
            tries.add(new ResourceLocation("powergrid", "models/_" + id.getNamespace() + "/" + id.getPath() + ".json"));
        tries.add(new ResourceLocation(id.getNamespace(), "models/" + id.getPath() + ".json"));
        for (ResourceLocation t : tries) {
            try (IResource r = resources.getResource(t); InputStream in = r.getInputStream()) {
                o = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                break;
            } catch (Exception ignored) {}
        }
        JSON.put(key, o);
        return o;
    }

    @Nullable
    static List<String> lines(ResourceLocation file) {
        try (IResource r = resources.getResource(file); InputStream in = r.getInputStream()) {
            List<String> out = new ArrayList<>();
            java.io.BufferedReader br = new java.io.BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String l; (l = br.readLine()) != null; ) out.add(l);
            return out;
        } catch (Exception e) { return null; }
    }

    static ResourceLocation rl(String s) { return new ResourceLocation(s.contains(":") ? s : "minecraft:" + s); }

    /** a resolved model: texture variables (child wins) + the first elements / obj found up the parent chain */
    static final class Resolved {
        final Map<String, String> tex = new HashMap<>();
        JsonArray elements; String obj; boolean flipV; boolean ao = true;
    }

    static Resolved resolve(ResourceLocation id) {
        Resolved r = new Resolved();
        int guard = 0;
        boolean aoSet = false;
        for (JsonObject o = json(id); o != null && guard++ < 16; ) {
            if (o.has("textures")) for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("textures").entrySet())
                r.tex.putIfAbsent(e.getKey(), e.getValue().getAsString());
            if (r.elements == null && r.obj == null) {
                if (o.has("elements")) r.elements = o.getAsJsonArray("elements");
                else if (o.has("model") && o.get("model").getAsString().endsWith(".obj")) {
                    r.obj = o.get("model").getAsString();
                    r.flipV = o.has("flip_v") && o.get("flip_v").getAsBoolean();
                }
            }
            if (!aoSet && o.has("ambientocclusion")) { r.ao = o.get("ambientocclusion").getAsBoolean(); aoSet = true; }
            if (!o.has("parent")) break;
            o = json(rl(o.get("parent").getAsString()));
        }
        return r;
    }

    /** follow #var references; map 1.20 vanilla texture names to 1.12 ones */
    static String texture(Map<String, String> tex, String ref) {
        for (int i = 0; i < 8 && ref != null && ref.startsWith("#"); i++) ref = tex.get(ref.substring(1));
        if (ref == null) return "minecraft:missingno";
        return Remap.texture(ref.contains(":") ? ref : "minecraft:" + ref);
    }

    // ------------------------------------------------------------------ unbaked
    static final class Unbaked implements IModel {
        final Spec spec;
        final String key;
        Unbaked(Spec s, String key) { this.spec = s; this.key = key; }

        private Map<String, String> texOf(Part p, Resolved r) {
            Map<String, String> t = new HashMap<>(r.tex);
            t.putAll(p.tex);
            return t;
        }

        @Override
        public Collection<ResourceLocation> getTextures() {
            Set<ResourceLocation> out = new HashSet<>();
            for (Part p : this.spec.parts) {
                Resolved r = resolve(p.model);
                Map<String, String> t = this.texOf(p, r);
                for (String k : t.keySet()) out.add(new ResourceLocation(texture(t, "#" + k)));
            }
            return out;
        }

        @Override
        public IBakedModel bake(IModelState state, VertexFormat format, Function<ResourceLocation, TextureAtlasSprite> sprites) {
            Map<EnumFacing, List<BakedQuad>> faces = new EnumMap<>(EnumFacing.class);
            for (EnumFacing f : EnumFacing.VALUES) faces.put(f, new ArrayList<>());
            List<BakedQuad> general = new ArrayList<>();
            TextureAtlasSprite particle = null;
            boolean ao = true;
            for (Part p : this.spec.parts) {
                Resolved r = resolve(p.model);
                Map<String, String> t = this.texOf(p, r);
                if (!r.ao) ao = false;
                if (particle == null && t.containsKey("particle")) particle = sprites.apply(new ResourceLocation(texture(t, "#particle")));
                Matrix4f m = partMatrix(p);
                boolean plain = p.rx == 0 && p.ry == 0 && p.rz == 0 && p.tx == 0 && p.ty == 0 && p.tz == 0 && p.scale == 1;
                List<Pair<BakedQuad, EnumFacing>> quads = new ArrayList<>();
                if (r.elements != null) Bake.elements(r.elements, t, sprites, quads);
                else if (r.obj != null) Bake.obj(r.obj, r.flipV, t, sprites, quads);
                for (Pair<BakedQuad, EnumFacing> q : quads) {
                    BakedQuad b = plain ? q.getLeft() : Bake.transform(q.getLeft(), m);
                    EnumFacing cull = q.getRight();
                    if (cull != null && plain) faces.get(cull).add(b); else general.add(b);
                    if (particle == null) particle = b.getSprite();
                }
            }
            if (particle == null) particle = sprites.apply(new ResourceLocation("minecraft:missingno"));
            Baked out = new Baked(general, faces, particle, ao, this.spec.guiScale);
            out.transforms = finish(out.transforms, this.spec.parts.isEmpty() ? null : displayOf(this.spec.parts.get(0).model), this.key);
            return out;
        }

        @Override
        public IModelState getDefaultState() { return TRSRTransformation.identity(); }
    }

    static Matrix4f partMatrix(Part p) {
        Matrix4f m = new Matrix4f(); m.setIdentity();
        Matrix4f t = new Matrix4f();
        // about the block centre: T(c) * Ry * Rx * Rz * S * T(-c + offset)
        t.setIdentity(); t.setTranslation(new javax.vecmath.Vector3f(0.5F, 0.5F, 0.5F)); m.mul(t);
        if (p.ry != 0) { t.setIdentity(); t.rotY((float) Math.toRadians(-p.ry)); m.mul(t); }
        if (p.rx != 0) { t.setIdentity(); t.rotX((float) Math.toRadians(-p.rx)); m.mul(t); }
        if (p.rz != 0) { t.setIdentity(); t.rotZ((float) Math.toRadians(-p.rz)); m.mul(t); }
        if (p.scale != 1) { t.setIdentity(); t.setScale(p.scale); m.mul(t); }
        t.setIdentity(); t.setTranslation(new javax.vecmath.Vector3f(-0.5F + p.tx / 16F, -0.5F + p.ty / 16F, -0.5F + p.tz / 16F)); m.mul(t);
        return m;
    }


    // ------------------------------------------------------------------ item icon fit (bcicons slot check, 12-10)
    /** models/mm_gui.json: spec key -> [k, dx, dy]: the GUI transform is scaled by k about the slot centre and moved
     *  dx/dy px (y up), so the icon sits inside its 16x16 slot (measured with the bcicons slot check) */
    private static Map<String, float[]> FIT;

    @Nullable
    static float[] fit(String key) {
        if (FIT == null) {
            FIT = new HashMap<>();
            try (IResource r = resources.getResource(new ResourceLocation("powergrid", "models/mm_gui.json")); InputStream in = r.getInputStream()) {
                for (Map.Entry<String, JsonElement> e : new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                    JsonArray a = e.getValue().getAsJsonArray();
                    FIT.put(e.getKey(), new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()});
                }
            } catch (Exception ignored) {}
        }
        return key == null ? null : FIT.get(key);
    }

    /** the spec's item transforms: base, then (if honoured) the original model json's "display" per type, then the slot fit */
    static ImmutableMap<ItemCameraTransforms.TransformType, TRSRTransformation> finish(ImmutableMap<ItemCameraTransforms.TransformType, TRSRTransformation> base,
                                                                                      @Nullable JsonObject disp, @Nullable String key) {
        Map<ItemCameraTransforms.TransformType, TRSRTransformation> m = new EnumMap<>(ItemCameraTransforms.TransformType.class);
        m.putAll(base);
        if (disp != null) {
            String[][] names = {{"thirdperson_righthand", "THIRD_PERSON_RIGHT_HAND"}, {"thirdperson_lefthand", "THIRD_PERSON_LEFT_HAND"},
                    {"firstperson_righthand", "FIRST_PERSON_RIGHT_HAND"}, {"firstperson_lefthand", "FIRST_PERSON_LEFT_HAND"},
                    {"head", "HEAD"}, {"gui", "GUI"}, {"ground", "GROUND"}, {"fixed", "FIXED"}};
            for (String[] n : names) {
                String k = disp.has(n[0]) ? n[0] : n[0].endsWith("lefthand") && disp.has(n[0].replace("left", "right")) ? n[0].replace("left", "right") : null;
                if (k == null) continue;
                JsonObject t = disp.getAsJsonObject(k);
                float[] r = vec3(t, "rotation", 0), tr = vec3(t, "translation", 0), sc = vec3(t, "scale", 1);
                m.put(ItemCameraTransforms.TransformType.valueOf(n[1]), TRSRTransformation.blockCenterToCorner(TRSRTransformation.from(new ItemTransformVec3f(
                        new org.lwjgl.util.vector.Vector3f(r[0], r[1], r[2]), new org.lwjgl.util.vector.Vector3f(tr[0] / 16F, tr[1] / 16F, tr[2] / 16F),
                        new org.lwjgl.util.vector.Vector3f(sc[0], sc[1], sc[2])))));
            }
        }
        float[] f = fit(key);
        if (f != null) {
            Matrix4f a = new Matrix4f(); a.setIdentity(); a.setScale(f[0]); a.setTranslation(new javax.vecmath.Vector3f(f[1] / 16F, f[2] / 16F, 0));
            TRSRTransformation g = m.getOrDefault(ItemCameraTransforms.TransformType.GUI, TRSRTransformation.identity());
            m.put(ItemCameraTransforms.TransformType.GUI, TRSRTransformation.blockCenterToCorner(new TRSRTransformation(a).compose(TRSRTransformation.blockCornerToCenter(g))));
        }
        return ImmutableMap.copyOf(m);
    }

    /** the first "display" block up a model's parent chain */
    @Nullable
    static JsonObject displayOf(ResourceLocation id) {
        for (int guard = 0; id != null && !"minecraft".equals(id.getNamespace()) && guard < 16; guard++) {   // the mod's own jsons only
            JsonObject o = json(id);
            if (o == null) return null;
            if (o.has("display")) return o.getAsJsonObject("display");
            id = o.has("parent") ? rl(o.get("parent").getAsString()) : null;
        }
        return null;
    }

    static float[] vec3(JsonObject o, String k, float def) {
        if (!o.has(k)) return new float[]{def, def, def};
        JsonArray a = o.getAsJsonArray(k);
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    // ------------------------------------------------------------------ baked
    static final class Baked implements IBakedModel {
        final List<BakedQuad> general; final Map<EnumFacing, List<BakedQuad>> faces; final TextureAtlasSprite particle; final boolean ao;
        ImmutableMap<ItemCameraTransforms.TransformType, TRSRTransformation> transforms;

        Baked(List<BakedQuad> g, Map<EnumFacing, List<BakedQuad>> f, TextureAtlasSprite p, boolean ao, float gui) {
            this.general = g; this.faces = f; this.particle = p; this.ao = ao;
            this.transforms = blockTransforms(gui);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
            return side == null ? this.general : this.faces.get(side);
        }

        @Override public boolean isAmbientOcclusion() { return this.ao; }
        @Override public boolean isGui3d() { return true; }
        @Override public boolean isBuiltInRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleTexture() { return this.particle; }
        @Override public ItemOverrideList getOverrides() { return ItemOverrideList.NONE; }

        @Override
        public Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
            return PerspectiveMapWrapper.handlePerspective(this, this.transforms, type);
        }
    }

    static ImmutableMap<ItemCameraTransforms.TransformType, TRSRTransformation> blockTransforms(float gui) {
        ImmutableMap.Builder<ItemCameraTransforms.TransformType, TRSRTransformation> b = ImmutableMap.builder();
        b.put(ItemCameraTransforms.TransformType.GUI, tr(30, 225, 0, 0, 0, 0, 0.625F * gui));
        b.put(ItemCameraTransforms.TransformType.GROUND, tr(0, 0, 0, 0, 3, 0, 0.25F * gui));
        b.put(ItemCameraTransforms.TransformType.FIXED, tr(0, 0, 0, 0, 0, 0, 0.5F * gui));
        b.put(ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, tr(75, 45, 0, 0, 2.5F, 0, 0.375F * gui));
        b.put(ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND, tr(75, 45, 0, 0, 2.5F, 0, 0.375F * gui));
        b.put(ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND, tr(0, 45, 0, 0, 0, 0, 0.4F * gui));
        b.put(ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND, tr(0, 225, 0, 0, 0, 0, 0.4F * gui));
        return b.build();
    }

    static TRSRTransformation tr(float rx, float ry, float rz, float x, float y, float z, float s) {
        return TRSRTransformation.blockCenterToCorner(TRSRTransformation.from(new ItemTransformVec3f(
                new org.lwjgl.util.vector.Vector3f(rx, ry, rz), new org.lwjgl.util.vector.Vector3f(x / 16F, y / 16F, z / 16F),
                new org.lwjgl.util.vector.Vector3f(s, s, s))));
    }

    static Point3f p(float x, float y, float z) { return new Point3f(x, y, z); }
}
