/*
 * Create: Power Chip by AmeliaCute (MIT) - ported to Minecraft 1.12.2 for Create: Power Grid Legacy.
 */
package xyz.amycute.powerchip;

import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import net.minecraft.util.text.TextComponentString;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.Component;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.IntProperty;
import org.patryk3211.powergrid.circuits.components.properties.StringProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * IO pin (placed with a gold nugget): one pad that becomes pin PIN (0-based, shown 1..n) of the chip made from the design.
 * 1.12 port: PIN / PIN_COUNT / PIN_LABEL are edited in the normal properties panel (upstream has its own pin-grid widget).
 */
public class IOPinComponent extends Component {
    public static final int MAX_PINS = 24;
    public static final IntProperty PIN = new IntProperty(PowerChips.MOD_ID, "pin", 0, 0, MAX_PINS - 1);
    public static final StringProperty PIN_LABEL = new StringProperty(PowerChips.MOD_ID, "pin_label");
    public static final ChipProperties.ChipSizeProperty PIN_COUNT = new ChipProperties.ChipSizeProperty(PowerChips.MOD_ID, "pin_count", 8);

    public IOPinComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(PIN_COUNT);
        properties.add(PIN);
        properties.add(PIN_LABEL);
    }

    @Override
    public boolean emitExternalTerminals() {
        return true;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<TerminalBoundingBox> terminals(@Nonnull PlacedComponent placed) {
        if(placed.customData instanceof List)
            return (List<TerminalBoundingBox>) placed.customData;
        String label = placed.getString(PIN_LABEL);
        int pin = placed.get(PIN);
        String text = (label == null || label.isEmpty()) ? ("IO " + (pin + 1)) : label;
        List<TerminalBoundingBox> list = ImmutableList.of(new TerminalBoundingBox(new TextComponentString(text), 1, 1, 1, 2, 2, 2));
        placed.customData = list;
        return list;
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {
    }
}
