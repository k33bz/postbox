package com.k33bz.postbox;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;

import java.util.List;
import java.util.concurrent.ForkJoinPool;

/**
 * Just enough Minecraft for real item stacks: the registries that item components refer to, read
 * from the game's own data. No world, no server, no mods. The mail store holds player items, so
 * "it comes back unchanged" is tested with real ones.
 */
final class TestGame {
    private TestGame() {
    }

    static final HolderLookup.Provider REGISTRIES = boot();

    private static HolderLookup.Provider boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var packs = ServerPacksSource.createVanillaTrustedRepository();
        packs.reload();
        packs.setSelected(List.of("vanilla"));
        try (var data = new MultiPackResourceManager(PackType.SERVER_DATA, packs.openAllSelected())) {
            var layers = RegistryLayer.createRegistryAccess();
            var world = RegistryLayer.values()[1]; // WORLDGEN, called WORLD from 26.3 on
            var tags = TagLoader.loadTagsForExistingRegistries(data, layers.getLayer(RegistryLayer.STATIC));
            var known = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(world), tags);
            // What clients are sent is what item components can name; biomes would need all of worldgen
            var wanted = RegistryDataLoader.SYNCHRONIZED_REGISTRIES.stream()
                    .filter(r -> !r.key().equals(Registries.BIOME)).toList();
            var loaded = RegistryDataLoader.load(data, known, wanted, ForkJoinPool.commonPool()).join();
            tags.forEach(t -> t.apply());
            HolderLookup.Provider all = layers.replaceFrom(world, loaded).compositeAccess();
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all).forEach(c -> c.apply());
            return all;
        }
    }
}
