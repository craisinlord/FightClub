package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.combat.CombatPosePayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class DevShots {
    private static final String TRIGGER = "fc_shots", WORLD = "fc_shots";
    private static final int ITEM_TICKS = 25;

    private record Shot(String name, String main, String off, CameraType camera, boolean gui, float pitch, int holdTicks,
                        boolean swing, boolean riposte, String[] commands, int waitTicks) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static Boolean enabled;
    private static boolean worldRequested;
    private static int warmup = 80, index = -1, timer;
    private static Shot current;

    private DevShots() {}

    public static void tick(Minecraft mc) {
        if (enabled == null) enabled = new File(mc.gameDirectory, TRIGGER).isFile();
        if (!enabled) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.level != null && mc.gui.screen() instanceof PauseScreen) mc.gui.setScreen(null);
        if (mc.level == null || mc.player == null) {
            if (!worldRequested && mc.gui.overlay() == null && mc.gui.screen() != null) {
                worldRequested = true;
                LevelSettings settings = new LevelSettings(WORLD + "_" + System.currentTimeMillis(), GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(20261129L, false, false),
                        registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), mc.gui.screen());
            }
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) return;
        if (warmup > 0) {
            if (warmup == 80) {
                run(server, "gamerule doDaylightCycle false");
                run(server, "gamerule doMobSpawning false");
                run(server, "time set noon");
                run(server, "weather clear");
                build();
                filter(mc);
            }
            warmup--;
            return;
        }
        if (current != null) {
            mc.player.setYRot(0.0F);
            mc.player.setXRot(current.pitch());
            mc.player.xRotO = current.pitch();
            if (current.name().contains("_side_")) {
                mc.player.yBodyRot = 90.0F;
                mc.player.yBodyRotO = 90.0F;
                mc.player.yHeadRot = 90.0F;
                mc.player.yHeadRotO = 90.0F;
            }
        }
        if (timer > 0) {
            timer--;
            if (current != null && current.holdTicks() > 0 && timer == current.holdTicks() + current.waitTicks()) {
                net.minecraft.client.KeyMapping key = current.name().startsWith("dthrow") || current.name().startsWith("use_") ? mc.options.keyUse : mc.options.keyAttack;
                net.minecraft.client.KeyMapping.click(key.getDefaultKey());
                key.setDown(true);
            }
            if (current != null && current.swing() && timer == current.waitTicks()) mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, mc.player.getMainHandItem().getAttackAnimation(), false);
            if (current != null && current.riposte() && timer == current.waitTicks()) {
                CombatClientPoses.handlePacket(new CombatPosePayload(mc.player.getId(), CombatPosePayload.RIPOSTE));
            }
            return;
        }
        if (current != null) {
            Screenshot.grab(mc.gameDirectory, "fcshot_" + current.name() + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> {});
            FightClub.LOGGER.info("DEVSHOTS captured {} swingingArm={} swinging={}", current.name(), mc.player.getCurrentSwing() == null ? null : mc.player.getCurrentSwing().hand(), mc.player.getCurrentSwing() != null);
            mc.options.keyAttack.setDown(false);
            mc.options.keyUse.setDown(false);
        }
        index++;
        if (index >= SHOTS.size()) {
            FightClub.LOGGER.info("DEVSHOTS finished {}", SHOTS.size());
            new File(mc.gameDirectory, TRIGGER).delete();
            mc.stop();
            return;
        }
        current = SHOTS.get(index);
        run(server, "item replace entity @a weapon.mainhand with " + current.main());
        run(server, "item replace entity @a weapon.offhand with " + (current.off() == null ? "air" : current.off()));
        if (current.name().startsWith("held_")) held(server, current.name().split("_")[1]);
        for (String command : current.commands()) run(server, "execute as @p at @s run " + command);
        mc.options.setCameraType(current.camera());
        mc.player.getInventory().setSelectedSlot(0);
        timer = ITEM_TICKS + current.waitTicks() + current.holdTicks();
    }

    private static void add(String name, String main, String off, CameraType camera, boolean gui, float pitch, int hold,
                            boolean swing, boolean riposte, int wait, String... commands) {
        SHOTS.add(new Shot(name, main, off, camera, gui, pitch, hold, swing, riposte, commands, wait));
    }

    private static java.util.Map<String, String> builtinMappings;

    private static void held(MinecraftServer server, String mode) {
        server.execute(() -> {
            if (builtinMappings == null) builtinMappings = com.craisinlord.fightclub.combat.ExternalWeapons.rawJson();
            java.util.Map<String, String> raw = new java.util.HashMap<>(builtinMappings);
            String[][] items = {{"dagger", "minecraft:bone"}, {"longsword", "minecraft:diamond_hoe"}, {"spear", "minecraft:golden_axe"}};
            if (!mode.equals("unmapped")) for (String[] item : items) {
                raw.put("fight_club:weapon_items/dev_" + item[0] + ".json", "{\"weapon\":\"" + item[0] + "\",\"items\":[\"" + item[1] + "\"]"
                        + (mode.equals("itemoff") ? ",\"match_held_model\":false" : "") + "}");
            }
            com.craisinlord.fightclub.combat.ExternalWeapons.apply(raw);
            try {
                java.lang.reflect.Field field = com.craisinlord.fightclub.CombatConfig.class.getDeclaredField("VALUES");
                field.setAccessible(true);
                @SuppressWarnings("unchecked")
                java.util.Map<String, Object> values = (java.util.Map<String, Object>) field.get(null);
                values.put(com.craisinlord.fightclub.CombatConfig.MATCH_HELD_MODELS, !mode.equals("configoff"));
            } catch (ReflectiveOperationException e) {
                FightClub.LOGGER.error("DEVSHOTS", e);
            }
        });
    }

    private static void build() {
        for (String[] item : new String[][]{{"dagger", "minecraft:bone"}, {"longsword", "minecraft:diamond_hoe"}, {"spear", "minecraft:golden_axe"}}) {
            for (String mode : new String[]{"unmapped", "matched", "itemoff", "configoff"}) {
                add("held_" + mode + "_" + item[0] + "_fp", item[1], null, CameraType.FIRST_PERSON, true, 0.0F, 0, false, false, 4);
                add("held_" + mode + "_" + item[0] + "_front", item[1], null, CameraType.THIRD_PERSON_FRONT, false, 0.0F, 0, false, false, 4);
            }
        }
        add("held_matched_restore", "minecraft:stick", null, CameraType.FIRST_PERSON, false, 0.0F, 0, false, false, 4);
        CameraType fp = CameraType.FIRST_PERSON, back = CameraType.THIRD_PERSON_BACK, front = CameraType.THIRD_PERSON_FRONT;
        Object[][] pitches = {{"level", 0.0F}, {"up", -35.0F}, {"down", 35.0F}};
        for (Object[] p : pitches) {
            add("trident_back_" + p[0], "minecraft:trident", null, back, false, (Float) p[1], 30, false, false, 0);
            add("trident_front_" + p[0], "minecraft:trident", null, front, false, (Float) p[1], 30, false, false, 0);
        }
        for (Object[] p : pitches) {
            add("trident_side_" + p[0], "minecraft:trident", null, front, false, (Float) p[1], 30, false, false, 0);
        }
        for (int ticks : new int[]{2, 4, 6, 9}) {
            add("dthrow_side_" + ticks, "fight_club:iron_dagger", null, front, false, 0.0F, ticks, false, false, 0);
        }
        add("use_dual_block_fp", "minecraft:iron_sword", "minecraft:diamond_sword", fp, true, 0.0F, 15, false, false, 0);
        add("use_dual_block_front", "minecraft:iron_sword", "minecraft:diamond_sword", front, false, 0.0F, 15, false, false, 0);
        add("use_dual_block_side_x", "minecraft:iron_sword", "minecraft:diamond_sword", front, false, 0.0F, 15, false, false, 0);
        for (int hit = 1; hit <= 2; hit++) {
            add("dualatk" + hit + "_fp", "minecraft:iron_sword", "minecraft:diamond_sword", fp, true, 0.0F, 4, false, false, 0);
            add("dualatk" + hit + "_side_x", "minecraft:iron_sword", "minecraft:diamond_sword", front, false, 0.0F, 4, false, false, 0);
        }
        add("lshold_fp", "fight_club:iron_longsword", null, fp, true, 0.0F, 0, false, false, 4);
        add("trident_fp_level", "minecraft:trident", null, fp, true, 0.0F, 30, false, false, 0);
        for (CameraType camera : new CameraType[]{fp, back, front}) {
            String view = camera == fp ? "fp" : camera == back ? "back" : "front";
            if (camera == front) add("macecharge_side_x", "minecraft:mace", null, front, false, 0.0F, 30, false, false, 0);
            if (camera == front) add("lsoff_side_x_shield", "fight_club:iron_longsword", "minecraft:shield", front, false, 0.0F, 0, false, false, 4);
            add("macecharge_" + view, "minecraft:mace", null, camera, camera == fp, 0.0F, 30, false, false, 0);
            add("lsoff_" + view + "_shield", "fight_club:iron_longsword", "minecraft:shield", camera, camera == fp, 0.0F, 0, false, false, 4);
            add("lsoff_" + view + "_empty", "fight_club:iron_longsword", null, camera, camera == fp, 0.0F, 0, false, false, 4);
        }
        add("mob_longsword", "minecraft:stick", null, fp, false, 8.0F, 0, false, false, 30,
                "kill @e[type=!minecraft:player]",
                "summon minecraft:zombie ~-1.2 ~ ~3 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[160f,0f],equipment:{mainhand:{id:\"fight_club:iron_longsword\",count:1}}}",
                "summon minecraft:husk ~1.4 ~ ~3.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[230f,0f],LeftHanded:1b,equipment:{mainhand:{id:\"fight_club:diamond_longsword\",count:1}}}",
                "summon minecraft:zombie ~0.2 ~ ~5.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],equipment:{mainhand:{id:\"minecraft:iron_sword\",count:1}}}");
        add("mob_clear", "minecraft:stick", null, fp, false, 8.0F, 0, false, false, 2, "kill @e[type=!minecraft:player]");
        String reachTrident = "minecraft:trident[minecraft:enchantments={\"fight_club:reach\":2}]";
        for (int wait : new int[]{1, 2, 4}) {
            add("streak_fp_" + wait, reachTrident, null, fp, true, 0.0F, 0, true, false, wait);
            add("streak_back_" + wait, reachTrident, null, back, false, 0.0F, 0, true, false, wait);
        }
        String riposteSword = "minecraft:iron_sword[minecraft:enchantments={\"fight_club:riposte\":3}]";
        for (int wait : new int[]{5, 30}) add("riposte_" + wait, riposteSword, null, fp, true, 0.0F, 0, false, true, wait);
    }

    private static void filter(Minecraft mc) {
        try {
            List<String> keep = java.nio.file.Files.readAllLines(new File(mc.gameDirectory, TRIGGER).toPath()).stream()
                    .map(String::trim).filter(line -> !line.isEmpty()).toList();
            if (!keep.isEmpty()) SHOTS.removeIf(shot -> keep.stream().noneMatch(shot.name()::contains));
        } catch (java.io.IOException ignored) {
        }
    }

    private static void run(MinecraftServer server, String command) {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
    }
}

