package com.lumina.bridge.legacy;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Command;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.world.WorldServer;
//? if >=1.8 {
import com.lumina.bridge.Positions;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
//?}

/** All commands that begin with the same word: these versions know a command by that alone. */
final class LegacyCommand extends CommandBase {
    private final String first;
    /** by the words after the first */
    private final Map<String, Command> rest = new LinkedHashMap<>();

    private LegacyCommand(String first) {
        this.first = first;
    }

    /** Those that more words may follow, as {@link #rest}. */
    private final Map<String, com.lumina.bridge.content.Typed> typed = new LinkedHashMap<>();

    static List<LegacyCommand> of(Map<String, Command> commands, Map<String, com.lumina.bridge.content.Typed> typed) {
        Map<String, LegacyCommand> out = new LinkedHashMap<>();
        typed.forEach((words, run) -> {
            String[] parts = words.split(" ", 2);
            out.computeIfAbsent(parts[0], LegacyCommand::new).typed.put(parts[1], run);
        });
        commands.forEach((words, run) -> {
            String[] parts = words.split(" ", 2);
            out.computeIfAbsent(parts[0], LegacyCommand::new).rest.put(parts.length > 1 ? parts[1] : "", run);
        });
        return List.copyOf(out.values());
    }

    private String usage() {
        return java.util.stream.Stream.concat(rest.keySet().stream(), typed.keySet().stream()).map(words -> "/" + first + " " + words).collect(Collectors.joining(", "));
    }

    private Command find(String[] words) throws CommandException {
        Command run = rest.get(String.join(" ", words));
        if (run == null)
            throw new WrongUsageException(usage());
        return run;
    }

    private record Asker(ICommandSender sender) implements com.lumina.bridge.content.Typed.Asker {
        @Override
        public void say(com.lumina.bridge.content.Text text) {
            //? if >=1.8 {
            sender.sendMessage(LegacyPlayer.component(text));
            //?} else {
            /*sender.addChatMessage(LegacyPlayer.component(text));
            *///?}
        }

        @Override
        public void fail(com.lumina.bridge.content.Text text) {
            say(com.lumina.bridge.content.Text.of("\u00a7c%s", text));
        }

        @Override
        public com.lumina.bridge.content.@org.jetbrains.annotations.Nullable Player player() {
            return sender instanceof net.minecraft.entity.player.EntityPlayerMP who ? new LegacyPlayer(who) : null;
        }
    }

    /** True when it was one that more words may follow. */
    private boolean typed(ICommandSender sender, String[] words, com.lumina.bridge.Pos at) {
        String all = String.join(" ", words).trim();
        for (Map.Entry<String, com.lumina.bridge.content.Typed> each : typed.entrySet())
            if (all.equals(each.getKey()) || all.startsWith(each.getKey() + " ")) {
                each.getValue().run(Worlds.of((WorldServer) sender.getEntityWorld()), at, new Asker(sender), all.substring(each.getKey().length()).trim());
                return true;
            }
        return false;
    }

    /** The words that may come next. */
    private List<String> next(String[] words) {
        String before = String.join(" ", Arrays.copyOf(words, words.length - 1));
        return java.util.stream.Stream.concat(rest.keySet().stream(), typed.keySet().stream()).filter(r -> before.isEmpty() || r.startsWith(before + " ")).map(r -> r.split(" "))
                .filter(r -> r.length >= words.length && r[words.length - 1].startsWith(words[words.length - 1])).map(r -> r[words.length - 1]).distinct()
                .collect(Collectors.toList());
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    //? if >=1.8 {
    @Override
    public String getName() {
        return first;
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return usage();
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] words) throws CommandException {
        if (!typed(sender, words, Positions.of(sender.getPosition())))
            sender.sendMessage(LegacyPlayer.component(find(words).run(Worlds.of((WorldServer) sender.getEntityWorld()), Positions.of(sender.getPosition()))));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] words, BlockPos at) {
        return next(words);
    }
    //?} else {
    /*@Override
    public String getCommandName() {
        return first;
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return usage();
    }

    @Override
    public void processCommand(ICommandSender sender, String[] words) {
        Pos at = Pos.of(sender.getPlayerCoordinates().posX, sender.getPlayerCoordinates().posY, sender.getPlayerCoordinates().posZ);
        if (!typed(sender, words, at))
            sender.addChatMessage(LegacyPlayer.component(find(words).run(Worlds.of((WorldServer) sender.getEntityWorld()), at)));
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] words) {
        return next(words);
    }
    *///?}
}
