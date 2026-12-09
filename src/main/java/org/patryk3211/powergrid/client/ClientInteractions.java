package org.patryk3211.powergrid.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.base.ScrollValueBehaviour;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.wire.WireConnection;
import org.patryk3211.powergrid.electricity.wire.WireCutterItem;
import org.patryk3211.powergrid.equipment.MultimeterItem;
import org.patryk3211.powergrid.network.PGNet;
import org.patryk3211.powergrid.network.WireCutPacket;
import org.patryk3211.powergrid.utility.Lang;

import javax.annotation.Nullable;
import java.util.List;

/** Client input: using tools on hanging wires (cutters, shears, dye, multimeter) and opening value boxes. */
@SideOnly(Side.CLIENT)
public final class ClientInteractions {

    private static boolean wireTool(ItemStack s) {
        return s.getItem() instanceof WireCutterItem || s.getItem() == Items.SHEARS || s.getItem() == Items.DYE || s.getItem() instanceof MultimeterItem;
    }

    /** the wire under the crosshair (within reach and in front of any block hit) */
    @Nullable
    public static WireConnection pickWire(Minecraft mc, double reach) {
        var world = mc.world;
        Vec3d eye = mc.player.getPositionEyes(1);
        Vec3d dir = mc.player.getLook(1);
        double limit = reach;
        RayTraceResult hit = mc.objectMouseOver;
        if(hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK)
            limit = Math.min(limit, hit.hitVec.distanceTo(eye) + 0.05);
        WireConnection best = null;
        double bestT = limit;
        for(WireConnection w : GlobalElectricNetworks.getWorldNetworks(world).wires.values()) {
            if(w.curve == null || w.origin == null) w.updateCurve(world);
            double[] found = {Double.MAX_VALUE};
            double tol = Math.max(0.12, w.type.wireThickness);
            Vec3d o = w.origin;
            w.curve.runForSegments((x1, y1, z1, x2, y2, z2, off, len) -> {
                double t = rayToSegment(eye, dir, new Vec3d(o.x + x1, o.y + y1, o.z + z1), new Vec3d(o.x + x2, o.y + y2, o.z + z2), tol);
                if(t < found[0]) found[0] = t;
            }, 0.25);
            if(found[0] < bestT) { bestT = found[0]; best = w; }
        }
        return best;
    }

    /** distance along the ray where it passes within tol of segment ab, or MAX */
    private static double rayToSegment(Vec3d p, Vec3d d, Vec3d a, Vec3d b, double tol) {
        Vec3d u = d, v = b.subtract(a), w0 = p.subtract(a);
        double A = u.dotProduct(u), B = u.dotProduct(v), C = v.dotProduct(v), D = u.dotProduct(w0), E = v.dotProduct(w0);
        double den = A * C - B * B;
        double s, t;
        if(den < 1e-9) { s = 0; t = C > 1e-9 ? E / C : 0; }
        else { s = (B * E - C * D) / den; t = (A * E - B * D) / den; }
        t = Math.max(0, Math.min(1, t));
        s = Math.max(0, (u.dotProduct(a.add(v.scale(t)).subtract(p))) / A);
        Vec3d pc = p.add(u.scale(s)), qc = a.add(v.scale(t));
        return pc.distanceTo(qc) <= tol ? s : Double.MAX_VALUE;
    }

    private static boolean tryWire(Minecraft mc, ItemStack held) {
        if(!wireTool(held))
            return false;
        WireConnection w = pickWire(mc, 6);
        if(w == null)
            return false;
        PGNet.CHANNEL.sendToServer(new WireCutPacket(w.id));
        mc.player.swingArm(EnumHand.MAIN_HAND);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void rightClickItem(PlayerInteractEvent.RightClickItem e) {
        if(!e.getWorld().isRemote || e.getHand() != EnumHand.MAIN_HAND) return;
        if(tryWire(Minecraft.getMinecraft(), e.getItemStack())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void rightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if(!e.getWorld().isRemote || e.getHand() != EnumHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getMinecraft();
        if(tryWire(mc, e.getItemStack())) { e.setCanceled(true); return; }
        if(e.getItemStack().isEmpty() && !e.getEntityPlayer().isSneaking()) {
            var te = e.getWorld().getTileEntity(e.getPos());
            List<ScrollValueBehaviour> list = ScrollValueBehaviour.all(te);
            if(!list.isEmpty() && e.getFace() != null && list.stream().anyMatch(v -> v.showsOn(e.getFace()))) {
                mc.displayGuiScreen(new GuiValueSettings(e.getPos(), list));
                e.setCanceled(true);
            }
        }
    }

    /** value box readout under the crosshair (upstream: the value box label when looking at it) */
    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post e) {
        if(e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if(mc.player == null || mc.currentScreen != null) return;
        RayTraceResult hit = mc.objectMouseOver;
        if(hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return;
        var list = ScrollValueBehaviour.all(mc.world.getTileEntity(hit.getBlockPos()));
        if(list.isEmpty() || list.stream().noneMatch(v -> v.showsOn(hit.sideHit))) return;
        ScaledResolution res = e.getResolution();
        int y = res.getScaledHeight() / 2 + 12;
        for(ScrollValueBehaviour v : list) {
            String unit = v.getUnit() == null ? "" : " " + Lang.translate(v.getUnit()).string();
            String line = TextFormatting.GRAY + v.label.getFormattedText() + ": " + TextFormatting.WHITE + v.formatValue() + unit;
            mc.fontRenderer.drawStringWithShadow(line, res.getScaledWidth() / 2f - mc.fontRenderer.getStringWidth(line) / 2f, y, 0xFFFFFF);
            y += 10;
        }
        if(mc.player.getHeldItemMainhand().isEmpty()) {
            String hint = TextFormatting.DARK_GRAY + Lang.translate("gui.value_settings.hold_to_edit").string();
            mc.fontRenderer.drawStringWithShadow(hint, res.getScaledWidth() / 2f - mc.fontRenderer.getStringWidth(hint) / 2f, y, 0xFFFFFF);
        }
    }
}
