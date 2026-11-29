package wrock.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import wrock.command.args.ModuleArgument;
import wrock.core.social.Waypoint;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.KeyNames;
import wrock.setting.KeybindSetting;
import wrock.setting.Setting;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

import static wrock.command.CommandManager.PREFIX;
import static wrock.command.CommandManager.fail;

/** Definitions of every built-in command. */
final class WrockCommands {
    private WrockCommands() {
    }

    private static LiteralArgumentBuilder<CommandSource> literal(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    private static <T> RequiredArgumentBuilder<CommandSource, T> arg(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    private static SuggestionProvider<CommandSource> suggest(java.util.function.Function<CommandContext<CommandSource>, Collection<String>> values) {
        return (ctx, builder) -> {
            String rem = builder.getRemainingLowerCase();
            for (String v : values.apply(ctx)) {
                if (v.toLowerCase(Locale.ROOT).startsWith(rem)) {
                    builder.suggest(v);
                }
            }
            return builder.buildFuture();
        };
    }

    private static CommandSource src(CommandContext<CommandSource> c) {
        return c.getSource();
    }

    static void registerAll(CommandManager cm, CommandServices s) {
        ModuleArgument moduleArg = new ModuleArgument(s.modules());
        SuggestionProvider<CommandSource> keys = suggest(c -> KeyNames.common());

        // ---- toggle
        cm.register(new CommandManager.CommandInfo("toggle", "toggle <module>", "Turns a module on or off", List.of("t")),
                literal("toggle").then(arg("module", moduleArg).executes(c -> {
                    Module m = c.getArgument("module", Module.class);
                    if (!m.toggle()) {
                        String blocker = m.enableBlocker();
                        throw fail(m.name() + " " + (blocker != null ? blocker : "failed to turn on (see the log)"));
                    }
                    if (m.isToggleable()) {
                        src(c).success(m.name() + (m.isEnabled() ? " enabled" : " disabled"));
                    }
                    return 1;
                })));

        // ---- bind / unbind
        cm.register(new CommandManager.CommandInfo("bind", "bind <module> <key>", "Binds a key to toggle a module", List.of()),
                literal("bind").then(arg("module", moduleArg).then(arg("key", StringArgumentType.word()).suggests(keys).executes(c -> {
                    Module m = c.getArgument("module", Module.class);
                    String keyText = StringArgumentType.getString(c, "key");
                    if (!m.keybind().parseAndSet(keyText)) {
                        throw fail("Unknown key '" + keyText + "'");
                    }
                    src(c).success(m.name() + (m.keybind().isBound() ? " bound to " + m.keybind().displayValue() : " unbound"));
                    return 1;
                }))));
        cm.register(new CommandManager.CommandInfo("unbind", "unbind <module>", "Removes a module's keybind", List.of()),
                literal("unbind").then(arg("module", moduleArg).executes(c -> {
                    Module m = c.getArgument("module", Module.class);
                    m.keybind().unbind();
                    src(c).success(m.name() + " unbound");
                    return 1;
                })));

        // ---- set / get / reset
        SuggestionProvider<CommandSource> settingNames = suggest(c -> {
            Module m = c.getArgument("module", Module.class);
            return m.settings().stream().map(st -> st.name().replace(' ', '_')).toList();
        });
        SuggestionProvider<CommandSource> settingValues = suggest(c -> {
            Module m = c.getArgument("module", Module.class);
            return m.setting(StringArgumentType.getString(c, "setting")).map(Setting::suggestions).orElse(List.of());
        });
        cm.register(new CommandManager.CommandInfo("set", "set <module> <setting> <value>", "Changes a module setting", List.of()),
                literal("set").then(arg("module", moduleArg).then(arg("setting", StringArgumentType.string()).suggests(settingNames)
                        .then(arg("value", StringArgumentType.greedyString()).suggests(settingValues).executes(c -> {
                            Module m = c.getArgument("module", Module.class);
                            Setting<?> st = setting(m, StringArgumentType.getString(c, "setting"));
                            String value = StringArgumentType.getString(c, "value");
                            if (!st.parseAndSet(value)) {
                                throw fail("Invalid value '" + value + "' for " + st.name());
                            }
                            src(c).success(m.name() + " > " + st.name() + " = " + st.displayValue());
                            return 1;
                        })))));
        cm.register(new CommandManager.CommandInfo("get", "get <module> [setting]", "Shows module settings", List.of()),
                literal("get").then(arg("module", moduleArg).executes(c -> {
                    Module m = c.getArgument("module", Module.class);
                    src(c).info(m.name() + " (" + (m.isEnabled() ? "on" : "off") + ") - " + m.description());
                    for (Setting<?> st : m.settings()) {
                        src(c).info("  " + st.name() + " = " + st.displayValue());
                    }
                    return 1;
                }).then(arg("setting", StringArgumentType.string()).suggests(settingNames).executes(c -> {
                    Module m = c.getArgument("module", Module.class);
                    Setting<?> st = setting(m, StringArgumentType.getString(c, "setting"));
                    src(c).info(m.name() + " > " + st.name() + " = " + st.displayValue()
                            + (st.description().isEmpty() ? "" : "  (" + st.description() + ")"));
                    return 1;
                }))));

        // ---- modules
        cm.register(new CommandManager.CommandInfo("modules", "modules [category]", "Lists modules", List.of("list")),
                literal("modules").executes(c -> {
                    for (Category cat : Category.values()) {
                        listCategory(s, cat, src(c));
                    }
                    return 1;
                }).then(arg("category", StringArgumentType.word())
                        .suggests(suggest(c -> java.util.Arrays.stream(Category.values()).map(x -> x.name().toLowerCase(Locale.ROOT)).toList()))
                        .executes(c -> {
                            String name = StringArgumentType.getString(c, "category");
                            Category cat = java.util.Arrays.stream(Category.values())
                                    .filter(x -> x.name().equalsIgnoreCase(name) || x.displayName().equalsIgnoreCase(name))
                                    .findFirst().orElseThrow(() -> fail("Unknown category '" + name + "'"));
                            listCategory(s, cat, src(c));
                            return 1;
                        })));

        registerConfig(cm, s);
        registerSocial(cm, s, keys);
        registerSystem(cm, s);
    }

    private static Setting<?> setting(Module m, String name) throws CommandSyntaxException {
        return m.setting(name).orElseThrow(() -> fail(m.name() + " has no setting '" + name + "'"));
    }

    private static void listCategory(CommandServices s, Category cat, CommandSource out) {
        List<Module> mods = s.modules().byCategory(cat);
        if (mods.isEmpty()) {
            return;
        }
        StringJoiner j = new StringJoiner(", ");
        for (Module m : mods) {
            j.add((m.isEnabled() ? "+" : "") + m.name());
        }
        out.info(cat.displayName() + ": " + j);
    }

    // ------------------------------------------------------------------ config

    private static void registerConfig(CommandManager cm, CommandServices s) {
        SuggestionProvider<CommandSource> profiles = suggest(c -> s.config().listProfiles());
        SuggestionProvider<CommandSource> exports = suggest(c -> s.config().listExports());
        cm.register(new CommandManager.CommandInfo("config",
                        "config save [name] | load <name> | list | delete <name> | export <name> | import <file> [name]",
                        "Profiles: save, switch, share", List.of("cfg")),
                literal("config")
                        .then(literal("save").executes(c -> {
                            s.config().saveProfileAs(s.config().activeProfile());
                            src(c).success("Saved profile " + s.config().activeProfile());
                            return 1;
                        }).then(arg("name", StringArgumentType.word()).suggests(profiles).executes(c -> {
                            String name = validName(StringArgumentType.getString(c, "name"));
                            s.config().saveProfileAs(name);
                            src(c).success("Saved and switched to profile " + name);
                            return 1;
                        })))
                        .then(literal("load").then(arg("name", StringArgumentType.word()).suggests(profiles).executes(c -> {
                            String name = validName(StringArgumentType.getString(c, "name"));
                            if (!s.config().loadProfile(name)) {
                                throw fail("No profile called " + name);
                            }
                            src(c).success("Loaded profile " + name);
                            return 1;
                        })))
                        .then(literal("list").executes(c -> {
                            for (String p : s.config().listProfiles()) {
                                src(c).info((p.equals(s.config().activeProfile()) ? "* " : "  ") + p);
                            }
                            return 1;
                        }))
                        .then(literal("delete").then(arg("name", StringArgumentType.word()).suggests(profiles).executes(c -> {
                            String name = validName(StringArgumentType.getString(c, "name"));
                            if (!s.config().deleteProfile(name)) {
                                throw fail("No saved profile called " + name);
                            }
                            src(c).success("Deleted profile " + name + "; active: " + s.config().activeProfile());
                            return 1;
                        })))
                        .then(literal("export").then(arg("name", StringArgumentType.word()).executes(c -> {
                            String name = validName(StringArgumentType.getString(c, "name"));
                            src(c).success("Exported to " + s.config().exportProfile(name));
                            return 1;
                        })))
                        .then(literal("import").then(arg("file", StringArgumentType.word()).suggests(exports).executes(c -> {
                            String file = validName(StringArgumentType.getString(c, "file"));
                            return doImport(s, src(c), file, file);
                        }).then(arg("name", StringArgumentType.word()).executes(c -> doImport(s, src(c),
                                validName(StringArgumentType.getString(c, "file")),
                                validName(StringArgumentType.getString(c, "name"))))))));
    }

    private static int doImport(CommandServices s, CommandSource out, String file, String name) throws CommandSyntaxException {
        String err = s.config().importProfile(file, name);
        if (err != null) {
            throw fail(err);
        }
        out.success("Imported " + file + " as profile " + name + " (" + PREFIX + "config load " + name + " to use it)");
        return 1;
    }

    private static String validName(String name) throws CommandSyntaxException {
        if (!wrock.config.ConfigManager.isValidName(name)) {
            throw fail("Invalid name '" + name + "' (1-32 letters, digits, _ or -)");
        }
        return name;
    }

    // ------------------------------------------------------------------ friends, macros, waypoints

    private static void registerSocial(CommandManager cm, CommandServices s, SuggestionProvider<CommandSource> keys) {
        SuggestionProvider<CommandSource> online = suggest(c -> s.env().onlinePlayers());
        SuggestionProvider<CommandSource> friendNames = suggest(c -> s.friends().all());
        cm.register(new CommandManager.CommandInfo("friend", "friend add <name> | remove <name> | list | clear",
                        "Friends are never targeted by combat modules", List.of("f")),
                literal("friend")
                        .then(literal("add").then(arg("name", StringArgumentType.word()).suggests(online).executes(c -> {
                            String n = StringArgumentType.getString(c, "name");
                            if (!s.friends().add(n)) {
                                throw fail(s.friends().isFriend(n) ? n + " is already a friend" : "Invalid player name '" + n + "'");
                            }
                            src(c).success("Added friend " + n);
                            return 1;
                        })))
                        .then(literal("remove").then(arg("name", StringArgumentType.word()).suggests(friendNames).executes(c -> {
                            String n = StringArgumentType.getString(c, "name");
                            if (!s.friends().remove(n)) {
                                throw fail(n + " isn't a friend");
                            }
                            src(c).success("Removed friend " + n);
                            return 1;
                        })))
                        .then(literal("list").executes(c -> {
                            Collection<String> all = s.friends().all();
                            src(c).info(all.isEmpty() ? "No friends yet" : "Friends (" + all.size() + "): " + String.join(", ", all));
                            return 1;
                        }))
                        .then(literal("clear").executes(c -> {
                            s.friends().clear();
                            src(c).success("Friends list cleared");
                            return 1;
                        })));

        cm.register(new CommandManager.CommandInfo("macro", "macro add <key> <line> | remove <key> | list | clear",
                        "Key macros: .commands, /server commands or chat lines", List.of()),
                literal("macro")
                        .then(literal("add").then(arg("key", StringArgumentType.word()).suggests(keys)
                                .then(arg("line", StringArgumentType.greedyString()).executes(c -> {
                                    int key = key(StringArgumentType.getString(c, "key"));
                                    String err = s.macros().addLine(key, StringArgumentType.getString(c, "line"));
                                    if (err != null) {
                                        throw fail(err);
                                    }
                                    src(c).success("Macro " + KeyNames.name(key) + " now has " + s.macros().get(key).size() + " line(s)");
                                    return 1;
                                }))))
                        .then(literal("remove").then(arg("key", StringArgumentType.word())
                                .suggests(suggest(c -> s.macros().all().keySet().stream().map(KeyNames::name).toList()))
                                .executes(c -> {
                                    int key = key(StringArgumentType.getString(c, "key"));
                                    if (!s.macros().remove(key)) {
                                        throw fail("No macro on " + KeyNames.name(key));
                                    }
                                    src(c).success("Removed macro " + KeyNames.name(key));
                                    return 1;
                                })))
                        .then(literal("list").executes(c -> {
                            if (s.macros().all().isEmpty()) {
                                src(c).info("No macros");
                            }
                            for (Map.Entry<Integer, List<String>> e : s.macros().all().entrySet()) {
                                src(c).info(KeyNames.name(e.getKey()) + ": " + String.join(" | ", e.getValue()));
                            }
                            return 1;
                        }))
                        .then(literal("clear").executes(c -> {
                            s.macros().clear();
                            src(c).success("All macros removed");
                            return 1;
                        })));

        SuggestionProvider<CommandSource> waypointNames = suggest(c -> {
            String world = s.env().worldKey();
            return world == null ? List.of() : s.waypoints().forWorld(world).stream().map(Waypoint::name).toList();
        });
        cm.register(new CommandManager.CommandInfo("waypoint", "waypoint add <name> [x y z] | remove <name> | list",
                        "Waypoints for the current world", List.of("wp")),
                literal("waypoint")
                        .then(literal("add").then(arg("name", StringArgumentType.word()).executes(c -> {
                            int[] pos = s.env().blockPos();
                            if (pos == null) {
                                throw fail("Join a world first");
                            }
                            return addWaypoint(s, src(c), StringArgumentType.getString(c, "name"), pos[0], pos[1], pos[2]);
                        }).then(arg("x", IntegerArgumentType.integer(-30_000_000, 30_000_000))
                                .then(arg("y", IntegerArgumentType.integer(-2048, 2048))
                                        .then(arg("z", IntegerArgumentType.integer(-30_000_000, 30_000_000)).executes(c ->
                                                addWaypoint(s, src(c), StringArgumentType.getString(c, "name"),
                                                        IntegerArgumentType.getInteger(c, "x"),
                                                        IntegerArgumentType.getInteger(c, "y"),
                                                        IntegerArgumentType.getInteger(c, "z"))))))))
                        .then(literal("remove").then(arg("name", StringArgumentType.word()).suggests(waypointNames).executes(c -> {
                            String world = requireWorld(s);
                            String n = StringArgumentType.getString(c, "name");
                            if (!s.waypoints().remove(world, n)) {
                                throw fail("No waypoint called " + n + " in this world");
                            }
                            src(c).success("Removed waypoint " + n);
                            return 1;
                        })))
                        .then(literal("list").executes(c -> {
                            List<Waypoint> list = s.waypoints().forWorld(requireWorld(s));
                            if (list.isEmpty()) {
                                src(c).info("No waypoints in this world");
                            }
                            for (Waypoint w : list) {
                                src(c).info(w.name() + ": " + w.x() + " " + w.y() + " " + w.z() + " (" + w.dimension() + ")");
                            }
                            return 1;
                        })));
    }

    private static int key(String text) throws CommandSyntaxException {
        int k = KeyNames.parse(text);
        if (k == Integer.MIN_VALUE || k == KeybindSetting.UNBOUND) {
            throw fail("Unknown key '" + text + "'");
        }
        return k;
    }

    private static String requireWorld(CommandServices s) throws CommandSyntaxException {
        String world = s.env().worldKey();
        if (world == null) {
            throw fail("Join a world first");
        }
        return world;
    }

    private static int addWaypoint(CommandServices s, CommandSource out, String name, int x, int y, int z) throws CommandSyntaxException {
        String world = requireWorld(s);
        Waypoint w = s.waypoints().add(name, world, s.env().dimension(), x, y, z);
        if (w == null) {
            throw fail(wrock.core.social.WaypointManager.isValidName(name)
                    ? "A waypoint called " + name + " already exists here"
                    : "Invalid name '" + name + "' (1-32 letters, digits, _ or -)");
        }
        out.success("Waypoint " + name + " at " + x + " " + y + " " + z);
        return 1;
    }

    // ------------------------------------------------------------------ whitelist, panic, help

    private static void registerSystem(CommandManager cm, CommandServices s) {
        cm.register(new CommandManager.CommandInfo("whitelist", "whitelist add <address> | remove <address> | list",
                        "Servers you own where cheat modules may run", List.of()),
                literal("whitelist")
                        .then(literal("add").then(arg("address", StringArgumentType.greedyString())
                                .suggests(suggest(c -> s.env().serverAddress() == null ? List.of() : List.of(s.env().serverAddress())))
                                .executes(c -> {
                                    String added = s.whitelist().add(StringArgumentType.getString(c, "address").trim());
                                    if (added == null) {
                                        throw fail("Invalid or already whitelisted address");
                                    }
                                    src(c).success("Whitelisted " + added + ". Only add servers you own or run.");
                                    return 1;
                                })))
                        .then(literal("remove").then(arg("address", StringArgumentType.greedyString())
                                .suggests(suggest(c -> s.whitelist().entries()))
                                .executes(c -> {
                                    String a = StringArgumentType.getString(c, "address").trim();
                                    if (!s.whitelist().remove(a)) {
                                        throw fail(a + " isn't whitelisted");
                                    }
                                    src(c).success("Removed " + a + " from the whitelist");
                                    return 1;
                                })))
                        .then(literal("list").executes(c -> {
                            List<String> e = s.whitelist().entries();
                            src(c).info(e.isEmpty() ? "Whitelist is empty" : "Whitelisted: " + String.join(", ", e));
                            return 1;
                        })));

        cm.register(new CommandManager.CommandInfo("panic", "panic", "Disables every module and closes Wrock screens", List.of()),
                literal("panic").executes(c -> {
                    s.panic().run();
                    src(c).success("Panic: everything disabled");
                    return 1;
                }));

        cm.register(new CommandManager.CommandInfo("help", "help [command]", "Lists commands", List.of("?")),
                literal("help").executes(c -> {
                    src(c).info("Wrock commands (prefix " + PREFIX + "):");
                    for (CommandManager.CommandInfo i : cm.commands()) {
                        src(c).info("  " + PREFIX + i.name() + " - " + i.description());
                    }
                    return 1;
                }).then(arg("command", StringArgumentType.word())
                        .suggests(suggest(c -> cm.commands().stream().map(CommandManager.CommandInfo::name).toList()))
                        .executes(c -> {
                            String n = StringArgumentType.getString(c, "command");
                            CommandManager.CommandInfo i = cm.commands().stream()
                                    .filter(x -> x.name().equalsIgnoreCase(n) || x.aliases().contains(n.toLowerCase(Locale.ROOT)))
                                    .findFirst().orElseThrow(() -> fail("No command called " + n));
                            src(c).info(PREFIX + i.usage());
                            src(c).info("  " + i.description() + (i.aliases().isEmpty() ? "" : "  (aliases: " + String.join(", ", i.aliases()) + ")"));
                            return 1;
                        })));
    }
}
