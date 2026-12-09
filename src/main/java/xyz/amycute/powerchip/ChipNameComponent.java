/*
 * Create: Power Chip by AmeliaCute (MIT) - ported to Minecraft 1.12.2 for Create: Power Grid Legacy.
 */
package xyz.amycute.powerchip;

import com.google.common.collect.ImmutableCollection;
import net.minecraft.item.EnumDyeColor;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.Component;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.EnumProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;

import javax.annotation.Nonnull;

/** Chip name (placed with a name tag): up to 5 letters and a dye colour printed on the finished chip. */
public class ChipNameComponent extends Component {
    public static final int MAX_LENGTH = 5;
    public static final ChipProperties.SafeStringProperty NAME = new ChipProperties.SafeStringProperty(PowerChips.MOD_ID, "chip_name", MAX_LENGTH);
    public static final EnumProperty<EnumDyeColor> COLOR = new EnumProperty<>(PowerChips.MOD_ID, "chip_color", EnumDyeColor.class);

    public ChipNameComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(NAME);
        properties.add(COLOR);
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
    }

    public static String nameof(PlacedComponent placed) {
        String value = placed.get(NAME);
        if(value == null) return "Chip";
        return value.length() > MAX_LENGTH ? value.substring(0, MAX_LENGTH) : value;
    }

    public static int colorof(PlacedComponent placed) {
        EnumDyeColor color = placed.get(COLOR);
        return color == null ? 0xFFFFFFFF : 0xFF000000 | color.getColorValue();
    }
}
