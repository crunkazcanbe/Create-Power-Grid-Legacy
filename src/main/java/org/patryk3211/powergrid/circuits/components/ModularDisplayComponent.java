package org.patryk3211.powergrid.circuits.components;

import com.google.common.collect.ImmutableCollection;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.EnumDyeColor;
import javax.annotation.Nonnull;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.properties.*;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.collections.ModdedSoundEvents;
import org.patryk3211.powergrid.circuits.compat.DisplayModuleType;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.utility.Unit;

public class ModularDisplayComponent extends OrientableComponent implements IRenderedComponent{
    public static final IntProperty INDEX = new IntProperty(PowerGrid.MOD_ID, "modular_display_index", 0, 0, 30).hidden().cast();
    public static final BooleanProperty HALF_CLICK = new BooleanProperty(PowerGrid.MOD_ID, "modular_display_half_click").hidden().cast();
    public static final BooleanProperty WIRE_RESET = new BooleanProperty(PowerGrid.MOD_ID, "modular_display_reset").hidden().cast();
    public static final ConstantProperty MIN_CURRENT = new ConstantProperty(PowerGrid.MOD_ID, "modular_display_current", Unit.CURRENT.formatWithPrefixes(.5f).component());
    public static final ConstantProperty RESISTANCE = new ConstantProperty(PowerGrid.MOD_ID, "modular_display_resistance", Unit.RESISTANCE.formatWithPrefixes(25).component());
    public static final BooleanProperty REMOVE_BLANKING_PAGE = new BooleanProperty(PowerGrid.MOD_ID, "modular_display_blanking_page");
    public static final EnumProperty<DisplayModuleType> CURRENT_MODULE = new EnumProperty<DisplayModuleType>(PowerGrid.MOD_ID, "modular_display_module",
            DisplayModuleType.class, new DisplayModuleType[]{DisplayModuleType.ZERO_TO_NINE, DisplayModuleType.NINE_TO_ZERO, DisplayModuleType.ONE_TO_ZERO, DisplayModuleType.HEXADECIMAL, DisplayModuleType.SYMBOLS, DisplayModuleType.ALPHABET});
    public static final EnumProperty<EnumDyeColor> CURRENT_COLOR = new EnumProperty<EnumDyeColor>(PowerGrid.MOD_ID, "modular_display_text_color", EnumDyeColor.class);

    public ModularDisplayComponent(ComponentFootprint footprint) {
        super(footprint);
    }

    //some of these might be moved to enum
    private static final float SHEET_HEIGHT = 16f;
    private static final float FRAME_WIDTH = 5f;
    private static final float FRAME_HEIGHT = 7f;
    private static final float FRAME_PADDING = 1f;
    private static final float PIXEL = 1f / 16f;
    private static final float INNER_OFFSET = 1f * PIXEL;
    private static final float INNER_UD_OFFSET = .75f * PIXEL;
    private static final float INNER_UD_SIZE = 2.5f * PIXEL;
    private static final float INNER_RL_SIZE = 2f * PIXEL;
    private static final float Y_NUDGE = 0.0001f;

    @Override
    protected void addProperties(ImmutableCollection.Builder<ComponentProperty<?>> properties) {
        super.addProperties(properties);
        properties.add(CURRENT_MODULE, CURRENT_COLOR, REMOVE_BLANKING_PAGE, RESISTANCE, MIN_CURRENT, INDEX, HALF_CLICK, WIRE_RESET, power(25));
    }

    @Override
    public boolean tick(@Nonnull PlacedComponent placed) {
        var module = placed.get(CURRENT_MODULE);

        if (placed.isClient()) return true;
        if (placed.wires.isEmpty())
            return true;

        var coilNodeToReset = (SwitchedWire) placed.wires.get(0);
        var coilNodeToNegative =  (SwitchedWire) placed.wires.get(2);

        var coilNodeToNegativeCurrent = Math.abs(coilNodeToNegative.current());
        var coilNodeToResetCurrent = Math.abs(coilNodeToReset.current());
        var charCount = (placed.get(REMOVE_BLANKING_PAGE) ? module.getCharacterCount() - 1 : module.getCharacterCount());
        var index = placed.get(INDEX);
        //every module display texture has the characters in the sprite plus a blank space and the first character again for smooth transition
        //but im only counting characters before the blank space and adding one for the blank space and two for the transition

        if (placed.get(WIRE_RESET) == true){
            coilNodeToReset.setState(false);
            coilNodeToNegative.setState(true);
            placed.set(WIRE_RESET, false);
        }

        if (coilNodeToNegative.isConverged()){

            if (coilNodeToNegativeCurrent >= .5 && index != charCount+1 && !placed.get(HALF_CLICK)) {
                placed.set(INDEX, index +1);
                placed.set(HALF_CLICK, true);
                placed.onServerWorld(() -> world -> ModdedSoundEvents.RELAY_CLICK.playOnServer(world, placed.getPos(), 0.75f, 2f));
                placed.notifyClients(INDEX);
                placed.notifyClients(HALF_CLICK);
            }

            if (coilNodeToNegativeCurrent < .5 && index == charCount+1 && coilNodeToNegative.getState()){
                placed.onServerWorld(() -> world -> ModdedSoundEvents.RELAY_CLICK.playOnServer(world, placed.getPos(), 0.75f, 1.9f));
                coilNodeToNegative.setState(false);
                coilNodeToReset.setState(true);
                placed.set(HALF_CLICK, false);
                placed.notifyClients(HALF_CLICK);
            }

            if (coilNodeToNegativeCurrent < .5 && coilNodeToNegative.getState() && placed.get(HALF_CLICK)) {
                placed.set(HALF_CLICK, false);
                placed.onServerWorld(() -> world -> ModdedSoundEvents.RELAY_CLICK.playOnServer(world, placed.getPos(), 0.75f, 1.9f));
                placed.notifyClients(HALF_CLICK);
            }

            if (coilNodeToReset.getState() && coilNodeToResetCurrent >= .5 && index == charCount+1) {
                placed.onServerWorld(() -> world -> ModdedSoundEvents.RELAY_CLICK.playOnServer(world, placed.getPos(), 0.75f, 2f));
                placed.set(INDEX, index +1);
                placed.set(HALF_CLICK, true);
                coilNodeToNegative.setState(true);
                coilNodeToReset.setState(false);
                placed.notifyClients(INDEX);
                placed.notifyClients(HALF_CLICK);
            }

            if (index >= charCount+2 && !placed.get(HALF_CLICK)){
                placed.set(INDEX, 0);
                placed.notifyClients(INDEX);
            }
        }
        return true;
    }

    @Override
    public void bake(@Nonnull PlacedComponent placed, @Nonnull ComponentCircuitBuilder builder, @Nonnull ThermalBuilder.IEmitter thermals) {

        var coilNode = builder.addInternalNode();
        var coil = builder.connect(25, builder.terminalNode(0), coilNode);
        var coilNodeToNegitive = builder.connectSwitch(0.1f, builder.terminalNode(1), coilNode, true);
        var coilNodeToReset = builder.connectSwitch(0.1f, builder.terminalNode(2), coilNode, false);
        placed.add(coilNodeToReset); placed.add(coil); placed.add(coilNodeToNegitive);

        thermals.builder()
                .setThermalMass(0.15f)
                .setMaxPower(25, 125f)
                .addHeatSource(coil);

    }

    @Override
    public void render(CircuitBoardBlockEntity be, PlacedComponent placed, float partialTicks, org.patryk3211.powergrid.circuits.gui.GuiGraphics.PoseStack pStack,
                       Object buffer, int light, int overlay) {
        var module = placed.get(CURRENT_MODULE);

        pStack.pushPose();
        pStack.translate(0.5, 6f/16f, 0.5);

        Boolean halfClick = false;

        pStack.translate(-0.5, 0, -0.5);
        pStack.translate(0f, Y_NUDGE, 0f);

        if (placed.has(HALF_CLICK)) {
            halfClick = placed.get(HALF_CLICK);
        }

        float frameIndex = placed.get(INDEX);
        if (halfClick){
            frameIndex -= .5f;
        }
        var displayTexture = "block/modular_display/" + (placed.get(REMOVE_BLANKING_PAGE) ?
                module.getDisplayTexture() + "noblank" : module.getDisplayTexture());

        float innerX = 0 + INNER_OFFSET;
        float innerY = 0 + INNER_UD_OFFSET;

        float uMin = (frameIndex * (FRAME_WIDTH + FRAME_PADDING)) / module.getSpriteWidth();
        float uMax = (frameIndex * (FRAME_WIDTH + FRAME_PADDING) + FRAME_WIDTH) / module.getSpriteWidth();
        float vMin = 0f;
        float vMax = FRAME_HEIGHT / SHEET_HEIGHT;

        float[] rgb = placed.get(CURRENT_COLOR).getColorComponentValues();

        renderQuad(buffer,
                new ResourceLocation(PowerGrid.MOD_ID, "textures/" + displayTexture + ".png"),
                innerX, innerY,
                INNER_RL_SIZE, INNER_UD_SIZE,
                uMin, vMin, uMax, vMax,
                light, overlay, rgb);

        pStack.popPose();
    }

    private void renderQuad(Object bufferSource, ResourceLocation texture,
                            float x, float z, float width, float height, float uMin, float vMin, float uMax, float vMax,
                            int packedLight, int packedOverlay, float[] rgb) {
        net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, packedLight & 0xFFFF, packedLight >>> 16);
        var tes = net.minecraft.client.renderer.Tessellator.getInstance();
        var vc = tes.getBuffer();
        vc.begin(org.lwjgl.opengl.GL11.GL_QUADS, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX_COLOR);
        float r = rgb[0], g = rgb[1], b = rgb[2];
        vc.pos(x + width, 0f, z).tex(uMax, vMin).color(r, g, b, 1).endVertex();
        vc.pos(x, 0f, z).tex(uMin, vMin).color(r, g, b, 1).endVertex();
        vc.pos(x, 0f, z + height).tex(uMin, vMax).color(r, g, b, 1).endVertex();
        vc.pos(x + width, 0f, z + height).tex(uMax, vMax).color(r, g, b, 1).endVertex();
        net.minecraft.client.renderer.GlStateManager.disableCull();
        tes.draw();
        net.minecraft.client.renderer.GlStateManager.enableCull();
    }

}
