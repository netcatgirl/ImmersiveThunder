package com.netcatgirl.immersivethunder.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Summons lightning at three distances above the player and checks which thunder sounds the client plays.
 */
public class ImmersiveThunderClientTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("immersivethunder-gametest");
    private static final Identifier VANILLA_THUNDER = Identifier.withDefaultNamespace("entity.lightning_bolt.thunder");
    private static final Identifier VANILLA_IMPACT = Identifier.withDefaultNamespace("entity.lightning_bolt.impact");

    @Override
    public void runTest(ClientGameTestContext context) {
        List<Identifier> played = new CopyOnWriteArrayList<>();
        SoundEventListener listener = (sound, soundEvent, range, loaded) -> played.add(sound.getIdentifier());
        context.runOnClient(client -> client.getSoundManager().addListener(listener));

        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("gamerule spawn_mobs false");

            checkStrike(context, world, played, 20, "thunder_close");
            checkStrike(context, world, played, 115, "thunder_medium");
            checkStrike(context, world, played, 145, "thunder_far");
            context.takeScreenshot("immersivethunder-after-strikes");
        } finally {
            context.runOnClient(client -> client.getSoundManager().removeListener(listener));
        }
    }

    private static void checkStrike(ClientGameTestContext context, TestSingleplayerContext world, List<Identifier> played, int distance, String expectedPath) {
        Identifier expected = Identifier.fromNamespaceAndPath("immersivethunder", expectedPath);
        played.clear();
        // The mod measures the straight-line distance to the player, so strike straight above the player.
        // That keeps the bolt in a chunk the client already has, whatever the test render distance is.
        world.getServer().runCommand("execute as @p at @s run summon minecraft:lightning_bolt ~ ~" + distance + " ~");
        // Medium and far thunder use the vanilla distance delay (distance / 40 seconds), so allow a few seconds.
        context.waitFor(client -> played.contains(expected), 200);
        context.waitTicks(5);
        LOGGER.info("Sounds played for a strike {} blocks away: {}", distance, played);
        check(played.contains(expected), "a strike " + distance + " blocks away plays " + expected);
        check(!played.contains(VANILLA_THUNDER), "a strike " + distance + " blocks away does not play the vanilla thunder");
        check(played.stream().filter(expected::equals).count() == 1, "a strike " + distance + " blocks away plays its thunder once");
        check(played.contains(VANILLA_IMPACT), "a strike " + distance + " blocks away still plays the vanilla impact sound");
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new AssertionError("Check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
