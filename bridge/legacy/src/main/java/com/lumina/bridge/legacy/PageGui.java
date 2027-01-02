package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.Window;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
//? if >=1.8 {
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.NonNullList;
//?}

/** Any {@link Page}, on the player's computer: passes on the window, the mouse and the keys, and draws where it is told. */
public final class PageGui extends GuiScreen implements Window {
    private final Page page;
    private final Consumer<@Nullable Data> tell;
    /** Never seen, and nothing goes into it: it has the focus while the page is typed into, which is what input methods and other mods go by. */
    private final GuiTextField typing;
    private double lastX, lastY;

    private PageGui(Page page, Consumer<@Nullable Data> tell) {
        this.page = page;
        this.tell = tell;
        //? if >=1.8 {
        typing = new GuiTextField(0, font(), 0, 0, 1, 1);
        //?} else {
        /*typing = new GuiTextField(font(), 0, 0, 1, 1);
        *///?}
        page.opened(this);
    }

    /** One that no server knows of; closed, it leads back. */
    static void open(Page page, GuiScreen back) {
        PageGui screen = new PageGui(page, said -> { });
        screen.back = back;
        Minecraft.getMinecraft().displayGuiScreen(screen);
    }

    private @Nullable GuiScreen back;

    static void arrived(byte[] packet, PageLine.Ends ends) {
        PageLine.fromServer(packet, ends, (page, tell) -> Minecraft.getMinecraft().displayGuiScreen(new PageGui(page, tell)));
    }

    /** The game's own: the screen has it only once it is open. */
    private static FontRenderer font() {
        //? if >=1.8 {
        return Minecraft.getMinecraft().fontRenderer;
        //?} else {
        /*return Minecraft.getMinecraft().fontRenderer;
        *///?}
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void updateScreen() {
        page.tick();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        tell.accept(null);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    // ── drawing ──

    @Override
    public void drawScreen(int mouseX, int mouseY, float part) {
        Drawing drawing = new Drawing();
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        page.draw(new Brush(drawing), mouseX, mouseY);
        drawing.flush();
        GL11.glPopMatrix();
        if (!drawing.tip.isEmpty()) {
            GL11.glPushMatrix();
            GL11.glTranslatef(0, 0, 2 * Drawing.RAISE);
            drawHoveringText(drawing.tip, mouseX, mouseY, font());
            GL11.glPopMatrix();
        }
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private final class Drawing implements Brush.Surface {
        /** Things are drawn raised: what lies over them has to be higher still. */
        private static final int RAISE = 300;

        private List<String> tip = new ArrayList<>();
        /** left, top, right, bottom and colour of boxes not drawn yet: thousands go at once */
        private double[] boxes = new double[1024];
        private int[] colours = new int[256];
        private int waiting;

        @Override
        public void fill(double left, double top, double right, double bottom, int argb) {
            if (waiting == colours.length) {
                boxes = java.util.Arrays.copyOf(boxes, boxes.length * 2);
                colours = java.util.Arrays.copyOf(colours, colours.length * 2);
            }
            boxes[waiting * 4] = left;
            boxes[waiting * 4 + 1] = top;
            boxes[waiting * 4 + 2] = right;
            boxes[waiting * 4 + 3] = bottom;
            colours[waiting++] = argb;
        }

        @Override
        public void line(double x1, double y1, double x2, double y2, double width, int argb) {
            double dx = x2 - x1, dy = y2 - y1, length = Math.sqrt(dx * dx + dy * dy);
            if (length < 0.01)
                return;
            if (dx == 0 || dy == 0) {
                double half = width / 2;
                fill(Math.min(x1, x2) - (dx == 0 ? half : 0), Math.min(y1, y2) - (dy == 0 ? half : 0), Math.max(x1, x2) + (dx == 0 ? half : 0), Math.max(y1, y2) + (dy == 0 ? half : 0), argb);
                return;
            }
            flush();
            GL11.glPushMatrix();
            GL11.glTranslated(x1, y1, 0);
            GL11.glRotated(Math.toDegrees(Math.atan2(dy, dx)), 0, 0, 1);
            fill(0, -width / 2, length, width / 2, argb);
            flush();
            GL11.glPopMatrix();
        }

        @Override
        public void picture(String picture, double left, double top, double width, double height, int u, int v, int across, int down, int wide, int high) {
            flush();
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glColor4f(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(new net.minecraft.util.ResourceLocation(picture));
            double u0 = u / (double) wide, v0 = v / (double) high, u1 = (u + across) / (double) wide, v1 = (v + down) / (double) high;
            //? if >=1.8 {
            BufferBuilder to = Tessellator.getInstance().getBuffer();
            to.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            to.pos(left, top + height, 0).tex(u0, v1).endVertex();
            to.pos(left + width, top + height, 0).tex(u1, v1).endVertex();
            to.pos(left + width, top, 0).tex(u1, v0).endVertex();
            to.pos(left, top, 0).tex(u0, v0).endVertex();
            Tessellator.getInstance().draw();
            //?} else {
            /*Tessellator to = Tessellator.instance;
            to.startDrawingQuads();
            to.addVertexWithUV(left, top + height, 0, u0, v1);
            to.addVertexWithUV(left + width, top + height, 0, u1, v1);
            to.addVertexWithUV(left + width, top, 0, u1, v0);
            to.addVertexWithUV(left, top, 0, u0, v0);
            to.draw();
            *///?}
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }

        private void flush() {
            if (waiting == 0)
                return;
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            //? if >=1.8 {
            BufferBuilder to = Tessellator.getInstance().getBuffer();
            to.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            //?} else {
            /*Tessellator to = Tessellator.instance;
            to.startDrawingQuads();
            *///?}
            for (int i = 0; i < waiting; i++) {
                double left = boxes[i * 4], top = boxes[i * 4 + 1], right = boxes[i * 4 + 2], bottom = boxes[i * 4 + 3];
                int c = colours[i], a = c >>> 24, r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                //? if >=1.8 {
                to.pos(left, bottom, 0).color(r, g, b, a).endVertex();
                to.pos(right, bottom, 0).color(r, g, b, a).endVertex();
                to.pos(right, top, 0).color(r, g, b, a).endVertex();
                to.pos(left, top, 0).color(r, g, b, a).endVertex();
                //?} else {
                /*to.setColorRGBA(r, g, b, a);
                to.addVertex(left, bottom, 0);
                to.addVertex(right, bottom, 0);
                to.addVertex(right, top, 0);
                to.addVertex(left, top, 0);
                *///?}
            }
            //? if >=1.8 {
            Tessellator.getInstance().draw();
            //?} else {
            /*to.draw();
            *///?}
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            waiting = 0;
        }

        @Override
        public void text(String text, double left, double top, double scale, int argb) {
            flush();
            GL11.glPushMatrix();
            GL11.glTranslated(left, top, 0);
            GL11.glScaled(scale, scale, 1);
            GL11.glEnable(GL11.GL_BLEND);
            //? if >=1.8
            net.minecraft.client.renderer.GlStateManager.resetColor();      // it leaves out a colour it takes for the one that is set, and that is not
            font().drawString(spaced(text), 0, 0, argb);
            GL11.glPopMatrix();
            GL11.glColor4f(1, 1, 1, 1);
        }

        @Override
        public void key(Key key, double left, double top, double size) {
            flush();
            Things.draw(PageGui.this, key, left, top, size);
        }

        @Override
        public void clip(int left, int top, int right, int bottom) {
            flush();
            double across = mc.displayWidth / (double) width, down = mc.displayHeight / (double) height;
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor((int) (left * across), (int) (mc.displayHeight - bottom * down), Math.max(0, (int) ((right - left) * across)), Math.max(0, (int) ((bottom - top) * down)));
        }

        @Override
        public void unclip() {
            flush();
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }

        @Override
        public void raise() {
            flush();
            GL11.glTranslatef(0, 0, RAISE);
        }

        @Override
        public void tip(List<String> lines, int mouseX, int mouseY) {
            tip = new ArrayList<>(lines);
        }
    }

    // ── the mouse and the keys ──

    //? if >=1.8 {
    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        wheel();
    }

    @Override
    protected void mouseReleased(int x, int y, int button) {
        page.released(x, y);
    }
    //?} else {
    /*@Override
    public void handleMouseInput() {
        super.handleMouseInput();
        wheel();
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button >= 0)
            page.released(x, y);
    }
    *///?}

    private void wheel() {
        int up = Mouse.getEventDWheel();
        if (up != 0)
            page.wheel(Mouse.getEventX() * width / (double) mc.displayWidth, height - Mouse.getEventY() * height / (double) mc.displayHeight - 1, Integer.signum(up));
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        lastX = x;
        lastY = y;
        page.pressed(x, y, button);
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long since) {
        page.dragged(x, y, x - lastX, y - lastY);
        lastX = x;
        lastY = y;
    }

    @Override
    protected void keyTyped(char typed, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            if (!page.escaped())
                close();
            return;
        }
        boolean control = isCtrlKeyDown();
        Page.Press press = switch (key) {
            case Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> Page.Press.ENTER;
            case Keyboard.KEY_BACK -> Page.Press.BACKSPACE;
            case Keyboard.KEY_DELETE -> Page.Press.DELETE;
            case Keyboard.KEY_LEFT -> Page.Press.LEFT;
            case Keyboard.KEY_RIGHT -> Page.Press.RIGHT;
            case Keyboard.KEY_UP -> Page.Press.UP;
            case Keyboard.KEY_DOWN -> Page.Press.DOWN;
            case Keyboard.KEY_HOME -> Page.Press.HOME;
            case Keyboard.KEY_END -> Page.Press.END;
            case Keyboard.KEY_Z -> control ? Page.Press.UNDO : null;
            case Keyboard.KEY_C -> control ? Page.Press.COPY : null;
            case Keyboard.KEY_X -> control ? Page.Press.CUT : null;
            case Keyboard.KEY_V -> control ? Page.Press.PASTE : null;
            case Keyboard.KEY_A -> control ? Page.Press.SELECT_ALL : null;
            default -> null;
        };
        if (press != null)
            page.pressed(press);
        else if (typed >= ' ')
            page.typed(String.valueOf(typed));
    }

    // ── Window ──

    //? if >=1.8 {
    private int scaled() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
    }
    //?} else {
    /*private int scaled() {
        Minecraft game = Minecraft.getMinecraft();
        return new ScaledResolution(game, game.displayWidth, game.displayHeight).getScaleFactor();
    }
    *///?}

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
        return scaled();
    }

    @Override
    public void tell(Data what) {
        tell.accept(what);
    }

    @Override
    public void close() {
        mc.displayGuiScreen(back);
    }

    @Override
    public String words(Text text) {
        return LegacyPlayer.component(text).getUnformattedText();
    }

    @Override
    public boolean hasWords(String key) {
        return !I18n.format(key).equals(key);
    }

    /** The old font draws a box for a space as wide as a Chinese character. */
    private static String spaced(String text) {
        return text.replace("\u3000", "  ");
    }

    @Override
    public int width(String text) {
        return font().getStringWidth(spaced(text));
    }

    @Override
    public void typing(boolean on) {
        com.lumina.bridge.screen.Hovers.typing = on;
        typing.setFocused(on);
    }

    @Override
    public String clipboard() {
        return getClipboardString();
    }

    @Override
    public void clipboard(String text) {
        setClipboardString(text);
    }

    @Override
    public Data write(Key key) {
        return LegacyItems.INSTANCE.write(key);
    }

    @Override
    public @Nullable Key read(Data data) {
        return data.size() == 0 ? null : LegacyItems.INSTANCE.read(data);
    }

    @Override
    public List<Key> carried() {
        //? if >=1.8 {
        InventoryPlayer inventory = Minecraft.getMinecraft().player.inventory;
        //?} else {
        /*InventoryPlayer inventory = Minecraft.getMinecraft().thePlayer.inventory;
        *///?}
        Set<Key> out = new LinkedHashSet<>();
        for (int i = 0; i < inventory.getSizeInventory(); i++)
            if (!Stacks.isEmpty(inventory.getStackInSlot(i)))
                out.add(Stacks.key(inventory.getStackInSlot(i)));
        return new ArrayList<>(out);
    }

    /** One name can be many things here: as many as the creative inventory shows. */
    @Override
    @SuppressWarnings("unchecked")
    public List<Key> everything() {
        Set<Key> out = new LinkedHashSet<>();
        //? if >=1.8 {
        for (Item item : Item.REGISTRY) {
            NonNullList<ItemStack> kinds = NonNullList.create();
            item.getSubItems(CreativeTabs.SEARCH, kinds);
        //?} else {
        /*for (Object each : Item.itemRegistry) {
            Item item = (Item) each;
            List<ItemStack> kinds = new ArrayList<>();
            if (item.getCreativeTab() != null)
                item.getSubItems(item, CreativeTabs.tabAllSearch, kinds);
        *///?}
            for (ItemStack kind : kinds)
                if (!Stacks.isEmpty(kind))
                    out.add(Stacks.key(kind));
        }
        return new ArrayList<>(out);
    }

    @Override
    public boolean isBlock(Key key) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        return item != null && item.item() instanceof ItemBlock;
    }

    /** These versions have the ore dictionary for it. */
    @Override
    public List<String> tags(Key key) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        Set<String> out = new TreeSet<>();
        if (item != null)
            for (int id : OreDictionary.getOreIDs(item.toStack(1)))
                out.add(OreDictionary.getOreName(id));
        return new ArrayList<>(out);
    }

    @Override
    public @Nullable Key named(String id) {
        return LegacyItems.INSTANCE.named(id);
    }

    @Override
    public boolean isShifted() {
        return isShiftKeyDown() || isCtrlKeyDown();
    }

    @Override
    public int bookmark(java.util.Collection<Key> keys) {
        return ViewerSide.bookmark(keys);
    }

    @Override
    public String language() {
        return Minecraft.getMinecraft().gameSettings.language;
    }
}
