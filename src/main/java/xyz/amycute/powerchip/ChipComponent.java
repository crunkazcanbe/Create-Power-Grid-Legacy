/*
 * Create: Power Chip by AmeliaCute (MIT) - ported to Minecraft 1.12.2 for Create: Power Grid Legacy.
 */
package xyz.amycute.powerchip;

import com.google.common.collect.ImmutableCollection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.IComponentGoggleInformation;
import org.patryk3211.powergrid.circuits.components.IRenderedComponent;
import org.patryk3211.powergrid.circuits.components.OrientableComponent;
import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;
import org.patryk3211.powergrid.circuits.components.properties.Orientation;
import org.patryk3211.powergrid.circuits.gui.GuiGraphics;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.INode;

import javax.annotation.Nonnull;
import java.util.*;
import java.util.function.Function;

/**
 * A chip: a whole circuit design packed into one component with N pads. At bake time the nested schematic is expanded
 * into the board's circuit; its IO pins become the chip's pads (pin k = pad k). Chips can hold chips, up to 5 deep.
 */
public class ChipComponent extends OrientableComponent implements IRenderedComponent, IComponentGoggleInformation {
    public static final int[] SIZES = new int[]{4, 6, 8, 10, 12, 14, 16, 20, 24};
    public static final int MAX_CHIP_DEPTH = 5;
    public static final float MAX_POWER_PER_PIN = 1500f;
    public static final ChipProperties.SchematicProperty SCHEMATIC = new ChipProperties.SchematicProperty(PowerChips.MOD_ID, "chip_schematic");

    private final int pinCount;

    public ChipComponent(ComponentFootprint footprint, int pinCount) {
        super(footprint);
        this.pinCount = pinCount;
    }

    public int getPinCount() {
        return pinCount;
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(SCHEMATIC);
    }

    /** a chip item carries its schematic (upstream: mixin into the editor's toolSelect) */
    @Override
    public void initFromItem(@Nonnull PlacedComponent placed, @Nonnull ItemStack stack) {
        NBTTagCompound s = ChipAssembly.schematicOf(stack);
        if(s != null)
            placed.set(SCHEMATIC, s);
    }

    @Override
    public boolean emitExternalTerminals() {
        return true;
    }

    public static int designatedSize(NBTTagCompound schematicTag) {
        if(schematicTag == null || schematicTag.isEmpty()) return -1;
        CircuitSchematic schematic = CircuitSchematic.fromNbt(schematicTag);
        if(schematic == null) return -1;
        for(PlacedComponent inner : schematic.components())
            if(inner.component instanceof IOPinComponent)
                return inner.get(IOPinComponent.PIN_COUNT);
        return -1;
    }

    public static String getPinLabel(PlacedComponent placed, int pin) {
        CircuitSchematic schematic = getInnerSchematic(placed);
        if(schematic == null) return null;
        for(PlacedComponent inner : schematic.components()) {
            if(!(inner.component instanceof IOPinComponent)) continue;
            if(inner.get(IOPinComponent.PIN) != pin) continue;
            String label = inner.getString(IOPinComponent.PIN_LABEL);
            if(label != null && !label.isEmpty()) return label;
        }
        return null;
    }

    public static int getChipDepth(NBTTagCompound schematicTag) {
        return getChipDepth(schematicTag, 0);
    }

    private static int getChipDepth(NBTTagCompound schematicTag, int currentDepth) {
        if(currentDepth >= MAX_CHIP_DEPTH) return currentDepth;
        if(schematicTag == null || schematicTag.isEmpty()) return currentDepth;
        CircuitSchematic schematic = CircuitSchematic.fromNbt(schematicTag);
        if(schematic == null) return currentDepth;
        int maxDepth = currentDepth;
        for(PlacedComponent inner : schematic.components()) {
            if(!(inner.component instanceof ChipComponent)) continue;
            NBTTagCompound innerSchematic = inner.get(SCHEMATIC);
            if(innerSchematic == null || innerSchematic.isEmpty()) continue;
            maxDepth = Math.max(maxDepth, getChipDepth(innerSchematic, currentDepth + 1));
            if(maxDepth >= MAX_CHIP_DEPTH) break;
        }
        return maxDepth;
    }

    public static boolean exceedsMaxDepth(NBTTagCompound schematicTag) {
        return getChipDepth(schematicTag) >= MAX_CHIP_DEPTH;
    }

    /** sum of the power the inner components may dissipate (thermal units at their overheat point) */
    public static float totalDissipatedPower(NBTTagCompound schematicTag) {
        CircuitSchematic schematic = CircuitSchematic.fromNbt(schematicTag);
        if(schematic == null) return 0f;
        List<ThermalBuilder> collected = new ArrayList<>();
        ThermalBuilder.IEmitter countingEmitter = () -> {
            ThermalBuilder builder = new ThermalBuilder(UUID.randomUUID(), 0);
            collected.add(builder);
            return builder;
        };
        for(PlacedComponent placed : schematic.components()) {
            var dummyBuilder = new ComponentCircuitBuilder(BlockPos.ORIGIN, i -> new FloatingNode(), new ArrayList<>(), new ArrayList<>());
            try {
                placed.component.bake(placed, dummyBuilder, countingEmitter);
            } catch(Exception ignored) {
            }
        }
        float total = 0f;
        for(ThermalBuilder b : collected)
            total += b.getDissipationFactor() * (b.getOverheatTemperature() - ThermalBehaviour.STANDARD_TEMPERATURE);
        return total;
    }

    public static boolean exceedsMaxPower(NBTTagCompound schematicTag, int pinCount) {
        return totalDissipatedPower(schematicTag) > MAX_POWER_PER_PIN * pinCount;
    }

    @Override
    public List<TerminalBoundingBox> terminals(@Nonnull PlacedComponent placed) {
        TerminalBoundingBox[] ordered = new TerminalBoundingBox[pinCount];
        for(var entry : footprint(placed).getPads().entrySet()) {
            var point = entry.getKey();
            var pad = entry.getValue();
            if(pad.nodeIndex() < 0 || pad.nodeIndex() >= pinCount) continue;
            String customLabel = getPinLabel(placed, pad.nodeIndex());
            var name = customLabel != null ? new TextComponentString(customLabel)
                    : pad.tooltip() != null ? pad.tooltip() : new TextComponentString("IO " + (pad.nodeIndex() + 1));
            ordered[pad.nodeIndex()] = new TerminalBoundingBox(name, point.x(), 0, point.y(), point.x() + 1, 1, point.y() + 1);
        }
        List<TerminalBoundingBox> list = new ArrayList<>(pinCount);
        for(TerminalBoundingBox bb : ordered) {
            if(bb == null) throw new IllegalStateException("ChipComponent footprint is missing a pad for one of its 0.." + (pinCount - 1) + " node indices");
            list.add(bb);
        }
        return list;
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermalEmitter) {
        CircuitSchematic schematic = getInnerSchematic(placed);
        if(schematic == null) return;

        Collection<INode> internalSink = new AbstractCollection<INode>() {
            @Override public boolean add(INode node) { builder.add(node); return true; }
            @Override public Iterator<INode> iterator() { throw new UnsupportedOperationException(); }
            @Override public int size() { return 0; }
        };
        Collection<AbstractElectricWire> wireSink = new AbstractCollection<AbstractElectricWire>() {
            @Override public boolean add(AbstractElectricWire wire) { builder.add(wire); return true; }
            @Override public Iterator<AbstractElectricWire> iterator() { throw new UnsupportedOperationException(); }
            @Override public int size() { return 0; }
        };

        Map<PlacedComponent, Function<Integer, FloatingNode>> padNodeProviderMap = new HashMap<>();
        for(PlacedComponent innerPlaced : schematic.components()) {
            Function<Integer, FloatingNode> provider;
            if(innerPlaced.component instanceof IOPinComponent) {
                int pin = innerPlaced.get(IOPinComponent.PIN);
                provider = i -> pin < pinCount ? builder.terminalNode(pin) : new FloatingNode();
            } else {
                Set<Integer> nodeIndexSet = new HashSet<>();
                for(var pad : innerPlaced.footprint().getPads().values()) if(pad.nodeIndex() >= 0) nodeIndexSet.add(pad.nodeIndex());
                int max = -1;
                for(int i : nodeIndexSet) max = Math.max(max, i);
                var nodes = new ArrayList<FloatingNode>();
                for(int i = 0; i <= max; ++i) nodes.add(builder.addInternalNode());
                provider = nodes::get;
            }
            padNodeProviderMap.put(innerPlaced, provider);
            innerPlaced.withWorld(placed::getWorld, placed.getPos());
            var innerBuilder = new ComponentCircuitBuilder(placed.getPos(), provider, internalSink, wireSink);
            innerPlaced.nodes.clear();
            innerPlaced.wires.clear();
            innerPlaced.destroyed = false;
            innerPlaced.component.bake(innerPlaced, innerBuilder, thermalEmitter);
        }
        Function<CircuitSchematic.Node, FloatingNode> resolve = node -> padNodeProviderMap.get(node.placed()).apply(node.pad());
        for(Collection<CircuitSchematic.Node> bundle : schematic.findNodeBundles()) {
            if(bundle.size() <= 1) continue;
            if(bundle.size() == 2) {
                var iter = bundle.iterator();
                var n1 = iter.next();
                var n2 = iter.next();
                builder.add(new ElectricWire(n1.getPadResistance() + n2.getPadResistance(), resolve.apply(n1), resolve.apply(n2)));
            } else {
                FloatingNode junction = builder.addInternalNode();
                for(CircuitSchematic.Node node : bundle)
                    builder.add(new ElectricWire(node.getPadResistance(), resolve.apply(node), junction));
            }
        }
    }

    private static CircuitSchematic getInnerSchematic(PlacedComponent placed) {
        if(placed.customData instanceof CircuitSchematic cached) return cached;
        NBTTagCompound tag = placed.get(SCHEMATIC);
        if(tag == null || tag.isEmpty()) return null;
        CircuitSchematic schematic = CircuitSchematic.fromNbt(tag);
        placed.customData = schematic;
        return schematic;
    }

    public static String getChipName(PlacedComponent placed) {
        CircuitSchematic schematic = getInnerSchematic(placed);
        if(schematic == null) return "";
        for(PlacedComponent inner : schematic.components())
            if(inner.component instanceof ChipNameComponent) {
                String name = ChipNameComponent.nameof(inner);
                if(!name.isEmpty()) return name;
            }
        return "";
    }

    public static int getChipColor(PlacedComponent placed) {
        CircuitSchematic schematic = getInnerSchematic(placed);
        if(schematic == null) return 0xFFFFFFFF;
        for(PlacedComponent inner : schematic.components())
            if(inner.component instanceof ChipNameComponent && !ChipNameComponent.nameof(inner).isEmpty())
                return ChipNameComponent.colorof(inner);
        return 0xFFFFFFFF;
    }

    @Override
    public boolean addToGoggleTooltip(PlacedComponent placed, List<String> tooltip, boolean isPlayerSneaking) {
        String name = getChipName(placed);
        if(name.isEmpty()) return false;
        tooltip.add("    " + name);
        return true;
    }

    /** the chip's name printed on its top (upstream ChipLabelRenderer) */
    @Override
    @SideOnly(Side.CLIENT)
    public void render(CircuitBoardBlockEntity be, PlacedComponent placed, float partialTicks, GuiGraphics.PoseStack ms, Object bufferSource, int light, int overlay) {
        String name = getChipName(placed);
        if(name.isEmpty()) return;
        int color = getChipColor(placed);
        ComponentFootprint footprint = footprint(placed);
        float cx = footprint.getWidth() / 16f / 2f, cz = footprint.getHeight() / 16f / 2f;
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, 1.55f / 16f, cz);
        Orientation o = placed.get(Orientation.PROPERTY);
        float rot = o == Orientation.DOWN ? 270 : o == Orientation.LEFT ? 180 : o == Orientation.UP ? 90 : 0;
        GlStateManager.rotate(-rot, 0, 1, 0);
        GlStateManager.rotate(90, 1, 0, 0);
        float width = Math.max(footprint.getWidth(), footprint.getHeight()) / 16f;
        float scale = Math.min(width * 0.8f / Math.max(1, font.getStringWidth(name)), 0.012f);
        GlStateManager.scale(scale, scale, scale);
        GlStateManager.disableLighting();
        font.drawString(name, -font.getStringWidth(name) / 2, -4, color & 0xFFFFFF);
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }
}
