/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy).
 */
package org.patryk3211.powergrid.circuits.components;

import org.patryk3211.powergrid.circuits.client.CRender;
import com.google.common.collect.ImmutableCollection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import org.patryk3211.powergrid.utility.Mth;
import net.minecraft.item.EnumDyeColor;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.EnumProperty;
import org.patryk3211.powergrid.circuits.components.properties.IntProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;

public class LabelComponent extends Component implements IRenderedComponent, IGoggleLabel {
    public static final EnumProperty<EnumDyeColor> COLOR = new EnumProperty<EnumDyeColor>(PowerGrid.MOD_ID, "color", EnumDyeColor.class, EnumDyeColor.values(), EnumDyeColor.BLACK);
    public static final IntProperty SIZE = new IntProperty(PowerGrid.MOD_ID, "size", 3, 3, 5).hidden().cast();

    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 5;

    private final int[] SEGMENT_TINT = {255, 255, 235, 240, 245};

    public LabelComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(LABEL, SIZE, COLOR);
    }

    @Override
    public boolean rotate(@Nonnull PlacedComponent placed, boolean counterClockwise) {
        if (counterClockwise) {
            if (placed.get(SIZE) == MIN_SIZE) {
                placed.set(SIZE, MAX_SIZE);
            } else {
                placed.set(SIZE, placed.get(SIZE) - 1);
            }
        } else {
            if (placed.get(SIZE) == MAX_SIZE) {
                placed.set(SIZE, MIN_SIZE);
            } else {
                placed.set(SIZE, placed.get(SIZE) + 1);
            }
        }
        return true;
    }

    @Override
    public ComponentFootprint footprint(@Nullable PlacedComponent placed) {
        var footprint = super.footprint(placed);
        if (placed == null)
            return footprint;
        return new ComponentFootprint.Builder(placed.get(SIZE), 1).withOutline().build();
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
    
    }

    @Override
    public void render(CircuitBoardBlockEntity be, PlacedComponent placed, float partialTicks, org.patryk3211.powergrid.circuits.gui.GuiGraphics.PoseStack ms, Object bufferSource, int light, int overlay) {
        for (int i = 1; i < placed.get(SIZE); i++) {
            var tint = SEGMENT_TINT[i];
            var model = CRender.partial(CRender.LABEL);
            model.translate((1/16f) * (float) i, 0, 0).light(light).color(tint, tint, tint, 255);
            model.render();
        }

        ms.pushPose();
        // text lies flat on the label (upstream: centre, rotate X 90, uncenter, z = 1 - 1/512, scale 1/128)
        ms.translate(.5, .5, .5);
        net.minecraft.client.renderer.GlStateManager.rotate(90, 1, 0, 0);
        ms.translate(-.5, -.5, -.5);
        ms.translate(0, 0, 1f - (1/512f));
        ms.scale(1/128f, 1/128f, 1/128f);

        FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        int color = placed.get(COLOR).getColorValue();
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
        net.minecraft.client.renderer.GlStateManager.depthMask(false);
        fontRenderer.drawString(fontRenderer.trimStringToWidth(placed.get(LABEL), 8 * placed.get(SIZE)), 0, 0, color, false);
        net.minecraft.client.renderer.GlStateManager.depthMask(true);
        net.minecraft.client.renderer.GlStateManager.color(1, 1, 1, 1);

        ms.popPose();
    }


}
