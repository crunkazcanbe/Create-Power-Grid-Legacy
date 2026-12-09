package org.patryk3211.powergrid.circuits.gui;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.patryk3211.powergrid.circuits.gui.widget.AbstractSimiWidget;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Create's AbstractSimiContainerScreen for 1.12: window size / offset, widget list, Create player inventory frame. */
@SideOnly(Side.CLIENT)
public abstract class PGContainerScreen<T extends Container> extends GuiContainer {
    public static final ResourceLocation PLAYER_INVENTORY = new ResourceLocation("powergrid", "textures/gui/create_player_inventory.png");
    public static final int PLAYER_INVENTORY_HEIGHT = 108;
    public static final int PLAYER_INVENTORY_WIDTH = 176;

    protected final T menu;
    protected final GuiGraphics ctx = new GuiGraphics();
    protected int windowXOffset, windowYOffset;
    protected final List<AbstractSimiWidget> widgets = new ArrayList<>();
    @Nullable protected AbstractSimiWidget focused;
    protected ITextComponent title;
    private int lastMouseX, lastMouseY;

    protected PGContainerScreen(T container, ITextComponent title) {
        super(container);
        this.menu = container;
        this.title = title;
    }

    protected void setWindowSize(int w, int h) { xSize = w; ySize = h; }
    protected void setWindowOffset(int x, int y) { windowXOffset = x; windowYOffset = y; }
    public int getLeftOfCentered(int textureWidth) { return guiLeft - windowXOffset + (xSize - textureWidth) / 2; }

    protected <W extends AbstractSimiWidget> W addRenderableWidget(W w) { widgets.add(w); return w; }

    @Nullable public AbstractSimiWidget getFocused() { return focused; }

    /** create the widgets (guiLeft / guiTop are set) */
    protected abstract void init();

    @Override
    public void initGui() {
        init0();
        super.initGui();
        guiLeft += windowXOffset;
        guiTop += windowYOffset;
        widgets.clear();
        focused = null;
        Keyboard.enableRepeatEvents(true);
        init();
    }

    /** window size before GuiContainer centres the window */
    protected void init0() {}

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
    }

    public void renderPlayerInventory(GuiGraphics g, int x, int y) {
        g.blit(PLAYER_INVENTORY, x, y, 0, 0, PLAYER_INVENTORY_WIDTH, PLAYER_INVENTORY_HEIGHT);
        g.drawString(fontRenderer, net.minecraft.client.resources.I18n.format("container.inventory"), x + 8, y + 6, 0x404040, false);
    }

    protected abstract void renderBg(GuiGraphics ctx, float delta, int mouseX, int mouseY);

    protected void renderForeground(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        for (AbstractSimiWidget w : widgets) {
            if (w.isMouseOver(mouseX, mouseY) && !w.getToolTip().isEmpty())
                ctx.renderComponentTooltip(fontRenderer, w.getToolTip(), mouseX, mouseY);
        }
    }

    protected void renderTooltip(GuiGraphics ctx, int mouseX, int mouseY) {
        renderHoveredToolTip(mouseX, mouseY);
    }

    protected void containerTick() {}

    @Override
    public void updateScreen() {
        super.updateScreen();
        containerTick();
        for (AbstractSimiWidget w : widgets) w.tick();
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1, 1, 1, 1);
        renderBg(ctx, partialTicks, mouseX, mouseY);
        for (AbstractSimiWidget w : widgets) {
            GlStateManager.pushMatrix();
            w.render(ctx, mouseX, mouseY, partialTicks);
            GlStateManager.popMatrix();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {}

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        GlStateManager.pushMatrix();
        renderForeground(ctx, mouseX, mouseY, partialTicks);
        GlStateManager.popMatrix();
        renderTooltip(ctx, mouseX, mouseY);
    }

    /** 1.20-style handler: return true when consumed */
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        AbstractSimiWidget hit = null;
        for (AbstractSimiWidget w : widgets) {
            if (w.mouseClicked(mouseX, mouseY, button)) { hit = w; break; }
        }
        if (focused != null && focused != hit) focused.setFocused(false);
        focused = hit;
        if (hit != null) hit.setFocused(true);
        return hit != null;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        lastMouseX = mouseX; lastMouseY = mouseY;
        if (mouseClicked((double) mouseX, mouseY, mouseButton)) return;
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        for (AbstractSimiWidget w : widgets) if (w.mouseReleased(mouseX, mouseY, state)) return;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
        double dx = mouseX - lastMouseX, dy = mouseY - lastMouseY;
        lastMouseX = mouseX; lastMouseY = mouseY;
        if (focused != null && focused.mouseDragged(mouseX, mouseY, button, dx, dy)) return;
        super.mouseClickMove(mouseX, mouseY, button, timeSinceLastClick);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int mx = Mouse.getEventX() * width / mc.displayWidth;
            int my = height - Mouse.getEventY() * height / mc.displayHeight - 1;
            mouseScrolled(mx, my, Integer.signum(wheel));
        }
    }

    public boolean mouseScrolled(double mx, double my, double delta) {
        for (AbstractSimiWidget w : widgets) if (w.mouseScrolled(mx, my, delta)) return true;
        return false;
    }

    /** 1.20-style key handler (LWJGL 2 key codes); return true when consumed */
    public boolean keyPressed(char typedChar, int keyCode) {
        if (focused != null && focused.keyTyped(typedChar, keyCode)) return true;
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyPressed(typedChar, keyCode)) return;
        super.keyTyped(typedChar, keyCode);
    }

    public void onClose() {
        mc.player.closeScreen();
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
