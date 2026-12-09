package org.patryk3211.powergrid.collections;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.patryk3211.powergrid.PowerGrid;

import java.util.ArrayList;
import java.util.List;

/** Power Grid sounds (upstream ModdedSoundEvents; the 1.12 sounds.json maps the "playExisting" ones to vanilla events). */
public final class ModdedSoundEvents {
    private ModdedSoundEvents() {}
    public static final List<SoundEntry> ALL = new ArrayList<>();

    public static final SoundEntry LV_SWITCH_CLICK = e("lv_switch_click", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry MV_SWITCH_CLICK = e("mv_switch_click", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry HV_SWITCH_CONNECT = e("hv_switch_connect", .5f, .75f, SoundCategory.BLOCKS);
    public static final SoundEntry HV_SWITCH_DISCONNECT = e("hv_switch_disconnect", .5f, .75f, SoundCategory.BLOCKS);
    public static final SoundEntry CONTACTOR_ON = e("contactor_on", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry CONTACTOR_OFF = e("contactor_off", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry BREAKER_ON = e("breaker_on", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry BREAKER_OFF = e("breaker_off", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry WIRE_CUT = e("wire_cut", .75f, 1.25f, SoundCategory.BLOCKS);
    public static final SoundEntry MAGNETIZING = e("magnetizing", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry ELECTROZAPPER_SHOOT = e("electrozapper_shoot", 1, 1, SoundCategory.PLAYERS);
    public static final SoundEntry UI_CLICK = e("ui.click", 1, 1, SoundCategory.MASTER);
    public static final SoundEntry UI_COMPONENT_ROTATE = e("ui.component_rotate", .75f, .75f, SoundCategory.MASTER);
    public static final SoundEntry UI_PLACE_TRACE = e("ui.place_trace", .75f, 1.75f, SoundCategory.MASTER);
    public static final SoundEntry UI_DELETE_AREA = e("ui.delete_area", .5f, 1, SoundCategory.MASTER);
    public static final SoundEntry UI_PLACE_COMPONENT = e("ui.place_component", .5f, 1, SoundCategory.MASTER);
    public static final SoundEntry UI_FAIL = e("ui.action.fail", 1, .5f, SoundCategory.MASTER);
    public static final SoundEntry UI_SELECT_COMPONENT = e("ui.select_component", 1, 1, SoundCategory.MASTER);
    public static final SoundEntry RELAY_CLICK = e("relay_click", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry COMPONENT_EXPLODE = e("component_explode", .25f, 2, SoundCategory.BLOCKS);
    public static final SoundEntry FUSE_POPS = e("fuse_pops", .5f, 1.6f, SoundCategory.BLOCKS);
    public static final SoundEntry THYRATRON_FIRE = e("thyratron_fire", .35f, 1.85f, SoundCategory.BLOCKS);
    public static final SoundEntry MICROSWITCH_ON = e("uswitch_on", 1, 2, SoundCategory.BLOCKS);
    public static final SoundEntry MICROSWITCH_OFF = e("uswitch_off", 1, 2, SoundCategory.BLOCKS);
    public static final SoundEntry MICROBUTTON_ON = e("ubutton_on", .75f, 2, SoundCategory.BLOCKS);
    public static final SoundEntry MICROBUTTON_OFF = e("ubutton_off", .75f, 2, SoundCategory.BLOCKS);
    public static final SoundEntry TRANSFORMER_HUM = e("transformer", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry THYRATRON_HUM = e("thyratron_hum", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry SPARK = e("spark", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry GENERATOR = e("generator", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry ALARM_BELL = e("alarm_bell", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry ALARM_BELL_END = e("alarm_bell_end", 1, 1, SoundCategory.BLOCKS);
    public static final SoundEntry FUSE_INSTALL = e("fuse_install", .8f, .7f, SoundCategory.BLOCKS);
    public static final SoundEntry WIRE_BURNED = e("wire_burned", .2f, 2, SoundCategory.NEUTRAL);
    public static final SoundEntry BOOSTING = e("boosting", 1, 1, SoundCategory.BLOCKS);

    private static SoundEntry e(String id, float v, float p, SoundCategory c) {
        SoundEntry s = new SoundEntry(id, v, p, c);
        ALL.add(s);
        return s;
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> e) {
        for (SoundEntry s : ALL) e.getRegistry().register(s.event);
    }

    public static final class SoundEntry {
        public final String id;
        public final SoundEvent event;
        public final float volume, pitch;
        public final SoundCategory category;

        SoundEntry(String id, float v, float p, SoundCategory c) {
            this.id = id; this.volume = v; this.pitch = p; this.category = c;
            ResourceLocation rl = new ResourceLocation(PowerGrid.MOD_ID, id);
            this.event = new SoundEvent(rl).setRegistryName(rl);
        }

        public SoundEvent getMainEvent() { return event; }

        /** server: heard by everyone near (null player) */
        public void playOnServer(World world, BlockPos pos) { playOnServer(world, pos, 1, 1); }
        public void playOnServer(World world, BlockPos pos, float v, float p) {
            world.playSound(null, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, event, category, volume * v, pitch * p);
        }
        public void playAt(World world, Vec3d pos, float v, float p, boolean fade) {
            world.playSound(null, pos.x, pos.y, pos.z, event, category, volume * v, pitch * p);
        }
        public void playAt(World world, BlockPos pos, float v, float p, boolean fade) {
            playOnServer(world, pos, v, p);
        }
        public void playFrom(Entity entity) { playFrom(entity, 1, 1); }
        public void playFrom(Entity entity, float v, float p) {
            entity.world.playSound(null, entity.posX, entity.posY, entity.posZ, event, category, volume * v, pitch * p);
        }
        /** client-only local sound (UI) */
        public void playClient(World world, BlockPos pos, float v, float p) {
            world.playSound(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, event, category, volume * v, pitch * p, false);
        }
    }
}
