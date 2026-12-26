package com.powertoolclassic;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;

public class PtcCommand extends CommandBase {

    public interface Subcommand {

        /** Runs the subcommand with the arguments after its name. */
        void run(ICommandSender sender, String[] args);

        /** Completions for the arguments after the subcommand's name, or null for none. */
        List<String> complete(ICommandSender sender, String[] args);
    }

    public static final Map<String, Subcommand> SUBCOMMANDS = new Object2ObjectLinkedOpenHashMap<>();
    private static final int OPERATOR_LEVEL = 2;
    private static final String USAGE = "powertoolclassic.command.usage";

    @Override
    public String getCommandName() {
        return "ptc";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return USAGE;
    }

    @Override
    public int getRequiredPermissionLevel() {
        return OPERATOR_LEVEL;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        final Subcommand subcommand = args.length == 0 ? null : SUBCOMMANDS.get(args[0]);
        if (subcommand == null) throw new WrongUsageException(USAGE);
        subcommand.run(sender, Arrays.copyOfRange(args, 1, args.length));
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsFromIterableMatchingLastWord(args, SUBCOMMANDS.keySet());
        final Subcommand subcommand = SUBCOMMANDS.get(args[0]);
        return subcommand == null ? null : subcommand.complete(sender, Arrays.copyOfRange(args, 1, args.length));
    }
}
