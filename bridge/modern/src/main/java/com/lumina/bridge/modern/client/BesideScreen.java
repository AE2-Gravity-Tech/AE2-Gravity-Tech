package com.lumina.bridge.modern.client;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.crafting.CraftingCPUScreen;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.modern.ScreenSide;
import com.lumina.bridge.screen.Beside;
import com.lumina.bridge.screen.SideButtons;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
//? if >=1.21 {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
//?} else {
/*import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Draws what {@link Beside} adds to other screens, and hears of the mouse there. */
public record BesideScreen(@Nullable Screen screen, int width, int height) implements Beside.Over {
    private static final int SIZE = 16, GAP = 8, TOOLBAR = 40;
    private static final KeyMapping NUMBERS = new KeyMapping("key." + ModId.ID + ".slot_numbers", KeyConflictContext.GUI, KeyModifier.CONTROL,
            //? if >=26.4 {
            /*InputConstants.Type.KEYBOARD, InputConstants.KEY_G,
            *///?} else {
            InputConstants.Type.KEYSYM, InputConstants.KEY_G,
            //?}
            //? if >=26.1 {
            /*KeyMapping.Category.MISC);
            *///?} else {
            "key.categories.misc");
            //?}

    static void start(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent event) -> event.register(NUMBERS));
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener(BesideScreen::drawn);
        NeoForge.EVENT_BUS.addListener(BesideScreen::drawnAlone);
        NeoForge.EVENT_BUS.addListener(BesideScreen::pressed);
        NeoForge.EVENT_BUS.addListener(BesideScreen::dragged);
        NeoForge.EVENT_BUS.addListener(BesideScreen::released);
        NeoForge.EVENT_BUS.addListener(BesideScreen::typed);
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener(BesideScreen::drawn);
        MinecraftForge.EVENT_BUS.addListener(BesideScreen::drawnAlone);
        MinecraftForge.EVENT_BUS.addListener(BesideScreen::pressed);
        MinecraftForge.EVENT_BUS.addListener(BesideScreen::dragged);
        MinecraftForge.EVENT_BUS.addListener(BesideScreen::released);
        MinecraftForge.EVENT_BUS.addListener(BesideScreen::typed);
        *///?}
    }

    /** For the checks, too. */
    public static BesideScreen of(Screen screen) {
        return new BesideScreen(screen, screen.width, screen.height);
    }

    private static void drawn(ScreenEvent.Render.Post event) {
        if (Beside.Line.all == null)
            return;
        BesideScreen over = of(event.getScreen());
        var g = event.getGuiGraphics();
        //? if >=26.4 {
        /*int mouseX = g.mouseX(), mouseY = g.mouseY();
        *///?} else {
        int mouseX = event.getMouseX(), mouseY = event.getMouseY();
        //?}
        List<Text> hint = Beside.Line.all.hint(over, mouseX, mouseY);
        //? if >=26.1 {
        /*Beside.Line.all.draw(over, new Drawing(g, 0, 0), mouseX, mouseY);
        if (!hint.isEmpty())
            g.setComponentTooltipForNextFrame(Minecraft.getInstance().font, hint.stream().map(ScreenSide::component).toList(), mouseX, mouseY);
        *///?} else {
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);      // over the things in the slots
        Beside.Line.all.draw(over, new Drawing(g, 0, 0), mouseX, mouseY);
        if (!hint.isEmpty())
            g.renderComponentTooltip(Minecraft.getInstance().font, hint.stream().map(ScreenSide::component).toList(), mouseX, mouseY);
        g.pose().popPose();
        //?}
    }

    //? if >=26.4 {
    /*private static void drawnAlone(net.neoforged.neoforge.client.event.RenderHudEvent.Post event) {
    *///?} elif >=1.21 {
    private static void drawnAlone(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
    //?} else {
    /*private static void drawnAlone(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
    *///?}
        Minecraft mc = Minecraft.getInstance();
        //? if >=26.4 {
        /*Screen screen = mc.gui.screen();
        *///?} else {
        Screen screen = mc.screen;
        //?}
        if (Beside.Line.all != null && screen == null)
            Beside.Line.all.draw(new BesideScreen(null, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()), new Drawing(event.getGuiGraphics(), 0, 0), -1, -1);
    }

    private static void pressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (Beside.Line.all != null && Beside.Line.all.pressed(of(event.getScreen()), event.getMouseX(), event.getMouseY(), event.getButton()))
            event.setCanceled(true);
    }

    private static void dragged(ScreenEvent.MouseDragged.Pre event) {
        if (Beside.Line.all != null && event.getMouseButton() == 0 && Beside.Line.all.dragged(of(event.getScreen()), event.getDragX(), event.getDragY()))
            event.setCanceled(true);
    }

    private static void released(ScreenEvent.MouseButtonReleased.Pre event) {
        if (Beside.Line.all != null && Beside.Line.all.released(of(event.getScreen()), event.getMouseX(), event.getMouseY(), event.getButton()))
            event.setCanceled(true);
    }

    private static void typed(ScreenEvent.KeyPressed.Pre event) {
        //? if >=26.1 {
        /*InputConstants.Key key = InputConstants.getKey(event.getKeyEvent());
        *///?} else {
        InputConstants.Key key = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
        //?}
        if (Beside.Line.all != null && event.getScreen() instanceof AbstractContainerScreen<?> && NUMBERS.isActiveAndMatches(key)) {
            Beside.Line.all.numbers();
            event.setCanceled(true);
        }
    }

    // ── what the screen is ──

    @Override
    public Beside.Kind kind() {
        if (screen == null)
            return Beside.Kind.NONE;
        if (screen instanceof MEStorageScreen<?> && !(screen instanceof TerminalScreen))
            return Beside.Kind.TERMINAL;
        return screen instanceof CraftingCPUScreen<?> ? Beside.Kind.STATUS : screen instanceof AbstractContainerScreen<?> ? Beside.Kind.SLOTS : Beside.Kind.OTHER;
    }

    @Override
    public int left() {
        //? if >=26.4 {
        /*return screen instanceof AbstractContainerScreen<?> s ? s.getLeftPos() : 0;
        *///?} else {
        return screen instanceof AbstractContainerScreen<?> s ? s.getGuiLeft() : 0;
        //?}
    }

    @Override
    public int top() {
        //? if >=26.4 {
        /*return screen instanceof AbstractContainerScreen<?> s ? s.getTopPos() : 0;
        *///?} else {
        return screen instanceof AbstractContainerScreen<?> s ? s.getGuiTop() : 0;
        //?}
    }

    @Override
    public int wide() {
        //? if >=26.4 {
        /*return screen instanceof AbstractContainerScreen<?> s ? s.getImageWidth() : width;
        *///?} else {
        return screen instanceof AbstractContainerScreen<?> s ? s.getXSize() : width;
        //?}
    }

    private static boolean isShown(AbstractWidget of) {
        //? if >=26.4 {
        /*return of.isVisible();
        *///?} else {
        return of.visible;
        //?}
    }

    @Override
    public SideButtons.Spot free() {
        int x = left() - SIZE - 2, y = top() + GAP;
        for (var each : screen.children())
            if (each instanceof AbstractWidget w && isShown(w) && w.getX() < left() && w.getX() >= left() - TOOLBAR && w.getY() + w.getHeight() + GAP > y) {
                x = w.getX();
                y = w.getY() + w.getHeight() + GAP;
            }
        return new SideButtons.Spot(x, y);
    }

    @Override
    public @Nullable Key under(double x, double y) {
        var found = screen instanceof AEBaseScreen<?> s ? s.getStackUnderMouse(x, y) : null;
        return found == null || found.stack() == null ? null : com.lumina.bridge.key.Keys.of(found.stack().what());
    }

    @Override
    public List<SideButtons.Spot> slots() {
        List<SideButtons.Spot> out = new ArrayList<>();
        if (screen instanceof AbstractContainerScreen<?> s && Minecraft.getInstance().player != null)
            for (Slot slot : s.getMenu().slots)
                if (slot.container != Minecraft.getInstance().player.getInventory())
                    out.add(new SideButtons.Spot(left() + slot.x, top() + slot.y));
        return out;
    }

    @Override
    public void ask(Data data) {
        ScreenSide.ask(data);
    }
}
