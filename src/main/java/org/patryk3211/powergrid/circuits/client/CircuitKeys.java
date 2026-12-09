package org.patryk3211.powergrid.circuits.client;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/** circuit editor keys (upstream ModdedKeys, category "Power Grid - Circuit Editor", same defaults) */
@SideOnly(Side.CLIENT)
public final class CircuitKeys {
    private CircuitKeys() {}
    private static final String CAT = "Power Grid - Circuit Editor";
    public static final KeyBinding ROTATE_COMPONENT = new KeyBinding("powergrid.keyinfo.rotate_component", Keyboard.KEY_R, CAT);
    public static final KeyBinding PLACE_TRACE = new KeyBinding("powergrid.keyinfo.place_trace", Keyboard.KEY_T, CAT);
    public static final KeyBinding DELETE_AREA = new KeyBinding("powergrid.keyinfo.delete_area", Keyboard.KEY_D, CAT);
    public static final KeyBinding PICK_COMPONENT = new KeyBinding("powergrid.keyinfo.pick_component", Keyboard.KEY_S, CAT);
    public static final KeyBinding SWITCH_LAYER = new KeyBinding("powergrid.keyinfo.switch_layer", Keyboard.KEY_X, CAT);

    public static void register() {
        for (KeyBinding k : new KeyBinding[]{ROTATE_COMPONENT, PLACE_TRACE, DELETE_AREA, PICK_COMPONENT, SWITCH_LAYER})
            ClientRegistry.registerKeyBinding(k);
    }

    public static String bound(KeyBinding k) { return k.getDisplayName().toUpperCase(); }
}
