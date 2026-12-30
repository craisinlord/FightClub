package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.compat.PunchyCompat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.util.TreeMap;

public final class DevPunchyTest {
    private static final String TRIGGER = "fc_punchytest";
    private static Boolean enabled;
    private static String only = "";
    private static boolean worldRequested, scheduled;
    private static int tick;
    private static final TreeMap<Integer, Runnable> STEPS = new TreeMap<>();

    private DevPunchyTest() {}

    public static void tick(Minecraft mc) {
        if (enabled == null) {
            File trigger = new File(mc.gameDirectory, TRIGGER);
            enabled = trigger.isFile();
            if (enabled) {
                try {
                    only = java.nio.file.Files.readString(trigger.toPath()).trim();
                } catch (java.io.IOException e) {
                    only = "";
                }
            }
        }
        if (!enabled) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.level != null && mc.player != null && mc.gui.screen() != null) mc.gui.setScreen(null);
        if (mc.level == null || mc.player == null) {
            if (!worldRequested && mc.gui.screen() instanceof TitleScreen) {
                worldRequested = true;
                LevelSettings settings = new LevelSettings("fc_punchytest_" + System.currentTimeMillis(), GameType.SURVIVAL,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(20261213L, false, false),
                        registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), mc.gui.screen());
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
        Runnable step = STEPS.remove(tick);
        if (step != null) {
            try {
                step.run();
            } catch (RuntimeException e) {
                log("STEP FAILED at tick {}: {}", tick, e.toString());
                FightClub.LOGGER.error("PUNCHYTEST", e);
            }
        }
    }

    private static void schedule(Minecraft mc, MinecraftServer server) {
        int t = 80;
        STEPS.put(t, () -> {
            log("punchy loaded={} ownsFirstPerson={}", PunchyCompat.isLoaded(), PunchyCompat.ownsFirstPerson());
            for (String c : new String[]{"gamerule doDaylightCycle false", "gamerule doMobSpawning false", "time set noon",
                    "weather clear", "effect give @a minecraft:saturation infinite 1 true"}) run(server, c);
        });
        t = scenario(mc, server, t + 20, "trident_throw", "minecraft:trident", 1, true, 25);
        t = scenario(mc, server, t, "trident_attackhold", "minecraft:trident", 1, false, 30);
        t = scenario(mc, server, t, "dagger_throw", "fight_club:iron_dagger", 4, true, 25);
        t = scenario(mc, server, t, "dagger_throw_last", "fight_club:iron_dagger", 1, true, 25);
        t = scenario(mc, server, t, "dagger_charge", "fight_club:iron_dagger", 1, false, 30);
        t = scenario(mc, server, t, "spear_use", "minecraft:iron_spear", 1, true, 30);
        t = scenario(mc, server, t, "spear_charge", "minecraft:iron_spear", 1, false, 30);
        t = scenario(mc, server, t, "longsword_spin", "fight_club:iron_longsword", 1, true, 30);
        t = scenario(mc, server, t, "longsword_attackhold", "fight_club:iron_longsword", 1, false, 30);
        t = swing(mc, server, t, "swing_longsword", "fight_club:iron_longsword");
        t = swing(mc, server, t, "swing_sword", "minecraft:iron_sword");
        t = thirdPerson(mc, server, t, "third_longsword", "fight_club:iron_longsword");
        t = scenario(mc, server, t, "sword_use", "minecraft:iron_sword", 1, true, 20);
        t = scenario(mc, server, t, "mace_charge", "minecraft:mace", 1, false, 30);
        STEPS.put(t + 20, () -> {
            log("DONE");
            mc.stop();
        });
    }

    private static int scenario(Minecraft mc, MinecraftServer server, int t, String name, String item, int count, boolean use, int hold) {
        if (!only.isEmpty() && !name.contains(only)) return t;
        STEPS.put(t, () -> hold(server, item, count));
        STEPS.put(t + 25, () -> look(mc));
        STEPS.put(t + 28, () -> shot(mc, name + "_0idle"));
        KeyMapping key = use ? mc.options.keyUse : mc.options.keyAttack;
        STEPS.put(t + 30, () -> {
            KeyMapping.click(key.getDefaultKey());
            key.setDown(true);
        });
        STEPS.put(t + 33, () -> shot(mc, name + "_1start"));
        STEPS.put(t + 30 + hold / 2, () -> shot(mc, name + "_2mid"));
        STEPS.put(t + 30 + hold - 1, () -> shot(mc, name + "_3full"));
        STEPS.put(t + 30 + hold, () -> key.setDown(false));
        STEPS.put(t + 31 + hold, () -> shot(mc, name + "_4release1"));
        STEPS.put(t + 33 + hold, () -> shot(mc, name + "_5release3"));
        STEPS.put(t + 38 + hold, () -> shot(mc, name + "_6release8"));
        STEPS.put(t + 55 + hold, () -> shot(mc, name + "_7after"));
        return t + 70 + hold;
    }

    private static int swing(Minecraft mc, MinecraftServer server, int t, String name, String item) {
        if (!only.isEmpty() && !name.contains(only)) return t;
        STEPS.put(t, () -> hold(server, item, 1));
        STEPS.put(t + 25, () -> look(mc));
        STEPS.put(t + 28, () -> shot(mc, name + "_0idle"));
        STEPS.put(t + 30, () -> KeyMapping.click(mc.options.keyAttack.getDefaultKey()));
        STEPS.put(t + 32, () -> shot(mc, name + "_1"));
        STEPS.put(t + 34, () -> shot(mc, name + "_2"));
        return t + 60;
    }

    private static int thirdPerson(Minecraft mc, MinecraftServer server, int t, String name, String item) {
        if (!only.isEmpty() && !name.contains(only)) return t;
        STEPS.put(t, () -> {
            hold(server, item, 1);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        STEPS.put(t + 25, () -> look(mc));
        STEPS.put(t + 28, () -> shot(mc, name));
        STEPS.put(t + 30, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        return t + 40;
    }

    private static void hold(MinecraftServer server, String item, int count) {
        run(server, "clear @a");
        run(server, "item replace entity @a weapon.mainhand with " + item + " " + count);
    }

    private static void look(Minecraft mc) {
        mc.player.setYRot(0.0F);
        mc.player.setXRot(0.0F);
        mc.player.yRotO = 0.0F;
        mc.player.xRotO = 0.0F;
    }

    private static void shot(Minecraft mc, String name) {
        ItemStack main = mc.player.getMainHandItem();
        log("{}: item={} x{} using={} view={}", name, BuiltInRegistries.ITEM.getKey(main.getItem()), main.getCount(),
                mc.player.isUsingItem(), CombatClientPoses.view(mc.player, 0.0F));
        Screenshot.grab(mc.gameDirectory, "punchy_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> {});
    }

    private static void run(MinecraftServer server, String command) {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
    }

    private static void log(String message, Object... args) {
        FightClub.LOGGER.info("PUNCHYTEST " + message, args);
    }
}
