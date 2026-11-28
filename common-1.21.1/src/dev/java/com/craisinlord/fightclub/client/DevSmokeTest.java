package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.combat.CombatPlatform;
import com.craisinlord.fightclub.combat.CombatWeapons;
import com.craisinlord.fightclub.compat.EmfCompat;
import com.craisinlord.fightclub.compat.VanillaBackportCompat;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

public final class DevSmokeTest {
    private static final String TRIGGER = "fc_smoketest", WORLD = "fc_smoketest", RESULTS = "fc_smoketest_results.txt";
    private static final TreeMap<Integer, Runnable> STEPS = new TreeMap<>();
    private static final List<String> LINES = new ArrayList<>();
    private static Boolean enabled;
    private static boolean worldRequested, scheduled;
    private static int tick, passed, failed;

    private DevSmokeTest() {}

    public static void tick(Minecraft mc) {
        if (enabled == null) enabled = new File(mc.gameDirectory, TRIGGER).isFile();
        if (!enabled) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.level != null && mc.screen != null) mc.setScreen(null);
        if (mc.level == null || mc.player == null) {
            if (!worldRequested && mc.screen instanceof TitleScreen) {
                worldRequested = true;
                deleteTree(new File(mc.gameDirectory, "saves/" + WORLD));
                LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261125L, false, false),
                        registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), mc.screen);
            }
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) return;
        if (!scheduled) {
            scheduled = true;
            schedule(mc, server);
        }
        tick++;
        mc.player.setXRot(-60.0F);
        Runnable step = STEPS.remove(tick);
        if (step == null) return;
        try {
            step.run();
        } catch (RuntimeException exception) {
            fail("step at tick " + tick + " threw " + exception);
            FightClub.LOGGER.error("SMOKE", exception);
        }
    }

    private static void schedule(Minecraft mc, MinecraftServer server) {
        int t = 40;
        STEPS.put(t, () -> {
            log("mods: ante=" + loaded("ante") + " vanillabackport=" + loaded("vanillabackport") + " emf=" + loaded(EmfCompat.MOD_ID));
            checkAnvil();
            checkLegacyConfig(mc);
            checkCopper(server);
            checkEmfBinding();
        });

        Item spear = spear();
        Item dagger = item("fight_club:iron_dagger");

        t = loyaltyPhase(t + 10, server, spear, dagger);

        t = chargePhase(mc, server, t + 20, "spear, throwing off, right-click", spear, Map.of(CombatConfig.SPEAR_THROWING, "false"), true, true, true);
        t = chargePhase(mc, server, t + 60, "spear, throwing off, left-click", spear, Map.of(CombatConfig.SPEAR_THROWING, "false"), false, false, true);
        t = chargePhase(mc, server, t + 60, "spear, throwing on, left-click", spear, Map.of(CombatConfig.SPEAR_THROWING, "true"), false, true, false);
        t = chargePhase(mc, server, t + 60, "spear, throwing on, right-click", spear, Map.of(CombatConfig.SPEAR_THROWING, "true"), true, false, false);
        t = chargePhase(mc, server, t + 60, "dagger, throwing off, right-click", dagger, Map.of(CombatConfig.DAGGER_THROWING, "false"), true, true, true);
        t = chargePhase(mc, server, t + 60, "dagger, throwing on, left-click", dagger, Map.of(CombatConfig.DAGGER_THROWING, "true"), false, true, false);
        t = chargePhase(mc, server, t + 60, "trident ignores throwing toggles, left-click", Items.TRIDENT,
                Map.of(CombatConfig.SPEAR_THROWING, "false", CombatConfig.DAGGER_THROWING, "false"), false, true, false);

        t = tooltipPhase(mc, server, t + 60, dagger);
        t = emfPosePhase(mc, server, t + 20);

        STEPS.put(t + 20, () -> {
            CombatConfig.applySynced(Map.of(CombatConfig.SPEAR_THROWING, "true", CombatConfig.DAGGER_THROWING, "true"));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            log("SUMMARY passed=" + passed + " failed=" + failed);
            writeResults(mc);
            mc.stop();
        });
    }

    private static void checkAnvil() {
        boolean hooked = Arrays.stream(AnvilMenu.class.getDeclaredMethods()).anyMatch(method -> method.getName().contains("fightClub$noTooExpensive"));
        expect("anvil mixin " + (loaded("ante") ? "skipped because ante is installed" : "applied without ante"), hooked != loaded("ante"));
    }

    private static void checkLegacyConfig(Minecraft mc) {
        Path real = mc.gameDirectory.toPath().resolve("config");
        Path temp = null;
        try {
            temp = Files.createTempDirectory("fc_smoke_config");
            Files.writeString(temp.resolve("fight_club.toml"), "[gameplay]\nweapon_throwing = false\n", StandardCharsets.UTF_8);
            CombatConfig.load(temp);
            expect("legacy weapon_throwing=false turns off spear_throwing", !CombatConfig.enabled(CombatConfig.SPEAR_THROWING));
            expect("legacy weapon_throwing=false turns off dagger_throwing", !CombatConfig.enabled(CombatConfig.DAGGER_THROWING));
            String saved = Files.readString(temp.resolve("fight_club.toml"), StandardCharsets.UTF_8);
            expect("rewritten config has spear_throwing and dagger_throwing and drops weapon_throwing",
                    saved.contains("spear_throwing = false") && saved.contains("dagger_throwing = false") && !saved.contains("weapon_throwing"));
        } catch (IOException exception) {
            fail("legacy config test couldn't write a temp config: " + exception);
        } finally {
            CombatConfig.load(real);
            if (temp != null) deleteTree(temp.toFile());
        }
    }

    private static void checkCopper(MinecraftServer server) {
        boolean backport = loaded("vanillabackport");
        Item copperDagger = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("fight_club:copper_dagger")).orElse(null);
        Item copperLongsword = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("fight_club:copper_longsword")).orElse(null);
        expect("copper spear is never a Fight Club item", !BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("fight_club:copper_spear")));
        if (!backport) {
            expect("copper dagger and longsword are not registered without Vanilla Backport", copperDagger == null && copperLongsword == null);
            expect("copper dagger recipe is not loaded without Vanilla Backport", !recipe(server, "fight_club:copper_dagger"));
            return;
        }
        expect("copper dagger and longsword are registered with Vanilla Backport", copperDagger != null && copperLongsword != null);
        if (copperDagger == null) return;
        boolean toolset = VanillaBackportCompat.copperToolset();
        log("vanilla backport has_copper_toolset=" + toolset);
        expect("copper dagger hidden matches has_copper_toolset", CombatWeapons.isHidden(copperDagger) == !toolset);
        expect("copper dagger recipe present matches has_copper_toolset", recipe(server, "fight_club:copper_dagger") == toolset);
        expect("copper longsword recipe present matches has_copper_toolset", recipe(server, "fight_club:copper_longsword") == toolset);
    }

    private static void checkEmfBinding() {
        if (!loaded(EmfCompat.MOD_ID)) {
            expect("EMF compat stays off without EMF", !EmfCompat.isLoaded());
            return;
        }
        expect("EMF compat binds to the EMF animation API", EmfCompat.isLoaded());
    }

    private static int loyaltyPhase(int t, MinecraftServer server, Item spear, Item dagger) {
        STEPS.put(t, () -> {
            Holder<Enchantment> loyalty = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.LOYALTY);
            CombatConfig.applySynced(Map.of(CombatConfig.SPEAR_THROWING, "true", CombatConfig.DAGGER_THROWING, "true"));
            expect("loyalty applies to spear with spear_throwing on", loyalty.value().canEnchant(new ItemStack(spear)));
            expect("loyalty applies to dagger with dagger_throwing on", loyalty.value().canEnchant(new ItemStack(dagger)));
            CombatConfig.applySynced(Map.of(CombatConfig.SPEAR_THROWING, "false", CombatConfig.DAGGER_THROWING, "true"));
            expect("loyalty blocked on spear with spear_throwing off", !loyalty.value().canEnchant(new ItemStack(spear)));
            expect("loyalty still applies to dagger when only spear_throwing is off", loyalty.value().canEnchant(new ItemStack(dagger)));
            CombatConfig.applySynced(Map.of(CombatConfig.SPEAR_THROWING, "true", CombatConfig.DAGGER_THROWING, "false"));
            expect("loyalty blocked on dagger with dagger_throwing off", !loyalty.value().canEnchant(new ItemStack(dagger)));
            expect("loyalty still on trident", loyalty.value().canEnchant(new ItemStack(Items.TRIDENT)));
            expect("loyalty never on longsword", !loyalty.value().canEnchant(new ItemStack(item("fight_club:iron_longsword"))));
            CombatConfig.applySynced(Map.of(CombatConfig.SPEAR_THROWING, "true", CombatConfig.DAGGER_THROWING, "true"));
        });
        return t;
    }

    private static int chargePhase(Minecraft mc, MinecraftServer server, int t, String name, Item item, Map<String, String> config,
                                   boolean useKey, boolean expectCharge, boolean expectUseCharging) {
        STEPS.put(t, () -> {
            CombatConfig.applySynced(config);
            hold(server, item);
        });
        STEPS.put(t += 10, () -> expect(name + ": charges with " + (expectUseCharging ? "right-click" : "left-click"),
                CombatInputClient.chargesWithUse(mc.player.getMainHandItem()) == expectUseCharging));
        STEPS.put(t += 1, () -> press(key(mc, useKey), true));
        BooleanSupplier charging = CombatInputClient::isCharging;
        STEPS.put(t += 14, () -> expect(name + ": " + (expectCharge ? "starts" : "does not start") + " a charge", charging.getAsBoolean() == expectCharge));
        STEPS.put(t += 1, () -> press(key(mc, useKey), false));
        STEPS.put(t += 6, () -> expect(name + ": charge ends after release", !charging.getAsBoolean()));
        return t;
    }

    private static int tooltipPhase(Minecraft mc, MinecraftServer server, int t, Item dagger) {
        STEPS.put(t, () -> {
            CombatConfig.applySynced(Map.of(CombatConfig.DAGGER_THROWING, "false"));
            String off = tooltip(mc, new ItemStack(dagger));
            expect("dagger tooltip says right-click to pounce when throwing is off", off.contains("Hold right-click to pounce") && !off.contains("Right-click to throw"));
            CombatConfig.applySynced(Map.of(CombatConfig.DAGGER_THROWING, "true"));
            String on = tooltip(mc, new ItemStack(dagger));
            expect("dagger tooltip says hold to pounce and right-click to throw when throwing is on", on.contains("Hold to pounce") && on.contains("Right-click to throw"));
        });
        return t;
    }

    private static int emfPosePhase(Minecraft mc, MinecraftServer server, int t) {
        STEPS.put(t, () -> {
            hold(server, item("fight_club:iron_longsword"));
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        STEPS.put(t += 20, () -> mc.player.swing(InteractionHand.MAIN_HAND));
        STEPS.put(t += 20, () -> {
            if (loaded(EmfCompat.MOD_ID)) expect("EMF pause/resume ran through a longsword pose without disabling itself", EmfCompat.isLoaded());
            else log("skip EMF pose check: EMF not installed");
        });
        return t;
    }

    private static void hold(MinecraftServer server, Item item) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getCooldowns().removeCooldown(item);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        });
    }

    private static KeyMapping key(Minecraft mc, boolean useKey) {
        return useKey ? mc.options.keyUse : mc.options.keyAttack;
    }

    private static void press(KeyMapping key, boolean down) {
        if (down) KeyMapping.click(key.getDefaultKey());
        KeyMapping.set(key.getDefaultKey(), down);
    }

    private static String tooltip(Minecraft mc, ItemStack stack) {
        return stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream()
                .map(Component::getString).collect(Collectors.joining(" | "));
    }

    private static boolean recipe(MinecraftServer server, String id) {
        return server.getRecipeManager().byKey(ResourceLocation.parse(id)).isPresent();
    }

    private static Item spear() {
        return CombatWeapons.registersOwn("iron", "spear") ? item("fight_club:iron_spear") : CombatWeapons.backportSpear("iron");
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static boolean loaded(String modId) {
        return CombatPlatform.isModLoaded(modId);
    }

    private static void expect(String name, boolean ok) {
        if (ok) {
            passed++;
            log("PASS " + name);
        } else {
            fail(name);
        }
    }

    private static void fail(String name) {
        failed++;
        log("FAIL " + name);
    }

    private static void log(String message) {
        LINES.add(message);
        FightClub.LOGGER.info("SMOKE {}", message);
    }

    private static void writeResults(Minecraft mc) {
        try {
            Files.write(mc.gameDirectory.toPath().resolve(RESULTS), LINES, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            FightClub.LOGGER.error("SMOKE couldn't write results", exception);
        }
    }

    private static void deleteTree(File file) {
        if (!file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }
}
