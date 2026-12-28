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

    static List<LegacyCommand> of(Map<String, Command> commands) {
        Map<String, LegacyCommand> out = new LinkedHashMap<>();
        commands.forEach((words, run) -> {
            String[] parts = words.split(" ", 2);
            out.computeIfAbsent(parts[0], LegacyCommand::new).rest.put(parts.length > 1 ? parts[1] : "", run);
        });
        return List.copyOf(out.values());
    }

    private String usage() {
        return rest.keySet().stream().map(words -> "/" + first + " " + words).collect(Collectors.joining(", "));
    }

    private Command find(String[] words) throws CommandException {
        Command run = rest.get(String.join(" ", words));
        if (run == null)
            throw new WrongUsageException(usage());
        return run;
    }

    /** The words that may come next. */
    private List<String> next(String[] words) {
        String before = String.join(" ", Arrays.copyOf(words, words.length - 1));
        return rest.keySet().stream().filter(r -> before.isEmpty() || r.startsWith(before + " ")).map(r -> r.split(" "))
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
        sender.addChatMessage(LegacyPlayer.component(find(words).run(Worlds.of((WorldServer) sender.getEntityWorld()), at)));
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] words) {
        return next(words);
    }
    *///?}
}
