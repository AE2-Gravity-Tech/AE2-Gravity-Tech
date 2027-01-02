package com.lumina.bridge.modern.client;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
//? if >=26.1 {
/*import appeng.client.api.AEKeyRendering;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
*///?} else {
import appeng.api.client.AEKeyRendering;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
//?}
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.modern.ScreenSide;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Any {@link Page}: passes on the window, the mouse and the keys, and draws where it is told. */
public final class PageScreen extends Screen implements Window {
    private final Page page;
    private final Consumer<@Nullable Data> tell;
    /** Never seen, and nothing goes into it: it has the focus while the page is typed into, which is what input methods and other mods go by. */
    private final EditBox typing;

    private PageScreen(Page page, Consumer<@Nullable Data> tell) {
        super(Component.empty());
        this.page = page;
        this.tell = tell;
        com.lumina.bridge.screen.Hovers.typing = false;
        typing = new EditBox(Minecraft.getInstance().font, 0, 0, 1, 1, Component.empty());
        page.opened(this);
    }

    public static void arrived(byte[] packet, PageLine.Ends ends) {
        PageLine.fromServer(packet, ends, (page, tell) -> show(new PageScreen(page, tell)));
    }

    /** One that no server knows of; closed, it leads back. */
    static void open(Page page, Screen back) {
        PageScreen screen = new PageScreen(page, said -> { });
        screen.back = back;
        show(screen);
    }

    private @Nullable Screen back;

    private static void show(@Nullable Screen screen) {
        //? if >=26.4 {
        /*Minecraft.getInstance().gui.setScreen(screen);
        *///?} else {
        Minecraft.getInstance().setScreen(screen);
        //?}
    }

    @Override
    public void tick() {
        page.tick();
    }

    @Override
    public void removed() {
        tell.accept(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ── drawing ──

    //? if >=26.4 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        page.draw(new Brush(new Drawing(graphics)), graphics.mouseX(), graphics.mouseY());
    }
    *///?} elif >=26.1 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float part) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float part) {
        page.draw(new Brush(new Drawing(graphics)), mouseX, mouseY);
    }
    *///?} else {
    @Override
    @SuppressWarnings("deprecation")
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float part) {
        // thousands of small boxes: sent together, not each by itself
        graphics.pose().pushPose();
        Drawing drawing = new Drawing(graphics);
        graphics.drawManaged(() -> page.draw(new Brush(drawing), mouseX, mouseY));
        graphics.pose().popPose();
        drawing.showTip();
    }
    //?}

    private final class Drawing implements Brush.Surface {
        //? if >=26.1 {
        /*//? if >=26.4 {
        private static final net.minecraft.client.gui.GuiPipeline PIPELINE = net.minecraft.client.gui.GuiPipeline.TEXTURED;
        //?} else {
        private static final com.mojang.blaze3d.pipeline.RenderPipeline PIPELINE = net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
        //?}
        private final GuiGraphicsExtractor graphics;

        Drawing(GuiGraphicsExtractor graphics) {
            this.graphics = graphics;
        }

        @Override
        public void line(double x1, double y1, double x2, double y2, double width, int argb) {
            double dx = x2 - x1, dy = y2 - y1;
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) x1, (float) y1).rotate((float) Math.atan2(dy, dx)).translate(0, (float) -width / 2).scale((float) Math.sqrt(dx * dx + dy * dy), (float) width);
            graphics.fill(0, 0, 1, 1, argb);
            graphics.pose().popMatrix();
        }

        @Override
        public void picture(String picture, double left, double top, double width, double height, int u, int v, int across, int down, int wide, int high) {
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) left, (float) top).scale((float) width / across, (float) height / down);
            graphics.blit(PIPELINE, net.minecraft.resources.Identifier.parse(picture), 0, 0, u, v, across, down, wide, high);
            graphics.pose().popMatrix();
        }

        // it draws whole units only, each of any size
        @Override
        public void fill(double left, double top, double right, double bottom, int argb) {
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) left, (float) top).scale((float) (right - left), (float) (bottom - top));
            graphics.fill(0, 0, 1, 1, argb);
            graphics.pose().popMatrix();
        }

        @Override
        public void text(String text, double left, double top, double scale, int argb) {
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) left, (float) top).scale((float) scale);
            graphics.text(font, text, 0, 0, argb, false);
            graphics.pose().popMatrix();
        }

        @Override
        public void key(Key key, double left, double top, double size) {
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) left, (float) top).scale((float) size / 16);
            AEKeyRendering.drawInGui(minecraft, graphics, 0, 0, Keys.toAe(key));
            graphics.pose().popMatrix();
        }

        @Override
        public void raise() {
            graphics.nextStratum();
        }

        @Override
        public void tip(List<String> lines, int mouseX, int mouseY) {
            graphics.setComponentTooltipForNextFrame(font, lines.stream().<Component>map(Component::literal).toList(), mouseX, mouseY);
        }
        *///?} else {
        @Override
        public void line(double x1, double y1, double x2, double y2, double width, int argb) {
            double dx = x2 - x1, dy = y2 - y1, length = Math.sqrt(dx * dx + dy * dy);
            if (length < 0.01)
                return;
            double nx = -dy / length * width / 2, ny = dx / length * width / 2;
            VertexConsumer to = graphics.bufferSource().getBuffer(RenderType.gui());
            // both ways round: one of them is not drawn
            corner(to, x1 + nx, y1 + ny, argb);
            corner(to, x1 - nx, y1 - ny, argb);
            corner(to, x2 - nx, y2 - ny, argb);
            corner(to, x2 + nx, y2 + ny, argb);
            corner(to, x1 + nx, y1 + ny, argb);
            corner(to, x2 + nx, y2 + ny, argb);
            corner(to, x2 - nx, y2 - ny, argb);
            corner(to, x1 - nx, y1 - ny, argb);
        }

        @Override
        public void picture(String picture, double left, double top, double width, double height, int u, int v, int across, int down, int wide, int high) {
            graphics.flush();       // a picture is drawn at once
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            graphics.pose().pushPose();
            graphics.pose().translate(left, top, 0);
            graphics.pose().scale((float) width / across, (float) height / down, 1);
            //? if >=1.21 {
            graphics.blit(net.minecraft.resources.ResourceLocation.parse(picture), 0, 0, (float) u, (float) v, across, down, wide, high);
            //?} else {
            /*graphics.blit(new net.minecraft.resources.ResourceLocation(picture), 0, 0, (float) u, (float) v, across, down, wide, high);
            *///?}
            graphics.pose().popPose();
        }

        /** Things are drawn raised: what lies over them has to be higher still. */
        private static final int RAISE = 300;

        private final GuiGraphics graphics;
        private List<Component> tip = List.of();
        private int tipX, tipY;

        Drawing(GuiGraphics graphics) {
            this.graphics = graphics;
        }

        @Override
        public void fill(double left, double top, double right, double bottom, int argb) {
            VertexConsumer to = graphics.bufferSource().getBuffer(RenderType.gui());
            corner(to, left, top, argb);
            corner(to, left, bottom, argb);
            corner(to, right, bottom, argb);
            corner(to, right, top, argb);
        }

        private void corner(VertexConsumer to, double x, double y, int argb) {
            //? if >=1.21 {
            to.addVertex(graphics.pose().last().pose(), (float) x, (float) y, 0).setColor(argb);
            //?} else {
            /*to.vertex(graphics.pose().last().pose(), (float) x, (float) y, 0).color(argb).endVertex();
            *///?}
        }

        @Override
        public void text(String text, double left, double top, double scale, int argb) {
            graphics.pose().pushPose();
            graphics.pose().translate(left, top, 0);
            graphics.pose().scale((float) scale, (float) scale, 1);
            graphics.drawString(font, text, 0, 0, argb, false);
            graphics.pose().popPose();
        }

        @Override
        public void key(Key key, double left, double top, double size) {
            graphics.flush();       // a fluid is drawn at once: what lies under it has to be there already
            float scale = (float) size / 16;
            graphics.pose().pushPose();
            graphics.pose().translate(left, top, 0);
            graphics.pose().scale(scale, scale, scale);
            AEKeyRendering.drawInGui(minecraft, graphics, 0, 0, Keys.toAe(key));
            graphics.pose().popPose();
        }

        @Override
        public void raise() {
            graphics.flush();
            graphics.pose().translate(0, 0, RAISE);
        }

        @Override
        public void tip(List<String> lines, int mouseX, int mouseY) {
            tip = lines.stream().<Component>map(Component::literal).toList();
            tipX = mouseX;
            tipY = mouseY;
        }

        /** After all of the page, higher than it can raise things. */
        void showTip() {
            if (tip.isEmpty())
                return;
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 2 * RAISE);
            graphics.renderComponentTooltip(font, tip, tipX, tipY);
            graphics.pose().popPose();
        }
        //?}

        @Override
        public void clip(int left, int top, int right, int bottom) {
            graphics.enableScissor(left, top, right, bottom);
        }

        @Override
        public void unclip() {
            graphics.disableScissor();
        }
    }

    // ── the mouse and the keys ──

    //? if >=26.1 {
    /*@Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        page.pressed(event.x(), event.y(), event.button());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        page.released(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        page.dragged(event.x(), event.y(), dx, dy);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        page.typed(event.codepointAsString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            if (!page.escaped())
                close();
            return true;
        }
        Page.Press press = event.isConfirmation() ? Page.Press.ENTER : event.isLeft() ? Page.Press.LEFT : event.isRight() ? Page.Press.RIGHT
                : event.isUp() ? Page.Press.UP : event.isDown() ? Page.Press.DOWN : event.isSelectAll() ? Page.Press.SELECT_ALL : event.isCopy() ? Page.Press.COPY
                : event.isCut() ? Page.Press.CUT : event.isPaste() ? Page.Press.PASTE : null;
        int key = event.input();
        if (press == null)
            press = key == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE ? Page.Press.BACKSPACE : key == com.mojang.blaze3d.platform.InputConstants.KEY_DELETE ? Page.Press.DELETE
                    : key == com.mojang.blaze3d.platform.InputConstants.KEY_HOME ? Page.Press.HOME : key == com.mojang.blaze3d.platform.InputConstants.KEY_END ? Page.Press.END
                    : key == com.mojang.blaze3d.platform.InputConstants.KEY_Z && event.hasControlDownWithQuirk() ? Page.Press.UNDO : null;
        if (press != null)
            page.pressed(press);
        return true;
    }
    *///?} else {
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        page.pressed(x, y, button);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        page.released(x, y);
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        page.dragged(x, y, dx, dy);
        return true;
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        page.typed(String.valueOf(typed));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            if (!page.escaped())
                close();
            return true;
        }
        Page.Press press = isSelectAll(key) ? Page.Press.SELECT_ALL : isCopy(key) ? Page.Press.COPY : isCut(key) ? Page.Press.CUT : isPaste(key) ? Page.Press.PASTE
                : switch (key) {
            case org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER -> Page.Press.ENTER;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE -> Page.Press.BACKSPACE;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE -> Page.Press.DELETE;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT -> Page.Press.LEFT;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT -> Page.Press.RIGHT;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_UP -> Page.Press.UP;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN -> Page.Press.DOWN;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_HOME -> Page.Press.HOME;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_END -> Page.Press.END;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_Z -> hasControlDown() ? Page.Press.UNDO : null;
            default -> null;
        };
        if (press != null)
            page.pressed(press);
        return true;
    }
    //?}

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double x, double y, double across, double up) {
        page.wheel(x, y, up);
        return true;
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double x, double y, double up) {
        page.wheel(x, y, up);
        return true;
    }
    *///?}

    // ── Window ──

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public double scale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public void tell(Data what) {
        tell.accept(what);
    }

    @Override
    public void close() {
        show(back);
    }

    @Override
    public String words(Text text) {
        return ScreenSide.component(text).getString();
    }

    @Override
    public boolean hasWords(String key) {
        return !I18n.get(key).equals(key);
    }

    @Override
    public int width(String text) {
        return Minecraft.getInstance().font.width(text);
    }

    @Override
    public void typing(boolean on) {
        com.lumina.bridge.screen.Hovers.typing = on;
        typing.setVisible(true);
        typing.setFocused(on);
        setFocused(on ? typing : null);
    }

    //? if >=26.4 {
    /*@Override
    public boolean isInputCaptured() {
        return typing.isFocused();
    }
    *///?}

    @Override
    public String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void clipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    @Override
    public Data write(Key key) {
        return ScreenSide.items().write(key);
    }

    @Override
    public @Nullable Key read(Data data) {
        return data.size() == 0 ? null : ScreenSide.items().read(data);
    }

    @Override
    public List<Key> carried() {
        Set<Key> out = new LinkedHashSet<>();
        var inventory = Minecraft.getInstance().player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty())
                out.add(Keys.of(AEItemKey.of(stack)));
        }
        return new ArrayList<>(out);
    }

    @Override
    public List<Key> everything() {
        List<Key> out = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM)
            if (item != Items.AIR)
                out.add(Keys.of(AEItemKey.of(item)));
        return out;
    }

    @Override
    public boolean isBlock(Key key) {
        return Keys.toAe(key) instanceof AEItemKey item && item.getItem() instanceof BlockItem;
    }

    @Override
    @SuppressWarnings("deprecation")
    public List<String> tags(Key key) {
        return Keys.toAe(key) instanceof AEItemKey item ? item.getItem().builtInRegistryHolder().tags().map(tag -> tag.location().toString()).sorted().toList() : List.of();
    }

    @Override
    public @Nullable Key named(String id) {
        return ScreenSide.items().named(id);
    }

    @Override
    public boolean isShifted() {
        //? if >=26.1 {
        /*return Minecraft.getInstance().hasShiftDown() || Minecraft.getInstance().hasControlDown();
        *///?} else {
        return hasShiftDown() || hasControlDown();
        //?}
    }

    @Override
    public int bookmark(java.util.Collection<Key> keys) {
        //? if >=26.1 {
        /*return -1;
        *///?} else {
        return ViewerSide.bookmark(keys);
        //?}
    }

    @Override
    public String language() {
        return Minecraft.getInstance().getLanguageManager().getSelected();
    }
}
