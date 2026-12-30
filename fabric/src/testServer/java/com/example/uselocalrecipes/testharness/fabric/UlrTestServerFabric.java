package com.example.uselocalrecipes.testharness.fabric;

import com.example.uselocalrecipes.testharness.TestRecipeSyncState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.impl.recipe.sync.ClientboundRecipeSyncPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * Test-only Fabric server mod that controls recipe sync packets for Use Local Recipes verification.
 * Strictly excluded from production jars.
 */
public final class UlrTestServerFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        TestRecipeSyncState.reloadModeFileIfPresent();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                TestRecipeSyncState.registerCommands(dispatcher, UlrTestServerFabric::sendPayload));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                TestRecipeSyncState.onPlayerJoin(handler.getPlayer(), server, UlrTestServerFabric::sendPayload));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                TestRecipeSyncState.onPlayerDisconnect(handler.getPlayer()));

        ServerTickEvents.END_SERVER_TICK.register(server ->
                TestRecipeSyncState.onServerTick(server, UlrTestServerFabric::sendPayload));

        TestRecipeSyncState.LOG.info("[ULRTest] Fabric test server recipe-sync controller ready (mode={}, delayTicks={})",
                TestRecipeSyncState.getMode(), TestRecipeSyncState.getDelayTicks());
    }

    private static void sendPayload(ServerPlayer player, TestRecipeSyncState.SyncPayload payload) {
        Map<RecipeSerializer<?>, List<RecipeHolder<?>>> bySerializer = new LinkedHashMap<>();
        for (RecipeHolder<?> holder : payload.recipes()) {
            RecipeSerializer<?> serializer = holder.value().getSerializer();
            Identifier serializerId = BuiltInRegistries.RECIPE_SERIALIZER.getKey(serializer);
            if (serializerId == null || !"minecraft".equals(serializerId.getNamespace())) {
                // Only send serializers JEI/vanilla clients mark as synced.
                continue;
            }
            bySerializer.computeIfAbsent(serializer, ignored -> new ArrayList<>()).add(holder);
        }

        List<ClientboundRecipeSyncPayload.Entry> entries = new ArrayList<>(bySerializer.size());
        for (Map.Entry<RecipeSerializer<?>, List<RecipeHolder<?>>> entry : bySerializer.entrySet()) {
            entries.add(new ClientboundRecipeSyncPayload.Entry(entry.getKey(), entry.getValue()));
        }

        ServerPlayNetworking.send(player, new ClientboundRecipeSyncPayload(entries));
    }
}
