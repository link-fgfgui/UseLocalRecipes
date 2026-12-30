package com.example.uselocalrecipes.testharness;

import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared server-side recipe sync controller for Use Local Recipes integration testing.
 *
 * <p>Controls what recipes are sent to joining clients across four test modes:
 * <ul>
 *   <li>{@code A}: Block recipe sync (send nothing on join).</li>
 *   <li>{@code A_EMPTY}: Send an empty recipe sync payload on join.</li>
 *   <li>{@code B}: Delay full recipe sync by {@code delayTicks} (default 120 ticks, &gt; 60).</li>
 *   <li>{@code C}: Partial sync containing only {@code minecraft:crafting} with a custom-output
 *       {@code minecraft:oak_planks} (8x planks from 1 oak log) plus {@code minecraft:stick} and
 *       {@code minecraft:crafting_table}.</li>
 *   <li>{@code D}: Standard full sync of all server recipes immediately on join.</li>
 * </ul>
 *
 * <p>Configurable via {@code /ulrtest}, system properties {@code -Dulrtest.mode} / {@code -Dulrtest.delay},
 * or {@code ulrtest-mode.txt} in the server run directory (re-read automatically on player join).
 */
public final class TestRecipeSyncState {

    public static final Logger LOG = LoggerFactory.getLogger("ULRTestServer");
    public static final Path MODE_FILE = Path.of("ulrtest-mode.txt");

    private static final Identifier OAK_PLANKS_ID = Identifier.withDefaultNamespace("oak_planks");
    private static final Identifier STICK_ID = Identifier.withDefaultNamespace("stick");
    private static final Identifier CRAFTING_TABLE_ID = Identifier.withDefaultNamespace("crafting_table");

    public enum SyncMode {
        A,
        A_EMPTY,
        B,
        C,
        D;

        public static SyncMode parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return A;
            }
            return switch (raw.trim().toUpperCase(Locale.ROOT)) {
                case "A", "BLOCK", "NONE" -> A;
                case "A_EMPTY", "EMPTY" -> A_EMPTY;
                case "B", "DELAY", "DELAYED" -> B;
                case "C", "PARTIAL" -> C;
                case "D", "FULL", "STANDARD" -> D;
                default -> throw new IllegalArgumentException("Unknown mode '" + raw + "'. Expected A, A_EMPTY, B, C, or D.");
            };
        }
    }

    public record SyncPayload(Set<RecipeType<?>> recipeTypes, List<RecipeHolder<?>> recipes, String label) {
    }

    private static final class PendingSend {
        int ticksRemaining;
        final SyncMode mode;

        PendingSend(int ticksRemaining, SyncMode mode) {
            this.ticksRemaining = ticksRemaining;
            this.mode = mode;
        }
    }

    private static SyncMode currentMode = readInitialMode();
    private static int delayTicks = readInitialDelay();
    private static final Map<UUID, PendingSend> pendingSends = new HashMap<>();

    private TestRecipeSyncState() {
    }

    private static SyncMode readInitialMode() {
        String prop = System.getProperty("ulrtest.mode");
        if (prop != null && !prop.isBlank()) {
            try {
                return SyncMode.parse(prop);
            } catch (IllegalArgumentException e) {
                LOG.warn("[ULRTest] Invalid -Dulrtest.mode='{}', defaulting to A", prop);
            }
        }
        return SyncMode.A;
    }

    private static int readInitialDelay() {
        String prop = System.getProperty("ulrtest.delay");
        if (prop != null && !prop.isBlank()) {
            try {
                return Math.max(1, Integer.parseInt(prop.trim()));
            } catch (NumberFormatException e) {
                LOG.warn("[ULRTest] Invalid -Dulrtest.delay='{}', defaulting to 120", prop);
            }
        }
        return 120;
    }

    public static synchronized SyncMode getMode() {
        return currentMode;
    }

    public static synchronized int getDelayTicks() {
        return delayTicks;
    }

    public static synchronized void setMode(SyncMode mode, Integer newDelayTicks) {
        currentMode = mode;
        if (newDelayTicks != null) {
            delayTicks = Math.max(1, newDelayTicks);
        }
        LOG.info("[ULRTest] Mode set to {} (delayTicks={})", currentMode, delayTicks);
    }

    /** Re-reads {@code ulrtest-mode.txt} if present in the server working directory. Format: {@code <MODE> [delayTicks]}. */
    public static synchronized void reloadModeFileIfPresent() {
        if (!Files.isRegularFile(MODE_FILE)) {
            return;
        }
        try {
            String text = Files.readString(MODE_FILE, StandardCharsets.UTF_8).trim();
            if (text.isEmpty()) {
                return;
            }
            String firstLine = text.lines().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#")).findFirst().orElse("");
            if (firstLine.isEmpty()) {
                return;
            }
            String[] parts = firstLine.split("\\s+");
            SyncMode parsed = SyncMode.parse(parts[0]);
            Integer parsedDelay = parts.length >= 2 ? Integer.parseInt(parts[1]) : null;
            if (parsed != currentMode || (parsedDelay != null && Math.max(1, parsedDelay) != delayTicks)) {
                setMode(parsed, parsedDelay);
                LOG.info("[ULRTest] Reloaded mode from {}: mode={}, delayTicks={}", MODE_FILE.toAbsolutePath(), currentMode, delayTicks);
            }
        } catch (IOException | IllegalArgumentException e) {
            LOG.warn("[ULRTest] Failed to read {}: {}", MODE_FILE.toAbsolutePath(), e.getMessage());
        }
    }

    public static synchronized void onPlayerJoin(ServerPlayer player, MinecraftServer server,
                                                 BiConsumer<ServerPlayer, SyncPayload> sender) {
        reloadModeFileIfPresent();
        pendingSends.remove(player.getUUID());
        SyncMode mode = currentMode;
        int tick = server.getTickCount();
        String playerName = player.getName().getString();

        switch (mode) {
            case A -> LOG.info("[ULRTest] tick={} player={} mode=A: blocking recipe sync (sending nothing)", tick, playerName);
            case A_EMPTY -> {
                SyncPayload empty = new SyncPayload(Set.of(), List.of(), "A_EMPTY");
                LOG.info("[ULRTest] tick={} player={} mode=A_EMPTY: sending empty recipe payload (0 recipes, 0 types)", tick, playerName);
                sender.accept(player, empty);
            }
            case B -> {
                pendingSends.put(player.getUUID(), new PendingSend(delayTicks, SyncMode.B));
                LOG.info("[ULRTest] tick={} player={} mode=B: scheduled full recipe sync in {} ticks", tick, playerName, delayTicks);
            }
            case C -> {
                SyncPayload partial = buildModeCPayload(server);
                logPayload(tick, playerName, "C", partial);
                sender.accept(player, partial);
            }
            case D -> {
                SyncPayload full = buildFullPayload(server, "D");
                logPayload(tick, playerName, "D", full);
                sender.accept(player, full);
            }
        }
    }

    public static synchronized void onPlayerDisconnect(ServerPlayer player) {
        if (pendingSends.remove(player.getUUID()) != null) {
            LOG.info("[ULRTest] Cancelled pending delayed sync for disconnected player {}", player.getName().getString());
        }
    }

    public static synchronized void onServerTick(MinecraftServer server, BiConsumer<ServerPlayer, SyncPayload> sender) {
        if (pendingSends.isEmpty()) {
            return;
        }
        List<UUID> ready = new ArrayList<>();
        for (Map.Entry<UUID, PendingSend> entry : pendingSends.entrySet()) {
            entry.getValue().ticksRemaining--;
            if (entry.getValue().ticksRemaining <= 0) {
                ready.add(entry.getKey());
            }
        }
        for (UUID uuid : ready) {
            pendingSends.remove(uuid);
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                continue;
            }
            SyncPayload full = buildFullPayload(server, "B(delayed)");
            logPayload(server.getTickCount(), player.getName().getString(), "B(delayed)", full);
            sender.accept(player, full);
        }
    }

    public static SyncPayload buildModeCPayload(MinecraftServer server) {
        List<RecipeHolder<?>> selected = new ArrayList<>();

        // 1. Same-ID custom-output recipe: minecraft:oak_planks -> 8x oak_planks (vanilla is 4x).
        ResourceKey<Recipe<?>> oakPlanksKey = ResourceKey.create(Registries.RECIPE, OAK_PLANKS_ID);
        ShapelessRecipe customOakPlanks = new ShapelessRecipe(
                new Recipe.CommonInfo(true),
                new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.BUILDING, "planks"),
                new ItemStackTemplate(Items.OAK_PLANKS, 8),
                List.of(Ingredient.of(Items.OAK_LOG)));
        selected.add(new RecipeHolder<>(oakPlanksKey, customOakPlanks));

        // 2. Include two standard crafting recipes (stick, crafting_table) while omitting all other crafting
        //    recipes and omitting smelting/blasting/smoking/campfire_cooking/stonecutting/smithing entirely.
        for (Identifier wanted : List.of(STICK_ID, CRAFTING_TABLE_ID)) {
            server.getRecipeManager()
                    .byKey(ResourceKey.create(Registries.RECIPE, wanted))
                    .ifPresent(selected::add);
        }

        return new SyncPayload(Set.of(RecipeType.CRAFTING), List.copyOf(selected), "C");
    }

    public static SyncPayload buildFullPayload(MinecraftServer server, String label) {
        Collection<RecipeHolder<?>> all = server.getRecipeManager().getRecipes();
        List<RecipeHolder<?>> sorted = all.stream()
                .sorted(Comparator.comparing(holder -> holder.id().identifier()))
                .toList();
        Set<RecipeType<?>> types = sorted.stream()
                .map(holder -> holder.value().getType())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return new SyncPayload(Set.copyOf(types), sorted, label);
    }

    private static void logPayload(int tick, String playerName, String modeLabel, SyncPayload payload) {
        String typesStr = payload.recipeTypes().stream()
                .map(type -> {
                    Identifier key = BuiltInRegistries.RECIPE_TYPE.getKey(type);
                    return key != null ? key.toString() : type.toString();
                })
                .sorted()
                .collect(Collectors.joining(", "));
        String sampleIds = payload.recipes().stream()
                .limit(10)
                .map(h -> h.id().identifier().toString())
                .collect(Collectors.joining(", "));
        LOG.info("[ULRTest] tick={} player={} mode={}: sending {} recipes of {} type(s) [{}]; sample ids=[{}]",
                tick, playerName, modeLabel, payload.recipes().size(), payload.recipeTypes().size(), typesStr, sampleIds);
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher,
                                        BiConsumer<ServerPlayer, SyncPayload> sender) {
        dispatcher.register(Commands.literal("ulrtest")
                .then(Commands.literal("status").executes(ctx -> {
                    String msg = String.format("[ULRTest] mode=%s delayTicks=%d pendingDelayed=%d modeFile=%s",
                            getMode(), getDelayTicks(), pendingSends.size(), Files.isRegularFile(MODE_FILE));
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    LOG.info("{}", msg);
                    return 1;
                }))
                .then(Commands.literal("reload").executes(ctx -> {
                    reloadModeFileIfPresent();
                    String msg = String.format("[ULRTest] Active mode=%s delayTicks=%d", getMode(), getDelayTicks());
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                }))
                .then(Commands.literal("mode")
                        .then(Commands.argument("mode", StringArgument.word())
                                .executes(ctx -> applyModeCommand(ctx.getSource(), StringArgument.getString(ctx, "mode"), null))
                                .then(Commands.argument("delayTicks", IntegerArgument.integer(1, 24000))
                                        .executes(ctx -> applyModeCommand(
                                                ctx.getSource(),
                                                StringArgument.getString(ctx, "mode"),
                                                IntegerArgument.getInteger(ctx, "delayTicks"))))))
                .then(Commands.literal("resend").executes(ctx -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    int count = 0;
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        onPlayerJoin(player, server, sender);
                        count++;
                    }
                    final int sentCount = count;
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "[ULRTest] Triggered mode " + getMode() + " sync for " + sentCount + " online player(s)"), true);
                    return sentCount;
                })));
    }

    private static int applyModeCommand(CommandSourceStack source, String rawMode, Integer newDelay) {
        try {
            SyncMode parsed = SyncMode.parse(rawMode);
            setMode(parsed, newDelay);
            source.sendSuccess(() -> Component.literal(
                    "[ULRTest] Set mode=" + getMode() + " delayTicks=" + getDelayTicks()), true);
            return 1;
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("[ULRTest] " + e.getMessage()));
            return 0;
        }
    }
}
