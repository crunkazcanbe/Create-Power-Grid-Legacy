/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 */
package com.feb.moregrid.component.rotary;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.client.CRender;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.client.PGRender;

@SideOnly(Side.CLIENT)
public class RotarySwitchClientHandler {
    private static final float PIVOT = 1.5F / 16.0F;

    private static final String KNOB = PGRender.partial("moregrid/component/rotary_switch_knob", "moregrid:component/rotary_switch_knob");

    public static void init() {
    }

    public static void openScreen(CircuitBoardBlockEntity be, PlacedComponent placed) {
        Minecraft.getMinecraft().displayGuiScreen(new RotarySwitchScreen(be, placed));
    }

    public static void renderKnob(float angle, int light) {
        CRender.partial(KNOB)
                .translate(PIVOT, 0.0F, PIVOT)
                .rotateYDegrees(angle)
                .translate(-PIVOT, 0.0F, -PIVOT)
                .light(light)
                .render();
    }
}
