package com.lumina.ae2_gvt.elevator;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.assembly.AssemblyRecipe;
import com.lumina.ae2_gvt.assembly.OrderMachine;
import com.lumina.ae2_gvt.assembly.OrderPanel;
import com.lumina.bridge.Face;
import com.lumina.bridge.Platform;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.World;
import com.lumina.bridge.screen.ScreenSpec;

import java.util.List;
import java.util.Random;

/** The space elevator's controller: sends probes out for ores, several kinds at once. */
public final class Elevator extends OrderMachine {
    public static final ScreenSpec SCREEN = OrderPanel.screen("space_elevator", "multiblock.ae2_gvt.space_elevator", "gui.ae2_gvt.space_elevator.connect", null);
    private static final List<String> PROBES = List.of("gravity", "antigravity", "paradox");

    private final Random random = new Random();

    private Elevator(Site site) {
        super(site, ElevatorStructure.ID, Mining.ALL, Settings.ELEVATOR_LINES.number());
    }

    public static void register(Registrar registrar) {
        registrar.block(BlockSpec.of("space_elevator", GravityTech.ID, BlockSpec.Material.METAL, 2.2f, 11).turned(BlockSpec.Turn.FRONT).seeThrough().withLight(12).withFormedLook()
                .withMachine(Elevator::new));
        for (String kind : PROBES)
            registrar.item(new ItemSpec(kind + "_mining_probe", GravityTech.ID, 64, new Probe(kind)));
        registrar.screen(SCREEN);
        registrar.command("gvt elevator build", ElevatorStructure.BUILD);
        registrar.command("gvt elevator clear", ElevatorStructure.CLEAR);
        registrar.command("gvt elevator ores", ElevatorStructure.ORES);
    }

    /** Once the game's structures are there. */
    public static void start(Platform platform) {
        Mining.start(platform);
        OreNumbers.start(platform.structures());
        ElevatorStructure.register();
    }

    /** Does nothing in the hand, but says what it is good for. */
    private record Probe(String kind) implements Tool {
        @Override
        public boolean usedOn(Player player, Held held, World world, Click click) {
            return false;
        }

        @Override
        public List<Text> hint(Data data) {
            return List.of(Text.of("tooltip.ae2_gvt.mining_probe." + kind));
        }
    }

    @Override
    protected Run run(AssemblyRecipe recipe) {
        Mining.Run r = (Mining.Run) recipe;
        return new Run(r.time(), r.energy());
    }

    /** With the ore, the probes that did not break. */
    @Override
    protected List<Stack> made(AssemblyRecipe recipe) {
        return ((Mining.Run) recipe).made(random);
    }

    /** Its look is that of a complete one, at work or not. */
    @Override
    protected void looks(boolean working) {
    }

    @Override
    public boolean used(Player player, Face face) {
        if (com.lumina.ae2_gvt.building.Projection.asked(player, site.world(), site.pos()))
            return true;
        player.open(SCREEN, site);
        return true;
    }
}
