/*
 * Create: Power Grid Legacy (1.12.2 port of Create: Power Grid by patryk3211, Apache License 2.0).
 */
package org.patryk3211.powergrid.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import nl.melonstudios.create.ponder.CreatePonderPlanBuilder;
import nl.melonstudios.ponder.PonderContainer;
import nl.melonstudios.ponder.event.RegisterPondersEvent;
import nl.melonstudios.ponder.plan.action.ActionAddEntity;
import nl.melonstudios.ponder.plan.action.ActionAddTooltip;
import nl.melonstudios.ponder.plan.action.ActionSetScene;
import nl.melonstudios.ponder.plan.action.ActionSetSubject;
import nl.melonstudios.ponder.scene.IPonderSceneProvider;
import nl.melonstudios.ponder.world.EnumEntityPonder;
import nl.melonstudios.ponder.world.WorldPonder;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.CurveParameters;
import org.patryk3211.powergrid.electricity.wire.WireType;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Ponder ("hold W") for Power Grid on Create Legacy+'s ponder system. Upstream's 73 storyboards (schematics + text) come
 * from assets/powergrid/ponders (made by tools/ponder_convert.py): each board shows its base plate, then the whole build
 * with the wires the upstream scene connects, the kinetic parts turning, and upstream's texts one after another at the
 * spots upstream points them to. Items with several boards play them in a row (Create Legacy+ keeps one ponder per item).
 */
@SideOnly(Side.CLIENT)
public final class PGPonder {
    PGPonder() {}

    public static void preInit() {
        RenderingRegistry.registerEntityRenderingHandler(WireEntity.class, WireRender::new);
        // /pgponder <item>: open an item's ponder without hovering + holding W (play-tests, command blocks)
        net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(new net.minecraft.command.CommandBase() {
            @Override public String getName() { return "pgponder"; }
            @Override public String getUsage(net.minecraft.command.ICommandSender s) { return "/pgponder <item>"; }
            @Override public int getRequiredPermissionLevel() { return 0; }
            @Override public boolean checkPermission(net.minecraft.server.MinecraftServer server, net.minecraft.command.ICommandSender sender) { return true; }
            @Override
            public void execute(net.minecraft.server.MinecraftServer server, net.minecraft.command.ICommandSender sender, String[] args) {
                Item it = args.length == 0 ? null : ForgeRegistries.ITEMS.getValue(new ResourceLocation(args[0].contains(":") ? args[0] : "powergrid:" + args[0]));
                if(it == null) return;
                pending = new net.minecraft.item.ItemStack(it);   // opened next tick: the chat screen closes itself after the command
            }
        });
    }

    private static net.minecraft.item.ItemStack pending;

    @SubscribeEvent
    public void clientTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent e) {
        if(e.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END && pending != null) {
            var stack = pending;
            pending = null;
            nl.melonstudios.ponder.scene.GuiPonder.open(stack);
        }
    }

    @SubscribeEvent
    public void register(RegisterPondersEvent event) {
        JsonArray index;
        try (InputStream in = PGPonder.class.getResourceAsStream("/assets/powergrid/ponders/index.json")) {
            index = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
        } catch(Exception e) {
            PowerGrid.LOGGER.error("Power Grid ponder index", e);
            return;
        }
        int n = 0;
        for(JsonElement el : index) {
            JsonObject entry = el.getAsJsonObject();
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(entry.get("item").getAsString()));
            if(item == null) continue;
            try {
                event.getRegistrar().register(item, build(event, entry));
                n++;
            } catch(Exception e) {
                PowerGrid.LOGGER.warn("Power Grid ponder for {} skipped: {}", item.getRegistryName(), e.toString());
            }
        }
        PowerGrid.LOGGER.info("Power Grid: {} ponder entries", n);
    }

    private static PonderContainer build(RegisterPondersEvent event, JsonObject entry) throws Exception {
        Map<String, IPonderSceneProvider> providers = new HashMap<>();
        String item = entry.get("item").getAsString().replace(':', '.');
        CreatePonderPlanBuilder b = new CreatePonderPlanBuilder(item);
        long[] time = {0};
        boolean first = true;
        for(JsonElement be : entry.getAsJsonArray("boards")) {
            JsonObject board = be.getAsJsonObject();
            String nbt = board.get("nbt").getAsString(), id = board.get("id").getAsString();
            JsonArray size = board.getAsJsonArray("size");
            int sx = size.get(0).getAsInt(), sz = size.get(2).getAsInt();
            Map<BlockPos, IBlockState> full = blocks(event.getRegistrar().getClassNBT("powergrid", nbt)), base = new HashMap<>();
            full.forEach((p, s) -> { if(p.getY() == 0) base.put(p, s); });
            providers.put(nbt + "_base", IPonderSceneProvider.of(base));
            providers.put(nbt, IPonderSceneProvider.of(full));
            if(first) {
                b.setInitialScene(nbt + "_base");
                b.addInitAction(new ActionSetSubject("powergrid.ponder." + id + ".header"));
                b.setInitialOffset(-sx / 2, -1, -sz / 2);
                first = false;
            } else {
                b.setScene(nbt + "_base");
                b.addAction(new ActionSetSubject("powergrid.ponder." + id + ".header"));
                b.setOffset(-sx / 2, -1, -sz / 2);
            }
            pause(b, time, 20);
            b.setScene(nbt);
            for(JsonElement we : board.getAsJsonArray("wires")) {
                JsonArray w = we.getAsJsonArray();
                BlockPos a = new BlockPos(w.get(0).getAsInt(), w.get(1).getAsInt(), w.get(2).getAsInt());
                BlockPos c = new BlockPos(w.get(4).getAsInt(), w.get(5).getAsInt(), w.get(6).getAsInt());
                int ta = w.get(3).getAsInt(), tc = w.get(7).getAsInt(), kind = w.get(8).getAsInt();
                b.addAction(new ActionAddEntity(EnumEntityPonder.NON_TICKING_RENDER_ONLY, world -> new WireEntity(world, a, ta, c, tc, kind)));
            }
            float speed = board.has("speed") && !board.get("speed").isJsonNull() ? board.get("speed").getAsFloat() : 32;
            b.setSpeedEnMasse(speed, te -> true);
            pause(b, time, 15);
            JsonArray texts = board.getAsJsonArray("texts");
            for(int i = 0; i < texts.size(); i++) {
                float x = sx / 2f, y = 2.5f, z = sz / 2f;
                if(!texts.get(i).isJsonNull()) {
                    JsonArray t = texts.get(i).getAsJsonArray();
                    x = t.get(0).getAsFloat(); y = t.get(1).getAsFloat(); z = t.get(2).getAsFloat();
                }
                b.addAction(new ActionAddTooltip(x, y, z, time[0] + 90, "powergrid.ponder." + id + ".text_" + (i + 1)));
                pause(b, time, 100);
            }
            pause(b, time, 20);
        }
        PonderContainer container = new PonderContainer(b.build());
        providers.forEach(container::addSceneProvider);
        return container;
    }

    private static void pause(CreatePonderPlanBuilder b, long[] time, int ticks) {
        b.pause(ticks);
        time[0] += ticks;
    }

    /** the schematic's blocks; a block with a tile entity the ponder cannot create is left out */
    private static Map<BlockPos, IBlockState> blocks(NBTTagCompound nbt) {
        Map<BlockPos, IBlockState> map = new HashMap<>();
        new nl.melonstudios.ponder.scene.PonderScene(nbt).blocks.forEach((p, s) -> {
            if(s.getBlock().hasTileEntity(s) && !(s.getBlock() instanceof ITileEntityProvider)) return;
            map.put(p, s);
        });
        return map;
    }

    // ------------------------------------------------------------------ wires in the ponder world
    /** a hanging wire between two terminals of the ponder world (render only) */
    public static class WireEntity extends Entity {
        final BlockPos a, b;
        final int ta, tb, kind;

        public WireEntity(World world, BlockPos a, int ta, BlockPos b, int tb, int kind) {
            super(world);
            this.a = a; this.b = b; this.ta = ta; this.tb = tb; this.kind = kind;
            setPosition(a.getX() + .5, a.getY() + .5, a.getZ() + .5);
        }

        @Override protected void entityInit() {}
        @Override protected void readEntityFromNBT(NBTTagCompound c) {}
        @Override protected void writeEntityToNBT(NBTTagCompound c) {}

        Vec3d terminal(BlockPos p, int t) {
            IBlockState s = world.getBlockState(p);
            if(s.getBlock() instanceof IElectric e) {
                try {
                    var term = e.terminal(s.getActualState(world, p), t);
                    if(term != null) {
                        var o = term.getOrigin();
                        return new Vec3d(p.getX() + o.x, p.getY() + o.y, p.getZ() + o.z);
                    }
                } catch(Exception ignored) { }
            }
            return new Vec3d(p.getX() + .5, p.getY() + .5, p.getZ() + .5);
        }
    }

    static class WireRender extends Render<WireEntity> {
        WireRender(RenderManager m) { super(m); }

        @Override
        public boolean shouldRender(WireEntity e, net.minecraft.client.renderer.culling.ICamera cam, double x, double y, double z) { return true; }

        @Override
        public void doRender(WireEntity e, double x, double y, double z, float yaw, float pt) {
            WireType type = WireType.get(e.kind == 0 ? "wire" : e.kind == 1 ? "cord" : "string_light_cord");
            Vec3d t1 = e.terminal(e.a, e.ta), t2 = e.terminal(e.b, e.tb);
            if(t1.squareDistanceTo(t2) < 1e-4) return;
            var curve = new CurveParameters(t1, t2, type.horizontalCoefficient, type.verticalCoefficient, type.wireThickness);
            // the ponder renders entities in ponder-world coordinates: x/y/z = the entity position
            Vec3d origin = new Vec3d((t1.x + t2.x) * .5 - e.posX + x, t1.y - e.posY + y, (t1.z + t2.z) * .5 - e.posZ + z);
            GlStateManager.disableCull();
            bindTexture(WireRenderer.tex(type));
            WireRenderer.drawCurve(e.world, origin, curve, 0xFFFFFF, 0.5f, false, 0);
            if(e.kind == 2 && e.ta == 0)
                WireRenderer.drawBulbs(e.world, origin, curve, Math.max(1, (int) Math.round(t1.distanceTo(t2) * 0.5)), null, 1f);
            GlStateManager.enableCull();
        }

        @Override
        protected ResourceLocation getEntityTexture(WireEntity e) { return null; }
    }
}
