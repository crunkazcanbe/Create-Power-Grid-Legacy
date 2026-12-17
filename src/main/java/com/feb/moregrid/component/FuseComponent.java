/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 * Port: the I2t state runs on the server only and the damage is sent to clients (goggles) every second.
 */
package com.feb.moregrid.component;

import com.feb.moregrid.MoreGrid;
import com.feb.moregrid.client.FuseBlownRenderer;
import com.feb.moregrid.util.MoreGridMath;
import com.google.common.collect.ImmutableCollection;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.IComponentGoggleInformation;
import org.patryk3211.powergrid.circuits.components.IInteractableComponent;
import org.patryk3211.powergrid.circuits.components.IRenderedComponent;
import org.patryk3211.powergrid.circuits.components.OrientableComponent;
import org.patryk3211.powergrid.circuits.components.properties.BooleanProperty;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.FloatProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nonnull;
import java.util.List;

/** A replaceable cartridge fuse with an I²t-style trip curve. */
public final class FuseComponent extends OrientableComponent
        implements IComponentGoggleInformation, IInteractableComponent, IRenderedComponent {
    private static final double TICK_SECONDS = 1.0D / 20.0D;

    public static final FloatProperty RATED_CURRENT = new FloatProperty(MoreGrid.MOD_ID, "fuse_rated_current", 2.0F, 0.25F, 32.0F);

    /** Approximate opening time at exactly twice the rated current. */
    public static final FloatProperty TRIP_TIME_2X = new FloatProperty(MoreGrid.MOD_ID, "fuse_trip_time_2x", 1.5F, 0.05F, 30.0F);

    public static final FloatProperty DAMAGE = new FloatProperty(MoreGrid.MOD_ID, "fuse_damage", 0.0F, 0.0F, 1.0F).hidden().cast();

    public static final BooleanProperty BLOWN = new BooleanProperty(MoreGrid.MOD_ID, "fuse_blown").hidden().cast();

    public FuseComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(RATED_CURRENT);
        properties.add(TRIP_TIME_2X);
        properties.add(DAMAGE);
        properties.add(BLOWN);
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
        float resistance = MoreGridMath.fuseResistance(placed.get(RATED_CURRENT));
        SwitchedWire fuseWire = builder.connectSwitch(resistance, builder.terminalNode(0), builder.terminalNode(1), !placed.get(BLOWN));
        placed.add(fuseWire);
        // Not registered with the destructive thermal system: overcurrent is handled by the I²t state below, leaving
        // a blown/open component on the board that can be replaced.
    }

    @Override
    public boolean tick(@Nonnull PlacedComponent placed) {
        if (placed.wires.isEmpty() || placed.isClient()) {
            return true;
        }

        SwitchedWire wire = (SwitchedWire) placed.wires.get(0);
        if (placed.get(BLOWN)) {
            if (wire.getState()) {
                wire.setState(false);
            }
            return true;
        }
        if (!wire.isConverged()) {
            return true;
        }

        double current = Math.abs(wire.current());
        if (!Double.isFinite(current)) {
            return true;
        }

        double rated = Math.max(0.25D, placed.get(RATED_CURRENT));
        double tripTime = Math.max(0.05D, placed.get(TRIP_TIME_2X));
        float before = placed.get(DAMAGE);
        double damage = before;

        double increment = MoreGridMath.fuseDamageIncrement(current, rated, tripTime, TICK_SECONDS);
        if (increment > 0.0D) {
            damage += increment;
        } else {
            damage -= MoreGridMath.fuseCooling(tripTime, TICK_SECONDS);
        }
        damage = MoreGridMath.clamp01(damage);

        if (damage >= 1.0D) {
            wire.setState(false);
            placed.set(BLOWN, true);
            placed.set(DAMAGE, 1.0F);
            placed.notifyClients(BLOWN);
            placed.notifyClients(DAMAGE);
            return true;
        }

        placed.set(DAMAGE, (float) damage);
        // port: keep the goggles' I²t readout current on clients
        if (placed.getWorld().getTotalWorldTime() % 20 == 0 && (damage > 0 || before > 0))
            placed.notifyClients(DAMAGE);
        return true;
    }

    /** Drawn after the component model: a full-bright scorch / broken-filament marker that stays until repaired. */
    @Override
    @SideOnly(Side.CLIENT)
    public void render(CircuitBoardBlockEntity be, PlacedComponent placed, float partialTicks,
                       org.patryk3211.powergrid.circuits.gui.GuiGraphics.PoseStack ms, Object bufferSource, int light, int overlay) {
        if (!placed.get(BLOWN)) {
            FuseBlownRenderer.markIntact(placed);
            return;
        }
        ComponentFootprint currentFootprint = footprint(placed);
        FuseBlownRenderer.render(be, placed, currentFootprint.getWidth() / 32.0F, currentFootprint.getHeight() / 32.0F);
    }

    @Override
    public VoxelShape getShape(@Nonnull PlacedComponent placed) {
        return IInteractableComponent.extrudedFootprint(placed, 1.0F / 16.0F);
    }

    /** Replace a blown cartridge by right-clicking it while holding a fresh fuse. One item is used outside creative. */
    @Override
    public EnumActionResult use(CircuitBoardBlockEntity be, PlacedComponent placed, EntityPlayer player) {
        if (!placed.get(BLOWN)) {
            return EnumActionResult.PASS;
        }

        ItemStack held = player.getHeldItemMainhand();
        if (held.getItem() != MoreGrid.FUSE) {
            if (!player.world.isRemote)
                player.sendStatusMessage(new TextComponentTranslation("moregrid.message.fuse.repair_required"), true);
            return EnumActionResult.FAIL;
        }

        if (be.getWorld().isRemote) {
            org.patryk3211.powergrid.circuits.components.Component.modelChanged(be.getPos());
            return EnumActionResult.SUCCESS;
        }

        if (!player.capabilities.isCreativeMode) {
            held.shrink(1);
        }

        placed.set(BLOWN, false);
        placed.set(DAMAGE, 0.0F);
        placed.notifyClients(BLOWN);
        placed.notifyClients(DAMAGE);
        updateWireState(placed);
        be.markDirty();

        ModdedSoundEvents.FUSE_INSTALL.playOnServer(be.getWorld(), be.getPos());
        player.sendStatusMessage(new TextComponentTranslation("moregrid.message.fuse.repaired"), true);
        return EnumActionResult.SUCCESS;
    }

    private static void updateWireState(PlacedComponent placed) {
        if (!placed.wires.isEmpty() && placed.wires.get(0) instanceof SwitchedWire wire) {
            wire.setState(!placed.get(BLOWN));
        }
    }

    @Override
    public boolean addToGoggleTooltip(PlacedComponent placed, List<String> tooltip, boolean isPlayerSneaking) {
        Lang.text("Fuse Information:").forGoggles(tooltip);
        if (placed.get(BLOWN)) {
            Lang.text("BLOWN").style(TextFormatting.RED).forGoggles(tooltip, 1);
            Lang.text("Right-click with fuse to replace").style(TextFormatting.YELLOW).forGoggles(tooltip, 1);
        } else {
            Lang.text("I²t Damage:").style(TextFormatting.GRAY).forGoggles(tooltip, 1);
            Lang.text(Math.round(placed.get(DAMAGE) * 100.0F) + "%").style(TextFormatting.AQUA).forGoggles(tooltip, 1);
        }
        return true;
    }
}
