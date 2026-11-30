package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.combat.CombatVanillaRules;
import com.craisinlord.fightclub.mixin.MinecraftAccessor;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public final class DevFixesTest {
    private static final String TRIGGER = "fc_fixestest", WORLD = "fc_fixestest", RESULTS = "fc_fixestest_results.txt", TAG = "FIXESTEST";
    private static final BlockPos GRASS = new BlockPos(0, -60, 1), CHEST = new BlockPos(0, -60, 2);
    private static final TreeMap<Integer, Runnable> STEPS = new TreeMap<>();
    private static final List<String> LINES = new ArrayList<>();
    private static final Map<String, Double> VALUES = new HashMap<>();
    private static final AtomicInteger WHOOSHES = new AtomicInteger();
    private static Boolean enabled;
    private static boolean worldRequested, scheduled, listening;
    private static int tick, passed, failed;
    private static Float aimPitch;
    private static boolean chestSeen;
    private static int pigId = -1;

    private DevFixesTest() {}

    public static void tick(Minecraft mc) {
        if (enabled == null) enabled = new File(mc.gameDirectory, TRIGGER).isFile();
        if (!enabled) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.level != null && mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (mc.level == null || mc.player == null) {
            if (!worldRequested && mc.screen instanceof TitleScreen) {
                worldRequested = true;
                deleteTree(new File(mc.gameDirectory, "saves/" + WORLD));
                LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261129L, false, false),
                        registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), mc.screen);
            }
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) return;
        if (!listening) {
            listening = true;
            mc.getSoundManager().addListener(new SoundEventListener() {
                @Override
                public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
                    if (sound.getLocation().getNamespace().equals(FightClub.MOD_ID) && sound.getLocation().getPath().endsWith(".swing")) {
                        WHOOSHES.incrementAndGet();
                    }
                }
            });
        }
        if (!scheduled) {
            scheduled = true;
            schedule(mc, server);
        }
        tick++;
        if (aimPitch != null) {
            mc.player.setYRot(0.0F);
            mc.player.setXRot(aimPitch);
        }
        Runnable step = STEPS.remove(tick);
        if (step == null) return;
        try {
            step.run();
        } catch (RuntimeException e) {
            fail("step at tick " + tick + " threw " + e);
            FightClub.LOGGER.error(TAG, e);
        }
    }

    private static void schedule(Minecraft mc, MinecraftServer server) {
        int t = 60;
        STEPS.put(t, () -> onServer(server, () -> {
            run(server, "gamerule doMobSpawning false");
            run(server, "gamerule doDaylightCycle false");
            run(server, "time set noon");
            run(server, "weather clear");
            run(server, "kill @e[type=!minecraft:player]");
            recipeChecks(server);
        }));
        STEPS.put(t += 2, () -> {
            expect("swing whooshes are off by default", !CombatConfig.enabled(CombatConfig.SWING_SOUNDS));
            setClientOption(CombatConfig.SWING_SOUNDS, true);
        });
        t = grassPhase(mc, server, t + 10);
        t = containerPhase(mc, server, t + 10);
        t = bashPhase(mc, server, t + 10);
        STEPS.put(t + 20, () -> {
            setClientOption(CombatConfig.SWING_THROUGH_GRASS, true);
            log("SUMMARY passed=" + passed + " failed=" + failed);
            writeResults(mc);
            mc.stop();
        });
    }

    private static void recipeChecks(MinecraftServer server) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        int shaped = 0, broken = 0;
        boolean sawDagger = false;
        for (Map.Entry<ResourceLocation, net.minecraft.server.packs.resources.Resource> entry : server.getResourceManager()
                .listResources("recipe", id -> id.getNamespace().equals(FightClub.MOD_ID) && id.getPath().endsWith(".json")).entrySet()) {
            JsonObject json;
            try (Reader reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (IOException e) {
                fail("read " + entry.getKey() + ": " + e);
                continue;
            }
            if (!json.has("pattern")) continue;
            shaped++;
            if (entry.getKey().getPath().equals("recipe/antarchy/ultimate/dagger.json")) sawDagger = true;
            DataResult<?> result = Recipe.CODEC.parse(ops, neutral(json));
            if (result.error().isPresent()) {
                broken++;
                fail("recipe " + entry.getKey() + " decodes: " + result.error().get().message());
            }
        }
        log("checked " + shaped + " shaped recipes, " + broken + " broken");
        expect("every Fight Club shaped recipe decodes once modded items are swapped out", shaped > 0 && broken == 0);
        expect("the antarchy ultimate dagger recipe is shipped", sawDagger);
        JsonObject unused = JsonParser.parseString("{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"T\",\"N\"],"
                + "\"key\":{\"U\":{\"item\":\"minecraft:stick\"},\"T\":{\"item\":\"minecraft:stick\"},\"N\":{\"item\":\"minecraft:stick\"}},"
                + "\"result\":{\"id\":\"minecraft:stick\",\"count\":1}}").getAsJsonObject();
        expect("a recipe with an unused key is rejected, as the old ultimate dagger was", Recipe.CODEC.parse(ops, unused).error().isPresent());
    }

    private static JsonObject neutral(JsonObject source) {
        JsonObject json = source.deepCopy();
        json.remove("fabric:load_conditions");
        json.remove("neoforge:conditions");
        json.addProperty("type", "minecraft:crafting_shaped");
        JsonObject key = new JsonObject();
        for (String symbol : json.getAsJsonObject("key").keySet()) {
            JsonObject stick = new JsonObject();
            stick.addProperty("item", "minecraft:stick");
            key.add(symbol, stick);
        }
        json.add("key", key);
        JsonObject result = new JsonObject();
        result.addProperty("id", "minecraft:stick");
        result.addProperty("count", 1);
        json.add("result", result);
        return json;
    }

    private static int grassPhase(Minecraft mc, MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = arena(server);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            ServerLevel level = player.serverLevel();
            level.setBlockAndUpdate(GRASS, Blocks.SHORT_GRASS.defaultBlockState());
            Pig pig = EntityType.PIG.create(level);
            pig.moveTo(0.5, -60.0, 2.6, 0.0F, 0.0F);
            pig.setNoAi(true);
            level.addFreshEntity(pig);
            pigId = pig.getId();
        }));
        for (int i = 10; i <= 40; i += 5) {
            STEPS.put(t + i, () -> {
                if (aimPitch == null) aimPitch = findGrassAim(mc);
            });
        }
        STEPS.put(t += 42, () -> {
            expect("found an aim where the crosshair hits grass with the pig behind it", aimPitch != null);
            setClientOption(CombatConfig.SWING_THROUGH_GRASS, false);
        });
        STEPS.put(t += 3, () -> attack(mc, "grass, swing through grass off"));
        STEPS.put(t += 5, () -> onServer(server, () -> {
            ServerLevel level = server.overworld();
            expect("with the option off the attack breaks the grass", level.getBlockState(GRASS).isAir());
            expect("with the option off the pig behind the grass is untouched", pigHealth(server) >= 10.0F);
            level.setBlockAndUpdate(GRASS, Blocks.SHORT_GRASS.defaultBlockState());
        }));
        STEPS.put(t += 25, () -> {
            setClientOption(CombatConfig.SWING_THROUGH_GRASS, true);
            WHOOSHES.set(0);
            attack(mc, "grass, swing through grass on");
        });
        STEPS.put(t += 4, () -> grab(mc, "grass_attack"));
        STEPS.put(t += 4, () -> onServer(server, () -> {
            ServerLevel level = server.overworld();
            expect("with the option on the attack reaches the pig behind the grass (health " + pigHealth(server) + ")", pigHealth(server) < 10.0F);
            expect("with the option on the grass stays", level.getBlockState(GRASS).is(Blocks.SHORT_GRASS));
        }));
        STEPS.put(t += 1, () -> expect("an attack swing still plays the sword whoosh (" + WHOOSHES.get() + ")", WHOOSHES.get() >= 1));
        return t;
    }

    private static int containerPhase(Minecraft mc, MinecraftServer server, int t) {
        STEPS.put(t, () -> {
            aimPitch = null;
            onServer(server, () -> {
                ServerPlayer player = arena(server);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                server.overworld().setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
            });
        });
        STEPS.put(t += 10, () -> {
            aimPitch = findBlockAim(mc, CHEST);
            expect("found an aim at the chest", aimPitch != null);
        });
        STEPS.put(t += 3, () -> {
            WHOOSHES.set(0);
            refreshPick(mc);
            log("use: crosshair " + mc.hitResult.getType() + " destroying=" + mc.gameMode.isDestroying() + " blocksUse=" + CombatInputClient.blocksUse()
                    + " handsBusy=" + mc.player.isHandsBusy() + " using=" + mc.player.isUsingItem());
            ((MinecraftAccessor) mc).fightClub$startUseItem();
            expect("opening the chest swings the sword arm", mc.player.swinging);
        });
        for (int i = 1; i <= 40; i++) STEPS.put(t + i, () -> {
            if (chestSeen || !(mc.screen instanceof AbstractContainerScreen<?>)) return;
            chestSeen = true;
            grab(mc, "chest_open");
        });
        STEPS.put(t += 45, () -> {
            expect("the chest screen opened", chestSeen);
            expect("opening a chest with a sword plays no whoosh (" + WHOOSHES.get() + ")", WHOOSHES.get() == 0);
            if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer();
            aimPitch = -80.0F;
        });
        STEPS.put(t += 25, () -> {
            WHOOSHES.set(0);
            attack(mc, "swing at the sky");
        });
        STEPS.put(t += 5, () -> expect("a sword swing at the air still whooshes (" + WHOOSHES.get() + ")", WHOOSHES.get() >= 1));
        return t;
    }

    private static int bashPhase(Minecraft mc, MinecraftServer server, int t) {
        STEPS.put(t, () -> {
            aimPitch = 0.0F;
            onServer(server, () -> {
                ServerPlayer player = arena(server);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            });
        });
        STEPS.put(t += 15, () -> {
            VALUES.put("start_z", mc.player.getZ());
            VALUES.put("max_moved", 0.0);
            onServer(server, () -> {
                Player bot = bot(server.overworld());
                expect("made a bot player", bot != null);
                if (bot == null) return;
                bot.moveTo(0.5, -60.0, 2.0, 180.0F, 0.0F);
                bot.setYHeadRot(180.0F);
                bot.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                bot.startUsingItem(InteractionHand.OFF_HAND);
                expect("the bot is blocking with its shield", bot.isUsingItem());
                expect("the bot's shield bash lands on the player", CombatVanillaRules.shieldBash(bot));
            });
        });
        for (int i = 1; i <= 40; i++) {
            int step = i;
            STEPS.put(t + i, () -> {
                double moved = VALUES.get("start_z") - mc.player.getZ();
                VALUES.merge("max_moved", moved, Math::max);
                if (step == 4) grab(mc, "after_bash");
                if (step == 1 || step % 5 == 0) log("bash tick " + step + ": moved " + String.format("%.2f", moved) + " onGround=" + mc.player.onGround());
            });
        }
        STEPS.put(t += 41, () -> {
            double moved = VALUES.get("start_z") - mc.player.getZ();
            expect("the bashed player is knocked back on their own screen (landed " + String.format("%.2f", moved) + " blocks away)", moved > 0.5);
            expect("the player knockback is the tuned 1.5 to 4.5 blocks, the same on every version", moved >= 1.5 && moved <= 4.5);
        });
        STEPS.put(t += 5, () -> onServer(server, () -> {
            arena(server);
            run(server, "tp @a 0.5 -60 -6 0 0");
            ServerLevel level = server.overworld();
            Pig pig = EntityType.PIG.create(level);
            pig.moveTo(0.5, -60.0, 0.5, 0.0F, 0.0F);
            level.addFreshEntity(pig);
            pigId = pig.getId();
            Player bot = bot(level, UUID.fromString("41f0e6f1-6c1b-4d2a-9a51-fc0000000002"));
            if (bot == null) return;
            bot.moveTo(0.5, -60.0, 2.0, 180.0F, 0.0F);
            bot.setYHeadRot(180.0F);
            bot.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            bot.startUsingItem(InteractionHand.OFF_HAND);
            VALUES.put("pig_start_z", pig.getZ());
            expect("the bot's shield bash lands on a pig", CombatVanillaRules.shieldBash(bot));
        }));
        STEPS.put(t += 30, () -> onServer(server, () -> {
            net.minecraft.world.entity.Entity pig = server.overworld().getEntity(pigId);
            double moved = pig == null ? 0.0 : VALUES.get("pig_start_z") - pig.getZ();
            expect("a bashed pig is pushed further than a player, 4 to 12 blocks (" + String.format("%.2f", moved) + ")", moved >= 4.0 && moved <= 12.0);
        }));
        return t;
    }

    private static ServerPlayer arena(MinecraftServer server) {
        run(server, "kill @e[type=!minecraft:player]");
        run(server, "fill -4 -60 -4 4 -57 8 minecraft:air");
        run(server, "gamemode survival @a");
        run(server, "effect clear @a");
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        run(server, "tp @a 0.5 -60 0.5 0 0");
        player.setDeltaMovement(0.0, 0.0, 0.0);
        player.setHealth(player.getMaxHealth());
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        return player;
    }

    private static Player bot(ServerLevel level) {
        return bot(level, UUID.fromString("41f0e6f1-6c1b-4d2a-9a51-fc0000000001"));
    }

    private static Player bot(ServerLevel level, UUID id) {
        GameProfile profile = new GameProfile(id, "FightClubBot" + id.toString().substring(34));
        String[][] factories = {
                {"net.neoforged.neoforge.common.util.FakePlayerFactory", "get"},
                {"net.fabricmc.fabric.api.entity.FakePlayer", "get"}};
        for (String[] factory : factories) {
            try {
                return (Player) Class.forName(factory[0]).getMethod(factory[1], ServerLevel.class, GameProfile.class).invoke(null, level, profile);
            } catch (ClassNotFoundException ignored) {
            } catch (ReflectiveOperationException e) {
                fail("fake player from " + factory[0] + ": " + e);
            }
        }
        return null;
    }

    private static float pigHealth(MinecraftServer server) {
        net.minecraft.world.entity.Entity pig = server.overworld().getEntity(pigId);
        return pig instanceof Pig living ? living.getHealth() : -1.0F;
    }

    private static Float findGrassAim(Minecraft mc) {
        for (float pitch = 10.0F; pitch <= 80.0F; pitch += 0.5F) {
            mc.player.setYRot(0.0F);
            mc.player.setXRot(pitch);
            HitResult block = mc.player.pick(mc.player.blockInteractionRange(), 1.0F, false);
            if (!(block instanceof BlockHitResult hit) || block.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(GRASS)) continue;
            EntityHitResult behind = GrassSwing.entityBehind(mc.player, mc.player.entityInteractionRange());
            if (behind != null && behind.getEntity().getId() == pigId && behind.getLocation().distanceTo(mc.player.getEyePosition()) > block.getLocation().distanceTo(mc.player.getEyePosition())) {
                return pitch + 0.25F <= 80.0F && aimStillGood(mc, pitch + 0.25F) ? pitch + 0.25F : pitch;
            }
        }
        return null;
    }

    private static boolean aimStillGood(Minecraft mc, float pitch) {
        mc.player.setXRot(pitch);
        HitResult block = mc.player.pick(mc.player.blockInteractionRange(), 1.0F, false);
        EntityHitResult behind = GrassSwing.entityBehind(mc.player, mc.player.entityInteractionRange());
        return block instanceof BlockHitResult hit && hit.getBlockPos().equals(GRASS) && behind != null && behind.getEntity().getId() == pigId;
    }

    private static Float findBlockAim(Minecraft mc, BlockPos pos) {
        Float first = null, last = null;
        for (float pitch = 0.0F; pitch <= 80.0F; pitch += 1.0F) {
            mc.player.setYRot(0.0F);
            mc.player.setXRot(pitch);
            HitResult block = mc.player.pick(mc.player.blockInteractionRange(), 1.0F, false);
            if (block instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                if (first == null) first = pitch;
                last = pitch;
            }
        }
        return first == null ? null : (first + last) / 2.0F;
    }

    private static void refreshPick(Minecraft mc) {
        mc.gameRenderer.pick(1.0F);
    }

    private static void attack(Minecraft mc, String label) {
        refreshPick(mc);
        log(label + ": crosshair " + mc.hitResult.getType());
        ((MinecraftAccessor) mc).fightClub$startAttack();
    }

    @SuppressWarnings("unchecked")
    private static void setClientOption(String key, boolean value) {
        try {
            Field field = CombatConfig.class.getDeclaredField("VALUES");
            field.setAccessible(true);
            ((Map<String, Object>) field.get(null)).put(key, value);
        } catch (ReflectiveOperationException e) {
            fail("set " + key + ": " + e);
        }
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "fixes_" + name + ".png", mc.getMainRenderTarget(), message -> {});
        log("screenshot fixes_" + name + ".png");
    }

    private static void onServer(MinecraftServer server, Runnable runnable) {
        server.execute(() -> {
            try {
                runnable.run();
            } catch (RuntimeException e) {
                fail("server step threw " + e);
                FightClub.LOGGER.error(TAG, e);
            }
        });
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void expect(String name, boolean ok) {
        if (ok) {
            synchronized (DevFixesTest.class) {
                passed++;
            }
            log("PASS " + name);
        } else {
            fail(name);
        }
    }

    private static synchronized void fail(String name) {
        failed++;
        log("FAIL " + name);
    }

    private static synchronized void log(String message) {
        LINES.add(message);
        FightClub.LOGGER.info("{} {}", TAG, message);
    }

    private static synchronized void writeResults(Minecraft mc) {
        try {
            Files.write(mc.gameDirectory.toPath().resolve(RESULTS), LINES, StandardCharsets.UTF_8);
        } catch (IOException e) {
            FightClub.LOGGER.error(TAG + " couldn't write results", e);
        }
    }

    private static void deleteTree(File file) {
        if (!file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }
}
