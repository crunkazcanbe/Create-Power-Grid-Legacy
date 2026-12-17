/*
 * Create: Power Components (formerly MoreGrid) by the MoreGrid contributors (https://github.com/W00PKER/CPG_MoreGrid, MIT) -
 * ported to Minecraft 1.12.2 as part of Create: Power Grid Legacy. See NOTICE.md / LICENSE-MIT-PowerComponents.md.
 * Port: discharge runs on the server only; the charge is sent to clients (goggles) every second.
 */
package com.feb.moregrid.component;

import com.feb.moregrid.MoreGrid;
import com.feb.moregrid.util.MoreGridMath;
import com.google.common.collect.ImmutableCollection;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.IComponentGoggleInformation;
import org.patryk3211.powergrid.circuits.components.IInteractableComponent;
import org.patryk3211.powergrid.circuits.components.VerticallyOrientableComponent;
import org.patryk3211.powergrid.circuits.components.properties.CalculatedProperty;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.FloatProperty;
import org.patryk3211.powergrid.circuits.components.properties.IntProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;
import org.patryk3211.powergrid.utility.Lang;
import org.patryk3211.powergrid.utility.VoxelShape;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** A non-rechargeable zinc-carbon dry-cell battery pack. */
public final class DryCellComponent extends VerticallyOrientableComponent implements IComponentGoggleInformation, IInteractableComponent {
    private static final double TICK_SECONDS = 1.0D / 20.0D;
    private static final double BATTERY_TIME_SCALE = 60.0D;
    private static final double REVERSE_DAMAGE_MULTIPLIER = 5.0D;

    /** Runtime handles are rebuilt whenever the board is baked; weak keys let removed boards go. */
    private static final Map<PlacedComponent, VoltageSourceCoupling> SOURCES = Collections.synchronizedMap(new WeakHashMap<>());

    private static final ComponentFootprint VERTICAL_FOOTPRINT = new ComponentFootprint.Builder(3, 3, "component." + MoreGrid.MOD_ID + ".dry_cell", null)
            .addPad(0, 1, 0, "Positive", "+")
            .addPad(2, 1, 1, "Negative", "-")
            .withItem().withOutline().build();

    public static final IntProperty CELL_COUNT = new IntProperty(MoreGrid.MOD_ID, "dry_cell_count", 6, 1, 12);

    public static final FloatProperty CAPACITY_AH = new FloatProperty(MoreGrid.MOD_ID, "dry_cell_capacity", 2.0F, 0.1F, 2.0F);

    public static final FloatProperty STATE_OF_CHARGE = new FloatProperty(MoreGrid.MOD_ID, "dry_cell_soc", 1.0F, 0.0F, 1.0F).hidden().cast();

    public static final CalculatedProperty<Float> OPEN_VOLTAGE = new CalculatedProperty<>(MoreGrid.MOD_ID, "dry_cell_open_voltage",
            placed -> (float) MoreGridMath.dryCellOpenVoltage(placed.get(CELL_COUNT), placed.get(STATE_OF_CHARGE)),
            value -> String.format(Locale.ROOT, "%.2f V", value));

    public DryCellComponent(ComponentFootprint footprint) {
        super(footprint, VERTICAL_FOOTPRINT);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(CELL_COUNT);
        properties.add(CAPACITY_AH);
        properties.add(OPEN_VOLTAGE);
        properties.add(STATE_OF_CHARGE);
        properties.add(power(5.0F));
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
        int cells = placed.get(CELL_COUNT);
        double soc = MoreGridMath.clamp01(placed.get(STATE_OF_CHARGE));
        float resistance = (float) MoreGridMath.dryCellInternalResistance(cells, soc);

        VoltageSourceCoupling source = builder.addInternalNode(VoltageSourceCoupling.class, builder.terminalNode(0), builder.terminalNode(1), resistance);
        source.setVoltage((float) MoreGridMath.dryCellOpenVoltage(cells, soc));
        source.setResistance(resistance);
        SOURCES.put(placed, source);
    }

    @Override
    public boolean tick(@Nonnull PlacedComponent placed) {
        if (placed.isClient()) {
            return true;
        }
        VoltageSourceCoupling source = SOURCES.get(placed);
        if (source == null || !source.isConverged()) {
            return true;
        }
        double current = source.getCurrent();
        if (!Double.isFinite(current)) {
            return true;
        }

        double dischargeCurrent = Math.max(0.0D, -current);
        double reverseCurrent = Math.max(0.0D, current);
        double effectiveDrain = dischargeCurrent + REVERSE_DAMAGE_MULTIPLIER * reverseCurrent;

        double capacity = Math.max(0.1D, placed.get(CAPACITY_AH));
        double soc = MoreGridMath.clamp01(placed.get(STATE_OF_CHARGE));
        double consumedAh = effectiveDrain * TICK_SECONDS * BATTERY_TIME_SCALE / 3600.0D;
        soc = MoreGridMath.clamp01(soc - consumedAh / capacity);
        placed.set(STATE_OF_CHARGE, (float) soc);
        if (consumedAh > 0 && placed.getWorld().getTotalWorldTime() % 20 == 0)
            placed.notifyClients(STATE_OF_CHARGE);

        updateSource(placed, soc);
        return true;
    }

    @Override
    public VoxelShape getShape(@Nonnull PlacedComponent placed) {
        boolean vertical = placed.footprint().getWidth() == 3 && placed.footprint().getHeight() == 3;
        return IInteractableComponent.extrudedFootprint(placed, vertical ? 6.0F / 16.0F : 2.5F / 16.0F);
    }

    /** Replace the installed pack with a fresh dry-cell item. */
    @Override
    public EnumActionResult use(CircuitBoardBlockEntity be, PlacedComponent placed, EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        if (held.getItem() != MoreGrid.DRY_CELL) {
            if (placed.get(STATE_OF_CHARGE) < 0.999F && !player.world.isRemote) {
                player.sendStatusMessage(new TextComponentTranslation("moregrid.message.dry_cell.replace_required"), true);
            }
            return EnumActionResult.PASS;
        }

        if (placed.get(STATE_OF_CHARGE) >= 0.999F) {
            return EnumActionResult.PASS;
        }

        if (be.getWorld().isRemote) {
            org.patryk3211.powergrid.circuits.components.Component.modelChanged(be.getPos());
            return EnumActionResult.SUCCESS;
        }

        if (!player.capabilities.isCreativeMode) {
            held.shrink(1);
        }

        placed.set(STATE_OF_CHARGE, 1.0F);
        placed.notifyClients(STATE_OF_CHARGE);
        updateSource(placed, 1.0D);
        be.markDirty();

        ModdedSoundEvents.FUSE_INSTALL.playOnServer(be.getWorld(), be.getPos());
        player.sendStatusMessage(new TextComponentTranslation("moregrid.message.dry_cell.replaced"), true);
        return EnumActionResult.SUCCESS;
    }

    private static void updateSource(PlacedComponent placed, double soc) {
        VoltageSourceCoupling source = SOURCES.get(placed);
        if (source == null) {
            return;
        }
        int cells = placed.get(CELL_COUNT);
        source.setVoltage((float) MoreGridMath.dryCellOpenVoltage(cells, soc));
        source.setResistance((float) MoreGridMath.dryCellInternalResistance(cells, soc));
    }

    @Override
    public boolean addToGoggleTooltip(PlacedComponent placed, List<String> tooltip, boolean isPlayerSneaking) {
        double soc = MoreGridMath.clamp01(placed.get(STATE_OF_CHARGE));
        Lang.text("Battery Information:").forGoggles(tooltip);
        Lang.text("Charge:").style(TextFormatting.GRAY).forGoggles(tooltip, 1);
        Lang.text(Math.round(soc * 100.0D) + "%").style(soc < 0.2D ? TextFormatting.RED : TextFormatting.AQUA).forGoggles(tooltip, 1);
        if (soc < 0.999D) {
            Lang.text("Right-click with cell to replace").style(TextFormatting.YELLOW).forGoggles(tooltip, 1);
        }
        return true;
    }
}
