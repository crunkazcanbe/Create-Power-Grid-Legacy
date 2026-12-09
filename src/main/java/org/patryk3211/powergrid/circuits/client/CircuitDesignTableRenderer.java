/*
 * Copyright 2025 patryk3211 - Apache License 2.0 (see NOTICE). Modified 2026 for Minecraft 1.12.2.
 */
package org.patryk3211.powergrid.circuits.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.editor.CircuitDesignTableBlock;
import org.patryk3211.powergrid.circuits.editor.CircuitDesignTableBlockEntity;
import org.patryk3211.powergrid.client.PGRender;
import org.patryk3211.powergrid.utility.Mth;

/** the table top glows with the power it gets (upstream CircuitDesignTableRenderer) */
@SideOnly(Side.CLIENT)
public class CircuitDesignTableRenderer extends TileEntitySpecialRenderer<CircuitDesignTableBlockEntity> {
    public static final String GLOW = PGRender.partial("circuit_table_glow", "powergrid:block/circuit_design_table_glow");

    @Override
    public void render(CircuitDesignTableBlockEntity be, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        var state = be.getWorld().getBlockState(be.getPos());
        if(!(state.getBlock() instanceof CircuitDesignTableBlock))
            return;
        float power = Mth.clamp((be.power() - 15) / 15, 0, 1);
        int a = (int) (power * 192);
        if(a <= 0)
            return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        CRender.partial(GLOW)
                .center()
                .rotateYDegrees(state.getValue(CircuitDesignTableBlock.HORIZONTAL_FACING).getAxis() == EnumFacing.Axis.X ? 90 : 0)
                .uncenter()
                .disableDiffuse()
                .color(a, a, a, 255)
                .light(0xF000F0)
                .additive()
                .render();
        GlStateManager.popMatrix();
    }
}
