package wrock.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.LiteralCommandNode;
import wrock.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Client-side commands with the {@code .} prefix, built on Mojang's Brigadier (the same library
 * vanilla uses, so parsing, errors and tab completion behave the same).
 *
 * <p>Messages are intercepted in {@code ClientPacketListener.sendChat} and never reach the
 * server. Tab completion in the chat box comes from {@code CommandSuggestionsMixin} via
 * {@link #suggest}. A message counts as a command only if the prefix is followed by a letter,
 * so "..." and ". " are still sent as chat.</p>
 */
public final class CommandManager {
    public static final String PREFIX = ".";

    /** Help metadata. */
    public record CommandInfo(String name, String usage, String description, List<String> aliases) {
    }

    private final CommandDispatcher<CommandSource> dispatcher = new CommandDispatcher<>();
    private final List<CommandInfo> infos = new ArrayList<>();

    public CommandManager(CommandServices services) {
        WrockCommands.registerAll(this, services);
    }

    /** Registers a command and its aliases. */
    public void register(CommandInfo info, LiteralArgumentBuilder<CommandSource> node) {
        LiteralCommandNode<CommandSource> registered = dispatcher.register(node);
        for (String alias : info.aliases()) {
            LiteralArgumentBuilder<CommandSource> a = LiteralArgumentBuilder.<CommandSource>literal(alias).redirect(registered);
            if (registered.getCommand() != null) {
                a.executes(registered.getCommand());
            }
            dispatcher.register(a);
        }
        infos.add(info);
    }

    /** @return registered commands, in registration order */
    public List<CommandInfo> commands() {
        return Collections.unmodifiableList(infos);
    }

    /** @return whether a chat message is a Wrock command */
    public static boolean isCommand(String message) {
        return message.length() > PREFIX.length() && message.startsWith(PREFIX)
                && Character.isLetter(message.charAt(PREFIX.length()));
    }

    /**
     * Runs a command line (without the prefix). Errors are reported to {@code source}; this
     * never throws.
     *
     * @return whether the command succeeded
     */
    public boolean execute(String line, CommandSource source) {
        ParseResults<CommandSource> parse = dispatcher.parse(line, source);
        try {
            dispatcher.execute(parse);
            return true;
        } catch (CommandSyntaxException e) {
            if (parse.getContext().getNodes().isEmpty()) {
                source.error("Unknown command '" + firstWord(line) + "'. Try " + PREFIX + "help");
            } else {
                source.error(e.getMessage());
            }
            return false;
        } catch (RuntimeException e) {
            Log.error("Command '{}' failed", line, e);
            source.error("Command failed: " + e.getMessage());
            return false;
        }
    }

    /**
     * Tab-completion for a chat-box line that includes the prefix.
     *
     * @param cursor cursor position in {@code fullInput}
     * @return suggestions whose ranges index into {@code fullInput}
     */
    public CompletableFuture<Suggestions> suggest(String fullInput, int cursor, CommandSource source) {
        StringReader reader = new StringReader(fullInput);
        reader.setCursor(PREFIX.length());
        ParseResults<CommandSource> parse = dispatcher.parse(reader, source);
        return dispatcher.getCompletionSuggestions(parse, Math.max(PREFIX.length(), Math.min(cursor, fullInput.length())));
    }

    /** @return the underlying dispatcher */
    public CommandDispatcher<CommandSource> dispatcher() { return dispatcher; }

    static CommandSyntaxException fail(String message) {
        return new SimpleCommandExceptionType(new LiteralMessage(message)).create();
    }

    private static String firstWord(String line) {
        int sp = line.indexOf(' ');
        return sp < 0 ? line : line.substring(0, sp);
    }
}
