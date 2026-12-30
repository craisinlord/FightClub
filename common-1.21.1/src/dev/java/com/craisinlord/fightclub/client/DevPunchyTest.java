package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.compat.MallardGuardCompat;
import com.craisinlord.fightclub.compat.PunchyCompat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.util.TreeMap;

public final class DevPunchyTest {
    private static final String TRIGGER = "fc_punchytest", WORLD = "fc_punchytest";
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
        if (mc.level != null && mc.player != null && mc.screen != null) mc.setScreen(null);
        if (mc.level == null || mc.player == null) {
            if (!worldRequested && mc.screen instanceof TitleScreen) {
                worldRequested = true;
                deleteTree(new File(mc.gameDirectory, "saves/" + WORLD));
                LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261213L, false, false),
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
            log("punchy loaded={} ownsFirstPerson={} mallard loaded={} swordBlocking={}", PunchyCompat.isLoaded(),
                    PunchyCompat.ownsFirstPerson(), MallardGuardCompat.isLoaded(), MallardGuardCompat.swordBlocking());
            server.execute(() -> {
                for (String c : new String[]{"gamerule doDaylightCycle false", "gamerule doMobSpawning false", "time set 6000",
                        "weather clear", "gamerule sendCommandFeedback false", "effect give @a minecraft:saturation infinite 1 true"}) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withPermission(4), c);
                }
            });
        });
        STEPS.put(t += 2, () -> org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1600, 900));
        t = scenario(mc, server, t + 20, "trident_throw", "minecraft:trident", 1, true, 25);
        t = scenario(mc, server, t, "trident_attackhold", "minecraft:trident", 1, false, 30);
        t = scenario(mc, server, t, "dagger_throw", "fight_club:iron_dagger", 4, true, 25);
        t = scenario(mc, server, t, "dagger_throw_last", "fight_club:iron_dagger", 1, true, 25);
        t = scenario(mc, server, t, "dagger_charge", "fight_club:iron_dagger", 1, false, 30);
        t = scenario(mc, server, t, "spear_throw", spear(), 1, true, 25);
        t = scenario(mc, server, t, "spear_charge", spear(), 1, false, 30);
        t = scenario(mc, server, t, "longsword_spin", "fight_club:iron_longsword", 1, true, 30);
        t = scenario(mc, server, t, "longsword_attackhold", "fight_club:iron_longsword", 1, false, 30);
        t = scenario(mc, server, t, "sword_use", "minecraft:iron_sword", 1, true, 20);
        t = scenario(mc, server, t, "mace_charge", "minecraft:mace", 1, false, 30);
        t = swing(mc, server, t, "swing_longsword", "fight_club:iron_longsword");
        t = swing(mc, server, t, "swing_dagger", "fight_club:iron_dagger");
        t = swing(mc, server, t, "swing_trident", "minecraft:trident");
        t = mallard(mc, server, t, "mallard_nohold_sword", "minecraft:iron_sword", 0, false);
        t = mallard(mc, server, t, "mallard_tap_sword", "minecraft:iron_sword", 1, false);
        t = mallard(mc, server, t, "mallard_hold_sword", "minecraft:iron_sword", 2, false);
        t = mallard(mc, server, t, "mallard_tap_longsword", "fight_club:iron_longsword", 1, false);
        t = mallard(mc, server, t, "mallard_hold_longsword", "fight_club:iron_longsword", 2, false);
        t = mallard(mc, server, t, "mallard_tap_dagger", "fight_club:iron_dagger", 1, false);
        t = mallard(mc, server, t, "mallard_tap_shield", "minecraft:shield", 1, false);
        t = mallard(mc, server, t, "mallard_real_sword", "minecraft:iron_sword", 2, true);
        STEPS.put(t + 20, () -> {
            log("DONE");
            mc.stop();
        });
    }

    private static int scenario(Minecraft mc, MinecraftServer server, int t, String name, String item, int count, boolean use, int hold) {
        if (!only.isEmpty() && !name.contains(only)) return t;
        STEPS.put(t, () -> give(server, item, count));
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

    private static int mallard(Minecraft mc, MinecraftServer server, int t, String name, String item, int input, boolean live) {
        if (!only.isEmpty() && !name.contains(only)) return t;
        STEPS.put(t, () -> {
            give(server, item, 1);
            run(server, "difficulty normal");
            run(server, "kill @e[type=minecraft:zombie]");
            run(server, "execute at @p run summon minecraft:zombie ~ ~ ~1.6 {Tags:[\"fc_atk\"],PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f]"
                    + (live ? "" : ",NoAI:1b") + "}");
            server.execute(() -> server.getPlayerList().getPlayers().get(0).setHealth(20.0F));
        });
        STEPS.put(t + 25, () -> look(mc));
        STEPS.put(t + 28, () -> health(mc, server, name + "_0idle"));
        if (input > 0) {
            STEPS.put(t + 40, () -> rightMouse(mc, true));
            if (input == 1) STEPS.put(t + 42, () -> rightMouse(mc, false));
        }
        if (live) {
            for (int i = 1; i <= 6; i++) {
                int n = i;
                STEPS.put(t + 40 + i * 15, () -> health(mc, server, name + "_" + n + "live"));
            }
            STEPS.put(t + 135, () -> rightMouse(mc, false));
            STEPS.put(t + 137, () -> run(server, "kill @e[type=minecraft:zombie]"));
            return t + 150;
        }
        STEPS.put(t + 41, () -> health(mc, server, name + "_1pressed"));
        STEPS.put(t + 42, () -> run(server, "damage @p 6 minecraft:mob_attack by @e[tag=fc_atk,limit=1]"));
        STEPS.put(t + 43, () -> health(mc, server, name + "_2hit"));
        STEPS.put(t + 48, () -> health(mc, server, name + "_3after"));
        STEPS.put(t + 55, () -> rightMouse(mc, false));
        STEPS.put(t + 57, () -> run(server, "kill @e[type=minecraft:zombie]"));
        return t + 75;
    }

    private static void health(Minecraft mc, MinecraftServer server, String name) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        log("{}: health={} using={} useAnim={} serverUsing={} swordBlocking={} view={}", name, player.getHealth(), mc.player.isUsingItem(),
                mc.player.getMainHandItem().getUseAnimation(), player.isUsingItem(), MallardGuardCompat.swordBlocking(),
                CombatClientPoses.view(mc.player, 0.0F));
        Screenshot.grab(mc.gameDirectory, "punchy_" + name + ".png", mc.getMainRenderTarget(), message -> {});
    }

    private static void rightMouse(Minecraft mc, boolean down) {
        try {
            java.lang.reflect.Method press = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onPress", long.class, int.class, int.class, int.class);
            press.setAccessible(true);
            press.invoke(mc.mouseHandler, mc.getWindow().getWindow(), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT,
                    down ? org.lwjgl.glfw.GLFW.GLFW_PRESS : org.lwjgl.glfw.GLFW.GLFW_RELEASE, 0);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static void run(MinecraftServer server, String command) {
        server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput().withPermission(4), command));
    }

    private static int swing(Minecraft mc, MinecraftServer server, int t, String name, String item) {
        if (!only.isEmpty() && !name.contains(only)) return t;
        STEPS.put(t, () -> give(server, item, 1));
        STEPS.put(t + 25, () -> look(mc));
        STEPS.put(t + 30, () -> KeyMapping.click(mc.options.keyAttack.getDefaultKey()));
        STEPS.put(t + 32, () -> shot(mc, name + "_1"));
        STEPS.put(t + 34, () -> shot(mc, name + "_2"));
        return t + 60;
    }

    private static void give(MinecraftServer server, String item, int count) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(item), count));
            player.getCooldowns().removeCooldown(item(item));
        });
    }

    private static void look(Minecraft mc) {
        mc.options.hideGui = false;
        mc.player.setYRot(0.0F);
        mc.player.setXRot(0.0F);
        mc.player.yRotO = 0.0F;
        mc.player.xRotO = 0.0F;
    }

    private static void shot(Minecraft mc, String name) {
        ItemStack main = mc.player.getMainHandItem();
        log("{}: item={} x{} using={} takeover={} view={}", name, BuiltInRegistries.ITEM.getKey(main.getItem()), main.getCount(),
                mc.player.isUsingItem(), PunchyHands.takesOver(mc.player, 0.0F), CombatClientPoses.view(mc.player, 0.0F));
        Screenshot.grab(mc.gameDirectory, "punchy_" + name + ".png", mc.getMainRenderTarget(), message -> {});
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static String spear() {
        return com.craisinlord.fightclub.combat.CombatWeapons.registersOwn("iron", "spear") ? "fight_club:iron_spear"
                : BuiltInRegistries.ITEM.getKey(com.craisinlord.fightclub.combat.CombatWeapons.backportSpear("iron")).toString();
    }

    private static void log(String message, Object... args) {
        FightClub.LOGGER.info("PUNCHYTEST " + message, args);
    }

    private static void deleteTree(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }
}
