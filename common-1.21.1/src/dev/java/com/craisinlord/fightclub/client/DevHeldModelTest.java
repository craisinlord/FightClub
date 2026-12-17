package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.combat.ExternalWeapons;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public final class DevHeldModelTest {
    private static final String TRIGGER = "fc_heldmodel";
    private static final String[][] ITEMS = {{"dagger", "minecraft:bone"}, {"longsword", "minecraft:diamond_hoe"}, {"spear", "minecraft:golden_axe"}};
    private static final TreeMap<Integer, Runnable> STEPS = new TreeMap<>();
    private static Boolean enabled;
    private static boolean worldRequested, scheduled;
    private static int tick;
    private static Map<String, String> builtin;

    private DevHeldModelTest() {}

    public static void tick(Minecraft mc) {
        if (enabled == null) enabled = new File(mc.gameDirectory, TRIGGER).isFile();
        if (!enabled) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.level != null && mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (mc.level == null || mc.player == null) {
            if (!worldRequested && mc.screen instanceof TitleScreen) {
                worldRequested = true;
                LevelSettings settings = new LevelSettings(TRIGGER + System.currentTimeMillis(), GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(20261122L, false, false),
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
        if (step != null) step.run();
        mc.player.setYRot(0.0F);
        mc.player.setXRot(0.0F);
    }

    private static void schedule(Minecraft mc, MinecraftServer server) {
        int t = 80;
        for (String[] item : ITEMS) for (String mode : new String[]{"unmapped", "matched", "itemoff", "configoff"}) {
            STEPS.put(t, () -> server.execute(() -> {
                map(mode);
                server.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND,
                        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item[1]))));
            }));
            STEPS.put(t + 1, () -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            STEPS.put(t + 30, () -> grab(mc, mode + "_" + item[0] + "_fp"));
            STEPS.put(t + 31, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            STEPS.put(t + 45, () -> grab(mc, mode + "_" + item[0] + "_front"));
            t += 50;
        }
        STEPS.put(t + 10, () -> {
            map("matched");
            FightClub.LOGGER.info("HELDMODEL finished");
            mc.stop();
        });
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "held_" + name + ".png", mc.getMainRenderTarget(), message -> {});
    }

    private static void map(String mode) {
        if (builtin == null) builtin = ExternalWeapons.rawJson();
        Map<String, String> raw = new HashMap<>(builtin);
        if (!mode.equals("unmapped")) for (String[] item : ITEMS) {
            raw.put("fight_club:weapon_items/dev_" + item[0] + ".json", "{\"weapon\":\"" + item[0] + "\",\"items\":[\"" + item[1] + "\"]"
                    + (mode.equals("itemoff") ? ",\"match_held_model\":false" : "") + "}");
        }
        ExternalWeapons.apply(raw);
        try {
            Field field = CombatConfig.class.getDeclaredField("VALUES");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, Object> values = (Map<String, Object>) field.get(null);
            values.put(CombatConfig.MATCH_HELD_MODELS, !mode.equals("configoff"));
        } catch (ReflectiveOperationException e) {
            FightClub.LOGGER.error("HELDMODEL", e);
        }
    }
}
