package org.patryk3211.powergrid.client.groups;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.patryk3211.powergrid.base.BlockEntityBehaviour;
import org.patryk3211.powergrid.client.meters.*;
import org.patryk3211.powergrid.collections.PGRegistry;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.crt.CRTBlockEntity;
import org.patryk3211.powergrid.electricity.gauge.*;
import org.patryk3211.powergrid.electricity.info.ElectricTooltips;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.customdisplay.CustomDisplayBehaviour;
import org.patryk3211.powergrid.electricity.modulardisplay.ModularDisplayBlockEntity;
import org.patryk3211.powergrid.electricity.wire.CurveParameters;
import org.patryk3211.powergrid.equipment.MultimeterItem;
import org.patryk3211.powergrid.equipment.thermometer.ThermometerBlockEntity;
import org.patryk3211.powergrid.kinetics.plotter.PlotterBlockEntity;
import org.patryk3211.powergrid.network.PGGui;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.NumberFormats;
import org.patryk3211.powergrid.utility.Unit;

/** client side of the Meters group: TESRs, partial models, screens, electrical tooltips, multimeter / thermometer HUD + probes */
@SideOnly(Side.CLIENT)
public final class MetersClient {
    private MetersClient() {}

    public static void preInit() {
        // load the renderer classes so their partial models are registered before model baking
        String[] parts = {MeterRenderers.GAUGE_DIAL, CRTRenderer.CRT_BACKGROUND, PlotterRenderer.POINTER};
        MinecraftForge.EVENT_BUS.register(new Events());
    }

    public static void init() {
        ClientRegistry.bindTileEntitySpecialRenderer(VoltageGaugeBlockEntity.class, new MeterRenderers.Gauge());
        ClientRegistry.bindTileEntitySpecialRenderer(CurrentGaugeBlockEntity.class, new MeterRenderers.Gauge());
        ClientRegistry.bindTileEntitySpecialRenderer(PowerGaugeBlockEntity.class, new MeterRenderers.Gauge());
        ClientRegistry.bindTileEntitySpecialRenderer(EnergyMeterBlockEntity.class, new MeterRenderers.EnergyMeter());
        ClientRegistry.bindTileEntitySpecialRenderer(ThermometerBlockEntity.class, new MeterRenderers.Thermometer());
        ClientRegistry.bindTileEntitySpecialRenderer(CRTBlockEntity.class, new CRTRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(ModularDisplayBlockEntity.class, new ModularDisplayRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(PlotterBlockEntity.class, new PlotterRenderer());

        PGGui.registerClient(CustomDisplayBehaviour.GUI_ID, (player, world, pos) -> {
            var b = BlockEntityBehaviour.get(world, pos, CustomDisplayBehaviour.TYPE);
            return b == null ? null : new CustomDisplayScreen(pos, b, new ItemStack(world.getBlockState(pos).getBlock()));
        });
        PGGui.registerClient(EnergyMeterBlock.GUI_ID, (player, world, pos) ->
                world.getTileEntity(pos) instanceof EnergyMeterBlockEntity be ? new EnergyMeterScreen(be) : null);
    }

    public static final class Events {
        /** upstream ElectricPropertiesUtils: "Hold [Shift] for Properties" + ratings */
        @SubscribeEvent
        public void tooltip(ItemTooltipEvent e) {
            ItemStack stack = e.getItemStack();
            IHaveElectricProperties props = null;
            if(stack.getItem() instanceof IHaveElectricProperties p) props = p;
            else if(stack.getItem() instanceof ItemBlock ib && ib.getBlock() instanceof IHaveElectricProperties p) props = p;
            if(props == null) return;
            try {
                ElectricTooltips.modify(props, stack, e.getEntityPlayer(), GuiScreen.isShiftKeyDown(), e.getToolTip());
            } catch(IllegalArgumentException ignored) {
                // a value not configured yet (other device groups): no ratings
            }
        }

        @SubscribeEvent
        public void overlay(RenderGameOverlayEvent.Post e) {
            if(e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
            Minecraft mc = Minecraft.getMinecraft();
            if(mc.player == null || mc.currentScreen != null) return;
            String text = null;
            for(ItemStack s : new ItemStack[]{mc.player.getHeldItemMainhand(), mc.player.getHeldItemOffhand()}) {
                if(s.getItem() instanceof MultimeterItem m) { text = m.getText(mc.world, s); break; }
            }
            if(text == null) text = thermometerText(mc);
            if(text == null) return;
            ScaledResolution res = e.getResolution();
            int y = res.getScaledHeight() - 59 - (mc.playerController.shouldDrawHUD() ? 0 : -14);
            mc.fontRenderer.drawStringWithShadow(text, res.getScaledWidth() / 2f - mc.fontRenderer.getStringWidth(text) / 2f, y, 0xFFFFFF);
        }

        /** holding a thermometer + goggles: temperature of the looked-at device (upstream ThermometerItemRenderer#overlayText) */
        private static String thermometerText(Minecraft mc) {
            var item = PGRegistry.item("thermometer");
            if(mc.player.getHeldItemMainhand().getItem() != item && mc.player.getHeldItemOffhand().getItem() != item) return null;
            if(!ElectricTooltips.wearingGoggles(mc.player)) return null;
            RayTraceResult hit = mc.objectMouseOver;
            if(hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return null;
            var b = BlockEntityBehaviour.get(mc.world, hit.getBlockPos(), ThermalBehaviour.TYPE);
            if(b == null) return null;
            float t = b.getTemperature();
            TextFormatting c = t > 150 ? TextFormatting.RED : t > 125 ? TextFormatting.YELLOW : TextFormatting.GREEN;
            return TextFormatting.WHITE + Lang.translate("gui.thermometer.temperature").string() + c
                    + (t > 175 ? ">175.0" : NumberFormats.formatConstant(t)) + " " + Unit.TEMPERATURE.string();
        }

        /** probe leads from the hand to the clipped terminals / wire (upstream MultimeterItemRenderer#render) */
        @SubscribeEvent
        public void probes(RenderWorldLastEvent e) {
            Minecraft mc = Minecraft.getMinecraft();
            if(mc.player == null) return;
            ItemStack stack = mc.player.getHeldItemMainhand();
            boolean main = true;
            if(!(stack.getItem() instanceof MultimeterItem)) { stack = mc.player.getHeldItemOffhand(); main = false; }
            if(!(stack.getItem() instanceof MultimeterItem m) || !stack.hasTagCompound()) return;
            float pt = e.getPartialTicks();
            Entity v = mc.getRenderViewEntity();
            double cx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt, cy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt, cz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
            // hand position (rope hold position of 1.20)
            boolean right = (mc.player.getPrimaryHand() == EnumHandSide.RIGHT) == main;
            float yaw = (float) Math.toRadians(mc.player.prevRenderYawOffset + (mc.player.renderYawOffset - mc.player.prevRenderYawOffset) * pt);
            double side = right ? -0.35 : 0.35;
            Vec3d origin = new Vec3d(cx + Math.cos(yaw) * side, cy + mc.player.getEyeHeight() * 0.7, cz + Math.sin(yaw) * side);
            GlStateManager.pushMatrix();
            GlStateManager.translate(-cx, -cy, -cz);
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.glLineWidth(3f);
            var data = m.getModeData(stack);
            if(m.getMode(stack) == 0) {
                var pos = m.probe(stack, "Pos");
                if(pos != null && pos.isValid(mc.world)) lead(origin, pos.getExactPosition(mc.world), 1f, .25f, .25f);
                var neg = m.probe(stack, "Neg");
                if(neg != null && neg.isValid(mc.world)) lead(origin, neg.getExactPosition(mc.world), .13f, .13f, .13f);
            } else if(m.getMode(stack) == 1 && data.hasKey("X")) {
                lead(origin, new Vec3d(data.getFloat("X"), data.getFloat("Y"), data.getFloat("Z")), .13f, .13f, .13f);
            }
            GlStateManager.enableTexture2D();
            GlStateManager.popMatrix();
        }

        private static void lead(Vec3d a, Vec3d b, float r, float g, float bl) {
            var curve = new CurveParameters(a, b, 1.01f, 1.01f, 1 / 16f);
            Vec3d o = new Vec3d((a.x + b.x) * .5, a.y, (a.z + b.z) * .5);
            Tessellator tes = Tessellator.getInstance();
            BufferBuilder buf = tes.getBuffer();
            buf.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
            curve.runForSegments((x1, y1, z1, x2, y2, z2, off, len) -> {
                buf.pos(o.x + x1, o.y + y1, o.z + z1).color(r, g, bl, 1f).endVertex();
                buf.pos(o.x + x2, o.y + y2, o.z + z2).color(r, g, bl, 1f).endVertex();
            }, 0.25);
            tes.draw();
        }
    }
}
