package com.k33bz.postbox;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped advancements, read the way this version of the game reads them. */
class AchievementsTest {

    /** Named here so that the game is ready before the advancement codec is touched. */
    private static final HolderLookup.Provider GAME = TestGame.REGISTRIES;

    private static JsonObject json(String name) throws IOException {
        try (var in = AchievementsTest.class.getResourceAsStream("/data/postbox/advancement/" + name + ".json")) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Advancement load(String name) throws IOException {
        return Advancement.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, GAME), json(name)).getOrThrow();
    }

    @Test
    void everyShippedAdvancementLoads() throws IOException {
        for (String name : Achievements.SHIPPED) {
            assertTrue(load(name).display().isPresent(), name);
        }
        assertTrue(load("root").parent().isEmpty());
        assertEquals("postbox:root", load("pen_pal").parent().orElseThrow().toString());
        assertEquals("postbox:pen_pal", new PenPal("Castle").advancement);
    }

    @Test
    void onlyThePenPalOneIsAnnounced() throws IOException {
        // Sanctuary mails a reward for every advancement that is announced in chat
        assertTrue(json("pen_pal").getAsJsonObject("display").get("announce_to_chat").getAsBoolean());
        assertEquals("goal", json("pen_pal").getAsJsonObject("display").get("frame").getAsString());
        assertFalse(json("root").getAsJsonObject("display").get("announce_to_chat").getAsBoolean());
    }
}
