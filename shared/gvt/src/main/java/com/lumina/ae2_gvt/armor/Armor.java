package com.lumina.ae2_gvt.armor;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.factory.Factory;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.bridge.Pos;
import com.lumina.corelib.settings.Setting;
import com.lumina.bridge.content.ArmorSpec;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.KeySpec;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Wear;
import com.lumina.bridge.content.Wearer;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The antigravity armour. The whole set flies and lands softly; the rest is done by the {@link Module}s in it, while they are switched on. Flying takes an
 * antigraviton every few ticks from the network a piece is linked to.
 */
public final class Armor implements Wear {
    static final Armor THE = new Armor();
    private static final String MODULES = "modules", FLYING = "flight", SAVED = "undying", DASHED = "dash", MODEL = "antigravity_armor", SAYS = "gui.ae2_gvt.";
    private static final String[] PIECES = {"antigravity_helmet", "antigravity_chestplate", "antigravity_leggings", "antigravity_boots"};
    private static final int[] DEFENCE = {6, 10, 8, 6};
    private static final int FOOD = 20, HUNGRY = 14;
    private static final Map<Stat, Module> STATS = new EnumMap<>(Stat.class);
    private static final Map<Stat, Setting> AMOUNTS = new EnumMap<>(Stat.class);

    static {
        stat(Stat.MAX_HEALTH, Module.MAX_HEALTH, Settings.MAX_HEALTH_BONUS);
        stat(Stat.DAMAGE, Module.STRENGTH, Settings.STRENGTH_BONUS);
        stat(Stat.ATTACK_SPEED, Module.ATTACK_SPEED, Settings.ATTACK_SPEED_BONUS);
        stat(Stat.SPEED, Module.MOVE_SPEED, Settings.MOVE_SPEED_BONUS);
        stat(Stat.SWIMMING, Module.SWIM_SPEED, Settings.SWIM_SPEED_BONUS);
        stat(Stat.JUMP, Module.JUMP_HEIGHT, Settings.JUMP_BONUS);
        stat(Stat.STEP, Module.STEP_ASSIST, Settings.STEP_BONUS);
        stat(Stat.REACH, Module.REACH, Settings.REACH_BONUS);
        stat(Stat.LUCK, Module.LUCK, Settings.LUCK_BONUS);
    }

    private static void stat(Stat stat, Module by, Setting amount) {
        STATS.put(stat, by);
        AMOUNTS.put(stat, amount);
    }

    private Armor() {
    }

    public static void register(Registrar registrar) {
        for (Piece piece : Piece.values())
            registrar.armor(new ArmorSpec(PIECES[piece.ordinal()], GravityTech.ID, piece, MODEL, DEFENCE[piece.ordinal()], 3, 0.25f, THE));
        for (String part : List.of("armor_module_base", "propulsion_core", "life_core", "impact_core", "sensor_core", "network_core"))
            registrar.item(new ItemSpec(part, GravityTech.ID, 64, null));
        for (Module module : Module.values())
            registrar.item(new ItemSpec(module.item(), GravityTech.ID, 64, null));
        registrar.page(ModulesDesk.PAGE);
        registrar.key(new KeySpec("armor_modules", 'M', ModulesDesk::open));
        registrar.key(new KeySpec("armor_workbench", 'B', who -> {
            if (has(who, Module.PORTABLE_WORKBENCH))
                who.craftingTable();
        }));
        registrar.key(new KeySpec("armor_dash", 'V', THE::dash));
    }

    // ── what is built in ──

    /** One module in a piece. */
    record Built(Module module, boolean on) {
    }

    static List<Built> built(@Nullable Data piece) {
        List<Built> out = new ArrayList<>();
        if (piece != null)
            for (Data each : piece.getList(MODULES))
                for (Module module : Module.values())
                    if (module.id().equals(each.getString("id")))
                        out.add(new Built(module, each.getBoolean("on")));
        return out;
    }

    /** The piece with these in it. */
    static Data with(Data piece, List<Built> modules) {
        DataList list = new DataList();
        for (Built each : modules)
            list.add(new Data().putString("id", each.module.id()).putBoolean("on", each.on));
        return piece.put(MODULES, list);
    }

    private static boolean has(Function<Piece, @Nullable Data> worn, Module module) {
        for (Piece piece : module.fits)
            for (Built each : built(worn.apply(piece)))
                if (each.module == module && each.on)
                    return true;
        return false;
    }

    static boolean has(Wearer who, Module module) {
        return has(who::piece, module);
    }

    private static boolean isWhole(Wearer who) {
        for (Piece piece : Piece.values())
            if (who.piece(piece) == null)
                return false;
        return true;
    }

    @Override
    public double amount(Stat stat, Function<Piece, @Nullable Data> worn) {
        return has(worn, STATS.get(stat)) ? AMOUNTS.get(stat).real() : 0;
    }

    @Override
    public boolean digsAnywhere(Function<Piece, @Nullable Data> worn) {
        return has(worn, Module.DIG_AFFINITY);
    }

    @Override
    public boolean goesThrough(Function<Piece, @Nullable Data> worn) {
        return has(worn, Module.PHASE);
    }

    @Override
    public boolean stopsInAir(Function<Piece, @Nullable Data> worn) {
        return has(worn, Module.FLIGHT_DRIFT);
    }

    @Override
    public boolean picks(Function<Piece, @Nullable Data> worn) {
        return has(worn, Module.PICK_CRAFT);
    }

    // ── a tick ──

    @Override
    public void tick(Wearer who) {
        fly(who);
        if (who.ticks() % 2 == 0 && !who.player().isSneaking() && has(who, Module.MAGNET))
            who.pull(Settings.MAGNET_RANGE.number());
        if (who.ticks() % 10 == 0)
            potions(who);
        if (who.ticks() % 20 == 0)
            seconds(who);
    }

    private static boolean remembers(Wearer who, String what) {
        return who.memory().getBoolean(what);
    }

    private static void remember(Wearer who, String what, boolean on) {
        Data memory = who.memory();
        who.memory(memory.putBoolean(what, on));
    }

    private static void fly(Wearer who) {
        if (who.isCreative())
            return;
        boolean given = remembers(who, FLYING);
        if (isWhole(who)) {
            if (!given)
                remember(who, FLYING, true);
            who.mayFly(true);
            if (who.isFlying() && who.ticks() % Settings.FLIGHT_INTERVAL.number() == 0 && !pays(who)) {
                who.stopFlying();
                who.player().hint(Text.of(SAYS + "armor_flight.no_fuel"));
            }
        } else if (given) {
            remember(who, FLYING, false);
            who.stopFlying();
            who.mayFly(false);
        }
    }

    private static boolean pays(Wearer who) {
        Network network = network(who);
        return network != null && network.storage().extract(Gravitons.antigraviton(), 1, false) > 0;
    }

    private static @Nullable Network network(Wearer who) {
        return who.service() instanceof NetworkEngine engine ? engine.network() : null;
    }

    private static void keep(Wearer who, Module module, Potion potion, int ticks) {
        if (has(who, module))
            who.potion(potion, ticks, 0);
    }

    private static void potions(Wearer who) {
        keep(who, Module.NIGHT_VISION, Potion.NIGHT_VISION, 400);
        keep(who, Module.WATER_BREATHING, Potion.WATER_BREATHING, 400);
        keep(who, Module.REGENERATION, Potion.REGENERATION, 60);
        keep(who, Module.FIRE_RESISTANCE, Potion.FIRE_RESISTANCE, 60);
        if (has(who, Module.LAVA_IMMUNITY)) {
            who.potion(Potion.FIRE_RESISTANCE, 60, 0);
            who.putOut();
        }
        if (who.ticks() % 200 == 0 && who.absorption() <= 0 && has(who, Module.SHIELD))
            who.potion(Potion.ABSORPTION, 400, 1);
        if (has(who, Module.CLEANSE))
            who.cleanse();
    }

    private static void seconds(Wearer who) {
        if (who.food() < FOOD && has(who, Module.SATURATION))
            who.feed(1, 0.5f);
        if (who.food() <= HUNGRY && has(who, Module.AUTO_FEED))
            who.eat();
        boolean stock = has(who, Module.AUTO_STOCK), charge = has(who, Module.RECHARGE);
        Network network = stock || charge ? network(who) : null;
        if (network == null)
            return;
        if (stock)
            for (int slot = 0; slot <= Wearer.READY; slot++)
                stock(who, network, slot);
        if (charge)
            for (int slot = 0; slot < who.slots(); slot++)
                charge(who, network, slot);
    }

    /** What lies ready and has fallen to half is filled up. */
    private static void stock(Wearer who, Network network, int slot) {
        Key key = who.key(slot);
        if (key == null || key.stackLimit() <= 1 || who.count(slot) > key.stackLimit() / 2)
            return;
        int got = (int) bring(network, key, key.stackLimit() - who.count(slot));
        if (got > 0)
            who.add(slot, key, got);
    }

    /** Things out of the network, for a little of its power each. */
    private static long bring(Network network, Key key, long most) {
        long there = network.storage().extract(key, most, true);
        if (there <= 0 || network.power().extract(there * Settings.STOCK_COST.real(), true) < there * Settings.STOCK_COST.real() - 0.001)
            return 0;
        network.power().extract(there * Settings.STOCK_COST.real(), false);
        return network.storage().extract(key, there, false);
    }

    private static void charge(Wearer who, Network network, int slot) {
        long room = who.key(slot) == null ? 0 : who.charge(slot, (long) Settings.RECHARGE_FE.real(), true);
        double costs = room / Factory.FE_PER_AE;
        if (room <= 0 || network.power().extract(costs, true) < costs - 0.001)
            return;
        network.power().extract(costs, false);
        who.charge(slot, room, false);
    }

    // ── blows ──

    @Override
    public boolean landsSoftly(Wearer who) {
        return isWhole(who);
    }

    @Override
    public float hurt(Wearer who, Hurt by, float amount) {
        if (by == Hurt.ALWAYS)
            return amount;
        if ((by == Hurt.FIRE || by == Hurt.LAVA) && (has(who, Module.LAVA_IMMUNITY) || by == Hurt.FIRE && has(who, Module.FIRE_RESISTANCE)))
            return 0;
        if (has(who, Module.EVASION) && who.random() < Settings.EVASION_CHANCE.real())
            return 0;
        float left = has(who, Module.DAMAGE_REDUCTION) ? Math.max(0, amount - (float) Settings.DAMAGE_REDUCTION.real()) : amount;
        long now = who.world().getGameTime();
        Data memory = who.memory();
        if (left < who.health() + who.absorption() || now < memory.getLong(SAVED) || !has(who, Module.UNDYING))
            return left;
        // once in two minutes a deadly blow is none
        who.memory(memory.putLong(SAVED, now + Settings.UNDYING_COOLDOWN.number()));
        who.health(who.maxHealth() * (float) Settings.UNDYING_HEALTH.real());
        who.putOut();
        who.potion(Potion.REGENERATION, 100, 1);
        who.potion(Potion.ABSORPTION, 100, 1);
        return 0;
    }

    @Override
    public float returned(Wearer who) {
        return has(who, Module.THORNS) ? (float) Settings.THORNS_DAMAGE.real() : 0;
    }

    // ── keys ──

    private void dash(Wearer who) {
        long now = who.world().getGameTime();
        Data memory = who.memory();
        if (!has(who, Module.DASH) || now < memory.getLong(DASHED))
            return;
        who.memory(memory.putLong(DASHED, now + Settings.DASH_COOLDOWN.number()));
        who.dash(Settings.DASH_SPEED.real());
    }

    /** The block's item out of the network into the hand; one that is not there is made, if the network can. */
    @Override
    public void picked(Wearer who, Pos pos) {
        Key wanted = has(who, Module.PICK_CRAFT) ? who.blockAt(pos) : null;
        if (wanted == null)
            return;
        for (int slot = 0; slot < Wearer.READY; slot++)
            if (wanted.equals(who.key(slot))) {
                who.choose(slot);
                return;
            }
        Network network = network(who);
        if (network == null) {
            who.player().hint(Text.of(SAYS + "armor_network.no_link"));
            return;
        }
        int into = who.key(who.chosen()) == null ? who.chosen() : -1;
        for (int slot = 0; slot < Wearer.READY && into < 0; slot++)
            if (who.key(slot) == null)
                into = slot;
        if (into < 0)
            return;
        int got = (int) bring(network, wanted, wanted.stackLimit());
        if (got > 0) {
            who.add(into, wanted, got);
            who.choose(into);
        } else
            who.player().hint(Text.of(SAYS + (((NetworkEngine) who.service()).makeOne(wanted) ? "armor_network.ordered" : "armor_network.not_stocked"), wanted));
    }

    @Override
    public List<Text> hint(Data data) {
        List<Text> out = new ArrayList<>();
        for (Built each : built(data))
            out.add(Text.of(SAYS + "armor_modules." + (each.on ? "has" : "has_off"), Text.of("item.ae2_gvt." + each.module.item())));
        return out.isEmpty() ? Collections.singletonList(Text.of(SAYS + "armor_modules.none")) : out;
    }
}
