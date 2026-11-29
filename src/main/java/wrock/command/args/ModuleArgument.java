package wrock.command.args;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import wrock.module.Module;
import wrock.module.ModuleManager;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** Parses a module name (case-insensitive) and suggests module names. */
public final class ModuleArgument implements ArgumentType<Module> {
    private static final DynamicCommandExceptionType UNKNOWN =
            new DynamicCommandExceptionType(name -> new LiteralMessage("Unknown module: " + name));

    private final ModuleManager modules;

    public ModuleArgument(ModuleManager modules) {
        this.modules = modules;
    }

    @Override
    public Module parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        String name = reader.readUnquotedString();
        return modules.byName(name).orElseThrow(() -> {
            reader.setCursor(start);
            return UNKNOWN.createWithContext(reader, name);
        });
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String rem = builder.getRemainingLowerCase();
        for (Module m : modules.all()) {
            if (m.name().toLowerCase(Locale.ROOT).startsWith(rem)) {
                builder.suggest(m.name());
            }
        }
        return builder.buildFuture();
    }

    @Override
    public java.util.Collection<String> getExamples() {
        return List.of("Sprint", "HUD");
    }
}
