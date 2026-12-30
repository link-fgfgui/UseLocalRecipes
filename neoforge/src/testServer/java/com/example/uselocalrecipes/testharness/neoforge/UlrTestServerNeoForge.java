package com.example.uselocalrecipes.testharness.neoforge;

import com.example.uselocalrecipes.testharness.TestRecipeSyncState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.payload.RecipeContentPayload;

/**
 * Test-only NeoForge server mod that controls recipe sync packets for Use Local Recipes verification.
 * Strictly excluded from production jars.
 */
@Mod("ulr_test_server")
public final class UlrTestServerNeoForge {

    public UlrTestServerNeoForge(IEventBus modEventBus) {
        TestRecipeSyncState.reloadModeFileIfPresent();

        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                TestRecipeSyncState.registerCommands(event.getDispatcher(), UlrTestServerNeoForge::sendPayload));

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MinecraftServer server = player.level().getServer();
                if (server != null) {
                    TestRecipeSyncState.onPlayerJoin(player, server, UlrTestServerNeoForge::sendPayload);
                }
            }
        });

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                TestRecipeSyncState.onPlayerDisconnect(player);
            }
        });

        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) ->
                TestRecipeSyncState.onServerTick(event.getServer(), UlrTestServerNeoForge::sendPayload));

        TestRecipeSyncState.LOG.info("[ULRTest] NeoForge test server recipe-sync controller ready (mode={}, delayTicks={})",
                TestRecipeSyncState.getMode(), TestRecipeSyncState.getDelayTicks());
    }

    private static void sendPayload(ServerPlayer player, TestRecipeSyncState.SyncPayload payload) {
        PacketDistributor.sendToPlayer(player, new RecipeContentPayload(payload.recipeTypes(), payload.recipes()));
    }
}
