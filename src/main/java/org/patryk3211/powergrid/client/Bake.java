package org.patryk3211.powergrid.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.Pair;
import org.lwjgl.util.vector.Vector3f;

import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3d;
import java.util.*;
import java.util.function.Function;

/** quad building for {@link MM}: JSON elements (via vanilla FaceBakery, no bounds checks), Blockbench OBJ, transforms */
@SideOnly(Side.CLIENT)
final class Bake {
    private static final FaceBakery FACES = new FaceBakery();

    private Bake() {}

    static float[] vec(JsonArray a) { return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()}; }

    static void elements(JsonArray els, Map<String, String> tex, Function<ResourceLocation, TextureAtlasSprite> sprites, List<Pair<BakedQuad, EnumFacing>> out) {
        for (JsonElement je : els) {
            JsonObject e = je.getAsJsonObject();
            float[] from = vec(e.getAsJsonArray("from")), to = vec(e.getAsJsonArray("to"));
            BlockPartRotation rot = null;
            if (e.has("rotation")) {
                JsonObject r = e.getAsJsonObject("rotation");
                float angle = r.has("angle") ? r.get("angle").getAsFloat() : 0;
                if (angle != 0) {
                    float[] o = r.has("origin") ? vec(r.getAsJsonArray("origin")) : new float[]{8, 8, 8};
                    EnumFacing.Axis axis = EnumFacing.Axis.byName(r.get("axis").getAsString());
                    rot = new BlockPartRotation(new Vector3f(o[0] / 16F, o[1] / 16F, o[2] / 16F), axis, angle,
                            r.has("rescale") && r.get("rescale").getAsBoolean());
                }
            }
            boolean shade = !e.has("shade") || e.get("shade").getAsBoolean();
            if (!e.has("faces")) continue;
            for (Map.Entry<String, JsonElement> fe : e.getAsJsonObject("faces").entrySet()) {
                EnumFacing face = EnumFacing.byName(fe.getKey());
                if (face == null) continue;
                JsonObject f = fe.getValue().getAsJsonObject();
                float[] uv = f.has("uv") ? new float[]{f.getAsJsonArray("uv").get(0).getAsFloat(), f.getAsJsonArray("uv").get(1).getAsFloat(),
                        f.getAsJsonArray("uv").get(2).getAsFloat(), f.getAsJsonArray("uv").get(3).getAsFloat()} : defaultUv(face, from, to);
                int uvRot = f.has("rotation") ? f.get("rotation").getAsInt() : 0;
                String t = f.has("texture") ? f.get("texture").getAsString() : "#missing";
                if ("#missing".equals(t) && !tex.containsKey("missing")) continue;   // Blockbench "no texture" faces (upstream clutch, button, solar tile): leave out, not pink
                TextureAtlasSprite sprite = sprites.apply(new ResourceLocation(MM.texture(tex, t)));
                EnumFacing cull = f.has("cullface") ? EnumFacing.byName(f.get("cullface").getAsString()) : null;
                int tint = f.has("tintindex") ? f.get("tintindex").getAsInt() : -1;
                BlockPartFace bpf = new BlockPartFace(cull, tint, t, new BlockFaceUV(uv, uvRot));
                BakedQuad q = FACES.makeBakedQuad(new Vector3f(from[0], from[1], from[2]), new Vector3f(to[0], to[1], to[2]), bpf, sprite, face,
                        net.minecraft.client.renderer.block.model.ModelRotation.X0_Y0, rot, false, false);
                out.add(Pair.of(reshade(q, shade), cull));
            }
        }
    }

    static float[] defaultUv(EnumFacing f, float[] a, float[] b) {
        switch (f) {
            case DOWN: return new float[]{a[0], 16 - b[2], b[0], 16 - a[2]};
            case UP: return new float[]{a[0], a[2], b[0], b[2]};
            case NORTH: return new float[]{16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]};
            case SOUTH: return new float[]{a[0], 16 - b[1], b[0], 16 - a[1]};
            case WEST: return new float[]{a[2], 16 - b[1], b[2], 16 - a[1]};
            default: return new float[]{16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]};
        }
    }

    // ------------------------------------------------------------------ OBJ (Blockbench / Blender export: v, vt, f, usemtl)
    static void obj(String file, boolean flipV, Map<String, String> tex, Function<ResourceLocation, TextureAtlasSprite> sprites, List<Pair<BakedQuad, EnumFacing>> out) {
        ResourceLocation rl = new ResourceLocation(file);
        List<String> lines = null;
        if (!"powergrid".equals(rl.getNamespace()) && rl.getPath().startsWith("models/")) {   // our bundled 1.20 copy first
            ResourceLocation own = new ResourceLocation("powergrid", "models/_" + rl.getNamespace() + "/" + rl.getPath().substring(7));
            lines = MM.lines(own);
            if (lines != null) rl = own;
        }
        if (lines == null) lines = MM.lines(rl);
        if (lines == null) return;
        Map<String, String> mtl = new HashMap<>();
        List<float[]> v = new ArrayList<>(), vt = new ArrayList<>();
        String mat = null;
        for (String raw : lines) {
            String l = raw.trim();
            if (l.startsWith("mtllib ")) {
                String dir = rl.getPath().substring(0, rl.getPath().lastIndexOf('/') + 1);
                List<String> ml = MM.lines(new ResourceLocation(rl.getNamespace(), dir + l.substring(7).trim()));
                String cur = null;
                if (ml != null) for (String m : ml) {
                    m = m.trim();
                    if (m.startsWith("newmtl ")) cur = m.substring(7).trim();
                    else if (m.startsWith("map_Kd ") && cur != null) mtl.put(cur, m.substring(7).trim());
                }
            } else if (l.startsWith("v ")) { String[] s = l.split("\\s+"); v.add(new float[]{Float.parseFloat(s[1]), Float.parseFloat(s[2]), Float.parseFloat(s[3])}); }
            else if (l.startsWith("vt ")) { String[] s = l.split("\\s+"); vt.add(new float[]{Float.parseFloat(s[1]), Float.parseFloat(s[2])}); }
            else if (l.startsWith("usemtl ")) mat = l.substring(7).trim();
            else if (l.startsWith("f ")) {
                String[] s = l.split("\\s+");
                int n = s.length - 1;
                if (n < 3) continue;
                String t = mat == null ? "#0" : mtl.getOrDefault(mat, "#0");
                if ("none".equals(mat)) continue;
                TextureAtlasSprite sprite = sprites.apply(new ResourceLocation(MM.texture(tex, t)));
                float[][] pos = new float[4][], uvs = new float[4][];
                for (int k = 0; k < 4; k++) {
                    String[] ix = s[1 + Math.min(k, n - 1)].split("/");
                    pos[k] = v.get(Integer.parseInt(ix[0]) - 1);
                    float[] u = ix.length > 1 && !ix[1].isEmpty() ? vt.get(Integer.parseInt(ix[1]) - 1) : new float[]{0, 0};
                    uvs[k] = new float[]{u[0], flipV ? 1 - u[1] : u[1]};
                }
                out.add(Pair.of(quad(pos, uvs, sprite, true), null));
            }
        }
    }

    static BakedQuad quad(float[][] pos, float[][] uv, TextureAtlasSprite sprite, boolean shade) {
        int[] d = new int[28];
        Vector3d n = normal(pos);
        EnumFacing face = EnumFacing.getFacingFromVector((float) n.x, (float) n.y, (float) n.z);
        for (int k = 0; k < 4; k++) {
            d[k * 7] = Float.floatToRawIntBits(pos[k][0]);
            d[k * 7 + 1] = Float.floatToRawIntBits(pos[k][1]);
            d[k * 7 + 2] = Float.floatToRawIntBits(pos[k][2]);
            d[k * 7 + 3] = shade ? shadeColor(face) : -1;
            d[k * 7 + 4] = Float.floatToRawIntBits(sprite.getInterpolatedU(uv[k][0] * 16));
            d[k * 7 + 5] = Float.floatToRawIntBits(sprite.getInterpolatedV(uv[k][1] * 16));
            d[k * 7 + 6] = packNormal(n);
        }
        return new BakedQuad(d, -1, face, sprite, false, DefaultVertexFormats.ITEM);
    }

    // ------------------------------------------------------------------ transforms + shading
    static Vector3d normal(float[][] p) {
        Vector3d a = new Vector3d(p[2][0] - p[0][0], p[2][1] - p[0][1], p[2][2] - p[0][2]);
        Vector3d b = new Vector3d(p[3][0] - p[1][0], p[3][1] - p[1][1], p[3][2] - p[1][2]);
        Vector3d n = new Vector3d(); n.cross(a, b);
        if (n.lengthSquared() < 1e-12) {   // triangle (last vertex doubled)
            a.set(p[1][0] - p[0][0], p[1][1] - p[0][1], p[1][2] - p[0][2]);
            b.set(p[2][0] - p[0][0], p[2][1] - p[0][1], p[2][2] - p[0][2]);
            n.cross(a, b);
        }
        if (n.lengthSquared() > 1e-12) n.normalize(); else n.set(0, 1, 0);
        return n;
    }

    static int packNormal(Vector3d n) {
        return ((byte) Math.round(n.x * 127) & 0xFF) | (((byte) Math.round(n.y * 127) & 0xFF) << 8) | (((byte) Math.round(n.z * 127) & 0xFF) << 16);
    }

    static int shadeColor(EnumFacing f) {
        float s = f == EnumFacing.UP ? 1F : f == EnumFacing.DOWN ? 0.5F : f.getAxis() == EnumFacing.Axis.Z ? 0.8F : 0.6F;
        int c = Math.round(s * 255);
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    static float[][] positions(int[] d) {
        float[][] p = new float[4][3];
        for (int k = 0; k < 4; k++) for (int j = 0; j < 3; j++) p[k][j] = Float.intBitsToFloat(d[k * 7 + j]);
        return p;
    }

    /** FaceBakery output -> our own shading (by the quad's real normal, so it stays right after rotation) */
    static BakedQuad reshade(BakedQuad q, boolean shade) {
        int[] d = q.getVertexData().clone();
        Vector3d n = normal(positions(d));
        EnumFacing face = EnumFacing.getFacingFromVector((float) n.x, (float) n.y, (float) n.z);
        for (int k = 0; k < 4; k++) { d[k * 7 + 3] = shade ? shadeColor(face) : -1; d[k * 7 + 6] = packNormal(n); }
        return new BakedQuad(d, q.getTintIndex(), face, q.getSprite(), false, DefaultVertexFormats.ITEM);
    }

    static BakedQuad transform(BakedQuad q, Matrix4f m) {
        int[] d = q.getVertexData().clone();
        boolean shaded = d[3] != -1;
        for (int k = 0; k < 4; k++) {
            Point3f p = new Point3f(Float.intBitsToFloat(d[k * 7]), Float.intBitsToFloat(d[k * 7 + 1]), Float.intBitsToFloat(d[k * 7 + 2]));
            m.transform(p);
            d[k * 7] = Float.floatToRawIntBits(p.x); d[k * 7 + 1] = Float.floatToRawIntBits(p.y); d[k * 7 + 2] = Float.floatToRawIntBits(p.z);
        }
        Vector3d n = normal(positions(d));
        EnumFacing face = EnumFacing.getFacingFromVector((float) n.x, (float) n.y, (float) n.z);
        for (int k = 0; k < 4; k++) { d[k * 7 + 3] = shaded ? shadeColor(face) : -1; d[k * 7 + 6] = packNormal(n); }
        return new BakedQuad(d, q.getTintIndex(), face, q.getSprite(), false, DefaultVertexFormats.ITEM);
    }
}
