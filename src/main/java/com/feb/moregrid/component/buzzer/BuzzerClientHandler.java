/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 */
package com.feb.moregrid.component.buzzer;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

@SideOnly(Side.CLIENT)
public class BuzzerClientHandler {
    private static final Map<PlacedComponent, BuzzerSound> SOUNDS = Collections.synchronizedMap(new WeakHashMap<>());

    public static void tickSound(PlacedComponent placed) {
        float vol = placed.get(BuzzerComponent.LEVEL);
        BuzzerSound playing = SOUNDS.get(placed);
        if (vol > 0 && (playing == null || playing.isDonePlaying())) {
            BuzzerSound sound = new BuzzerSound(placed);
            Minecraft.getMinecraft().getSoundHandler().playSound(sound);
            SOUNDS.put(placed, sound);
        }
    }
}
