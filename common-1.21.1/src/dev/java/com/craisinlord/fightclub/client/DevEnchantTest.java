package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.combat.CombatEnchantments;
import com.craisinlord.fightclub.combat.CombatVanillaRules;
import com.craisinlord.fightclub.combat.LongswordSpin;
import com.craisinlord.fightclub.combat.MaceHitStreak;
import com.craisinlord.fightclub.combat.SpearProjectile;
import com.craisinlord.fightclub.mixin.AttackTickerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class DevEnchantTest {
    private static final String TRIGGER = "fc_enchanttest", WORLD = "fc_enchanttest", RESULTS = "fc_enchanttest_results.txt";
    private static final double Y = -60.0;
    private static final TreeMap<Integer, Runnable> STEPS = new TreeMap<>();
    private static final List<String> LINES = new ArrayList<>();
    private static final Map<String, LivingEntity> DUMMIES = new HashMap<>();
    private static final Map<String, Float> VALUES = new HashMap<>();
    private static Boolean enabled;
    private static boolean worldRequested, scheduled;
    private static int tick, passed, failed, startTick = -1;

    private DevEnchantTest() {}

    public static void tick(Minecraft mc) {
        if (enabled == null) enabled = new File(mc.gameDirectory, TRIGGER).isFile();
        if (!enabled) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.level != null && mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (mc.level == null || mc.player == null) {
            if (!worldRequested && mc.screen instanceof TitleScreen) {
                worldRequested = true;
                deleteTree(new File(mc.gameDirectory, "saves/" + WORLD));
                LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.EASY, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261127L, false, false),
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
        if (startTick < 0) startTick = server.getTickCount() - 1;
        tick = server.getTickCount() - startTick;
        if (STEPS.isEmpty() || STEPS.firstKey() > tick) return;
        Runnable step = STEPS.pollFirstEntry().getValue();
        try {
            step.run();
        } catch (RuntimeException e) {
            fail("step at tick " + tick + " threw " + e);
            FightClub.LOGGER.error("ENCHANTTEST", e);
        }
    }

    private static void schedule(Minecraft mc, MinecraftServer server) {
        int t = 60;
        STEPS.put(t, () -> onServer(server, () -> {
            run(server, "gamerule doMobSpawning false");
            run(server, "time set noon");
            run(server, "weather clear");
            run(server, "kill @e[type=!minecraft:player]");
            run(server, "forceload add -16 -16 250 16");
            registryChecks(server);
        }));
        STEPS.put(t += 5, () -> tooltipChecks(mc, server));

        t = tidePhase(server, t + 40);
        t = piercePhase(server, t + 10);
        t = reachPhase(server, t + 10);
        t = ripostePhase(server, t + 10);
        t = relentlessPhase(server, t + 10);
        t = concussivePhase(server, t + 10);
        t = cyclonePhase(server, t + 10);
        t = auditPhase(mc, server, t + 10);

        STEPS.put(t + 20, () -> {
            log("SUMMARY passed=" + passed + " failed=" + failed);
            writeResults(mc);
            mc.stop();
        });
    }

    private static void registryChecks(MinecraftServer server) {
        String[] ids = {"skewer", "reach", "riposte", "cyclone", "relentless", "concussive"};
        for (String id : ids) {
            Holder<Enchantment> holder = ench(server, fc(id));
            expect(id + " is registered", holder != null);
            if (holder != null) expect(id + " is in non_treasure (table, trades, loot)", holder.is(EnchantmentTags.NON_TREASURE));
        }
        Item ironSpear = spear(), sword = Items.IRON_SWORD, longsword = item("fight_club:iron_longsword"), dagger = item("fight_club:iron_dagger");
        supports(server, "skewer", Items.TRIDENT, true);
        supports(server, "skewer", ironSpear, true);
        supports(server, "skewer", longsword, false);
        supports(server, "reach", Items.TRIDENT, true);
        supports(server, "reach", ironSpear, true);
        supports(server, "reach", sword, false);
        supports(server, "riposte", sword, true);
        supports(server, "riposte", longsword, false);
        supports(server, "riposte", dagger, false);
        supports(server, "cyclone", longsword, true);
        supports(server, "cyclone", sword, false);
        supports(server, "relentless", Items.MACE, true);
        supports(server, "relentless", sword, false);
        supports(server, "concussive", Items.SHIELD, true);
        supports(server, "concussive", sword, false);

        compatible(server, fc("reach"), Enchantments.RIPTIDE, false);
        compatible(server, fc("reach"), Enchantments.LOYALTY, true);
        compatible(server, fc("cyclone"), Enchantments.SWEEPING_EDGE, false);
        compatible(server, Enchantments.SWEEPING_EDGE, fc("cyclone"), false);
        compatible(server, fc("relentless"), Enchantments.DENSITY, false);
        compatible(server, fc("relentless"), Enchantments.WIND_BURST, true);
        compatible(server, fc("skewer"), Enchantments.IMPALING, true);
        compatible(server, fc("skewer"), Enchantments.LOYALTY, true);
        compatible(server, fc("skewer"), Enchantments.RIPTIDE, true);

        Holder<Enchantment> impaling = ench(server, Enchantments.IMPALING);
        expect("vanilla impaling keeps max level 5", impaling.value().getMaxLevel() == 5);
        expect("vanilla impaling stays exclusive with sharpness", !Enchantment.areCompatible(impaling, ench(server, Enchantments.SHARPNESS)));
        expect("vanilla impaling still goes on tridents", impaling.value().canEnchant(new ItemStack(Items.TRIDENT)));

        ItemStack shield = new ItemStack(Items.SHIELD);
        expect("shield has enchantability 10", Items.SHIELD.getEnchantmentValue() == 10);
        expect("shield is enchantable at the table", shield.isEnchantable());
        expect("concussive is a primary item for shields", ench(server, fc("concussive")).value().isPrimaryItem(shield));
    }

    private static void tooltipChecks(Minecraft mc, MinecraftServer server) {
        String skewer = tooltip(mc, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(clientEnch(mc, fc("skewer")), 2)));
        expect("skewer book shows its description", skewer.contains("pierce through"));
        String edge = tooltip(mc, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(clientEnch(mc, Enchantments.SWEEPING_EDGE), 1)));
        expect("sweeping edge book mentions cyclone", edge.contains("Cyclone"));
        String sharp = tooltip(mc, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(clientEnch(mc, Enchantments.SHARPNESS), 1)));
        expect("vanilla sharpness book gets no description line (" + sharp + " / " + skewer + ")", sharp.split(" \\| ").length + 1 == skewer.split(" \\| ").length);
    }

    private static Holder<Enchantment> clientEnch(Minecraft mc, ResourceKey<Enchantment> key) {
        return mc.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
    }

    private static int tidePhase(MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 0, Items.TRIDENT.getDefaultInstance());
            DUMMIES.put("tide_pig", dummy(player, EntityType.PIG, 0, 2.5));
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> VALUES.put("tide_dry", melee(server, "tide_pig"))));
        STEPS.put(t += 3, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 10, Items.TRIDENT.getDefaultInstance());
            DUMMIES.put("tide_cod", dummy(player, EntityType.COD, 0, 2.5));
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> {
            float cod = melee(server, "tide_cod");
            expect("trident melee: +3 against aquatic mobs (dry " + VALUES.get("tide_dry") + ", cod " + cod + ")", near(cod - VALUES.get("tide_dry"), 3.0F));
        }));
        STEPS.put(t += 3, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 20, Items.TRIDENT.getDefaultInstance());
            DUMMIES.put("tide_throw_pig", dummy(player, EntityType.PIG, 0, 4));
            throwAt(player, Items.TRIDENT.getDefaultInstance(), DUMMIES.get("tide_throw_pig"));
        }));
        STEPS.put(t += 30, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 30, Items.TRIDENT.getDefaultInstance());
            DUMMIES.put("tide_throw_cod", dummy(player, EntityType.COD, 0, 4));
            throwAt(player, Items.TRIDENT.getDefaultInstance(), DUMMIES.get("tide_throw_cod"));
        }));
        STEPS.put(t += 30, () -> onServer(server, () -> {
            float pig = lost("tide_throw_pig"), cod = lost("tide_throw_cod");
            expect("thrown trident: +3 against aquatic mobs (pig " + pig + ", cod " + cod + ")", pig > 0 && near(cod - pig, 3.0F));
            run(server, "weather rain");
        }));
        STEPS.put(t += 80, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 40, Items.TRIDENT.getDefaultInstance());
            DUMMIES.put("tide_rain", dummy(player, EntityType.PIG, 0, 2.5));
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> {
            LivingEntity pig = DUMMIES.get("tide_rain");
            log("pig in rain: isInWaterOrRain=" + pig.isInWaterOrRain());
            float rain = melee(server, "tide_rain");
            expect("trident melee: +3 against a mob standing in rain (dry " + VALUES.get("tide_dry") + ", rain " + rain + ")", near(rain - VALUES.get("tide_dry"), 3.0F));
            run(server, "weather clear");
        }));
        return t;
    }

    private static int piercePhase(MinecraftServer server, int t) {
        t = pierceCase(server, t, "plain trident", 50, Items.TRIDENT, 0, 1, false);
        t = pierceCase(server, t + 5, "skewer II trident", 60, Items.TRIDENT, 2, 3, false);
        t = pierceCase(server, t + 5, "skewer I trident", 70, Items.TRIDENT, 1, 2, false);
        t = pierceCase(server, t + 5, "plain spear", 80, spear(), 0, 1, true);
        t = pierceCase(server, t + 5, "skewer II spear", 90, spear(), 2, 3, true);
        return t;
    }

    private static int pierceCase(MinecraftServer server, int t, String name, double x, Item item, int level, int expected, boolean spear) {
        STEPS.put(t, () -> onServer(server, () -> {
            ItemStack stack = enchanted(server, new ItemStack(item), fc("skewer"), level);
            ServerPlayer player = reset(server, x, stack);
            for (int i = 0; i < 3; i++) DUMMIES.put(name + i, dummy(player, EntityType.VILLAGER, 0, 3 + i * 1.5));
        }));
        STEPS.put(t += 10, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            ItemStack stack = player.getMainHandItem().copy();
            if (spear) {
                SpearProjectile projectile = new SpearProjectile(player.level(), player, stack.copy());
                projectile.shootFromRotation(player, 0.0F, 0.0F, 0.0F, 2.0F, 0.0F);
                player.level().addFreshEntity(projectile);
            } else {
                throwTrident(player, stack, 0.0F);
            }
        }));
        STEPS.put(t += 40, () -> onServer(server, () -> {
            int hit = 0;
            StringBuilder detail = new StringBuilder();
            for (int i = 0; i < 3; i++) {
                float lost = lost(name + i);
                if (lost > 0) hit++;
                detail.append(" ").append(lost);
            }
            expect(name + ": hits " + expected + " of 3 lined-up targets (damage" + detail + ")", hit == expected);
        }));
        return t;
    }

    private static int reachPhase(MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> reset(server, 100, new ItemStack(spear()))));
        STEPS.put(t += 3, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            VALUES.put("spear_range", (float) player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
            player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(server, new ItemStack(spear()), fc("reach"), 2));
        }));
        STEPS.put(t += 3, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            float reach = (float) player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            expect("reach II adds 1.0 entity interaction range with a spear (" + VALUES.get("spear_range") + " -> " + reach + ")", near(reach - VALUES.get("spear_range"), 1.0F));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT));
        }));
        STEPS.put(t += 3, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            VALUES.put("trident_range", (float) player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
            player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(server, new ItemStack(Items.TRIDENT), fc("reach"), 2));
        }));
        STEPS.put(t += 3, () -> onServer(server, () -> {
            float range = (float) player(server).getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            expect("reach II adds 1.0 entity interaction range with a trident (" + VALUES.get("trident_range") + " -> " + range + ")", near(range - VALUES.get("trident_range"), 1.0F));
            expect("reach bonus helper reports 1.0 for reach II", near((float) CombatEnchantments.reachBonus(player(server).getMainHandItem()), 1.0F));
        }));
        return t;
    }

    private static int ripostePhase(MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 110, enchanted(server, new ItemStack(Items.IRON_SWORD), fc("riposte"), 3));
            DUMMIES.put("riposte_base", dummy(player, EntityType.PIG, 0, 2.0));
            DUMMIES.put("riposte_hit", dummy(player, EntityType.PIG, 8, 2.0));
            DUMMIES.put("riposte_after", dummy(player, EntityType.PIG, 16, 2.0));
        }));
        STEPS.put(t += 4, () -> onServer(server, () -> {
            VALUES.put("riposte_base", melee(server, "riposte_base"));
            expect("no riposte window before a parry", !CombatEnchantments.riposteReady(player(server)));
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> moveTo(server, 118)));
        STEPS.put(t += 4, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            CombatVanillaRules.playSwordBlockEffects(player, DUMMIES.get("riposte_hit"));
            expect("a parry opens the riposte window", CombatEnchantments.riposteReady(player));
            float hit = melee(server, "riposte_hit");
            float base = VALUES.get("riposte_base");
            expect("riposte III hit is x1.6 and a crit, about x2.4 (base " + base + ", riposte " + hit + ")", near(hit / base, 2.4F, 0.05F));
            expect("the riposte window is used up by the hit", !CombatEnchantments.riposteReady(player));
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> moveTo(server, 126)));
        STEPS.put(t += 4, () -> onServer(server, () -> {
            float after = melee(server, "riposte_after");
            expect("the next hit after a riposte is back to normal (base " + VALUES.get("riposte_base") + ", after " + after + ")", near(after, VALUES.get("riposte_base")));
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            CombatVanillaRules.playSwordBlockEffects(player, DUMMIES.get("riposte_after"));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            expect("switching weapons cancels the riposte window", !CombatEnchantments.riposteReady(player));
        }));
        return t;
    }

    private static int relentlessPhase(MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> VALUES.put("streak_plain", streak(server, new ItemStack(Items.MACE)))));
        STEPS.put(t += 3, () -> onServer(server, () -> {
            float relentless = streak(server, enchanted(server, new ItemStack(Items.MACE), fc("relentless"), 3));
            float plain = VALUES.get("streak_plain");
            expect("relentless III raises the hit streak cap (plain " + plain + ", relentless " + relentless + ")", plain > 0 && relentless > plain);
        }));
        return t;
    }

    private static float streak(MinecraftServer server, ItemStack mace) {
        ServerPlayer player = reset(server, 120, mace);
        MaceHitStreak.reset(player);
        for (int i = 0; i < 20; i++) MaceHitStreak.onHit(player);
        AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        AttributeModifier modifier = speed == null ? null : speed.getModifier(ResourceLocation.fromNamespaceAndPath("fight_club", "mace_hit_streak"));
        MaceHitStreak.reset(player);
        return modifier == null ? 0.0F : (float) modifier.amount();
    }

    private static int concussivePhase(MinecraftServer server, int t) {
        t = bashCase(server, t, "plain shield", 130, 0);
        t = bashCase(server, t + 200, "concussive II shield", 140, 2);
        STEPS.put(t += 1, () -> {
            float plain = VALUES.getOrDefault("plain shield knockback", 0.0F), concussive = VALUES.getOrDefault("concussive II shield knockback", 0.0F);
            expect("concussive II bash knocks back about 2x as far (plain " + plain + ", concussive " + concussive + ")", plain > 0 && concussive / plain > 1.7F && concussive / plain < 2.1F);
        });
        return t;
    }

    private static int bashCase(MinecraftServer server, int t, String name, double x, int level) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, x, enchanted(server, new ItemStack(Items.SHIELD), fc("concussive"), level));
            LivingEntity pig = dummy(player, EntityType.PIG, 0, 1.5);
            pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
            DUMMIES.put(name, pig);
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            moveTo(server, x);
            if (!player.isUsingItem()) player.startUsingItem(InteractionHand.MAIN_HAND);
            boolean hit = CombatVanillaRules.shieldBash(player);
            LivingEntity pig = DUMMIES.get(name);
            MobEffectInstance slow = pig.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            VALUES.put(name + " knockback", (float) pig.getDeltaMovement().horizontalDistance());
            log(name + ": bash hit=" + hit + " slowness=" + slow + " knockback=" + VALUES.get(name + " knockback"));
            if (level == 0) {
                expect(name + ": bash lands and applies no slowness", hit && slow == null);
            } else {
                expect(name + ": bash applies Slowness II for 2 seconds", hit && slow != null && slow.getAmplifier() == 1 && slow.getDuration() > 30 && slow.getDuration() <= 40);
            }
            player.stopUsingItem();
        }));
        return t;
    }

    private static int cyclonePhase(MinecraftServer server, int t) {
        t = spinCase(server, t, "plain longsword spin", 150, 0);
        t = spinCase(server, t + 200, "cyclone II longsword spin", 160, 2);
        STEPS.put(t += 2, () -> {
            float plain = VALUES.getOrDefault("plain longsword spin", 0.0F), cyclone = VALUES.getOrDefault("cyclone II longsword spin", 0.0F);
            expect("cyclone II spin deals about 2.2x a plain spin (plain " + plain + ", cyclone " + cyclone + ")", plain > 0 && near(cyclone / plain, 2.2F, 0.1F));
        });
        return t;
    }

    private static int spinCase(MinecraftServer server, int t, String name, double x, int level) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, x, enchanted(server, new ItemStack(item("fight_club:iron_longsword")), fc("cyclone"), level));
            DUMMIES.put(name, dummy(player, EntityType.PIG, 0, 2.0));
        }));
        STEPS.put(t += 2, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            moveTo(server, x);
            LongswordSpin.release(player, player.getMainHandItem(), 1000);
        }));
        STEPS.put(t += 80, () -> onServer(server, () -> {
            float lost = lost(name);
            VALUES.put(name, lost);
            log(name + ": damage " + lost);
        }));
        return t;
    }

    private static int auditPhase(Minecraft mc, MinecraftServer server, int t) {
        t = drownedCase(server, t);
        t = riposteWeakCase(server, t + 10);
        t = riptideCase(server, t + 10, "plain riptide", 200, 0, 1);
        t = riptideCase(server, t + 10, "skewer I riptide", 210, 1, 2);
        t = riptideCase(server, t + 10, "skewer II riptide", 220, 2, 3);
        t = staggerCase(mc, server, t + 10);
        return t;
    }

    private static int drownedCase(MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 180, ItemStack.EMPTY);
            LivingEntity drowned = dummy(player, EntityType.DROWNED, 3, 0);
            DUMMIES.put("drowned_cod", dummy(player, EntityType.COD, 3, 4));
            throwFrom(drowned, Items.TRIDENT.getDefaultInstance(), DUMMIES.get("drowned_cod"));
        }));
        STEPS.put(t += 30, () -> onServer(server, () -> {
            float cod = lost("drowned_cod"), pig = lost("tide_throw_pig");
            expect("drowned trident: no tide bonus against aquatic mobs (player vs pig " + pig + ", drowned vs cod " + cod + ")", cod > 0 && near(cod, pig));
        }));
        return t;
    }

    private static int riposteWeakCase(MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, 190, enchanted(server, new ItemStack(Items.IRON_SWORD), fc("riposte"), 3));
            DUMMIES.put("weak_base", dummy(player, EntityType.PIG, 0, 2.0));
            DUMMIES.put("weak_riposte", dummy(player, EntityType.PIG, 8, 2.0));
        }));
        STEPS.put(t += 4, () -> onServer(server, () -> VALUES.put("weak_base", weakMelee(server, "weak_base"))));
        STEPS.put(t += 2, () -> onServer(server, () -> moveTo(server, 198)));
        STEPS.put(t += 4, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            CombatVanillaRules.playSwordBlockEffects(player, DUMMIES.get("weak_riposte"));
            float hit = weakMelee(server, "weak_riposte"), base = VALUES.get("weak_base");
            expect("riposte III on an uncharged swing is x1.6 with no crit (base " + base + ", riposte " + hit + ")", base > 0 && near(hit / base, 1.6F, 0.05F));
        }));
        return t;
    }

    private static int riptideCase(MinecraftServer server, int t, String name, double x, int level, int expected) {
        STEPS.put(t, () -> onServer(server, () -> {
            ServerPlayer player = reset(server, x, enchanted(server, new ItemStack(Items.TRIDENT), fc("skewer"), level));
            for (int i = 0; i < 3; i++) DUMMIES.put(name + i, dummy(player, EntityType.PIG, 0, 0));
        }));
        STEPS.put(t += 4, () -> onServer(server, () -> {
            ServerPlayer player = player(server);
            ((AttackTickerAccessor) player).fightClub$setAttackStrengthTicker(1000);
            player.startAutoSpinAttack(20, 8.0F, player.getMainHandItem());
        }));
        STEPS.put(t += 25, () -> onServer(server, () -> {
            int hit = 0;
            float low = Float.MAX_VALUE, high = 0.0F;
            StringBuilder detail = new StringBuilder();
            for (int i = 0; i < 3; i++) {
                float lost = lost(name + i);
                detail.append(" ").append(lost);
                if (lost <= 0) continue;
                hit++;
                low = Math.min(low, lost);
                high = Math.max(high, lost);
            }
            expect(name + ": hits " + expected + " of 3 targets in its path (damage" + detail + ")", hit == expected);
            if (expected > 1) expect(name + ": pass-through targets take full damage (damage" + detail + ")", hit > 1 && low >= high * 0.9F);
        }));
        return t;
    }

    private static int staggerCase(Minecraft mc, MinecraftServer server, int t) {
        STEPS.put(t, () -> onServer(server, () -> reset(server, 230, new ItemStack(Items.MACE))));
        STEPS.put(t += 5, () -> {
            ((AttackTickerAccessor) mc.player).fightClub$setAttackStrengthTicker(1000);
            VALUES.put("stagger_before", mc.player.getAttackStrengthScale(0.0F));
            onServer(server, () -> {
                ServerPlayer player = player(server);
                ((AttackTickerAccessor) player).fightClub$setAttackStrengthTicker(1000);
                CombatEnchantments.concussive(player, player, enchanted(server, new ItemStack(Items.SHIELD), fc("concussive"), 1));
                VALUES.put("stagger_server", player.getAttackStrengthScale(0.0F));
            });
        });
        STEPS.put(t += 3, () -> {
            float before = VALUES.getOrDefault("stagger_before", 0.0F), client = mc.player.getAttackStrengthScale(0.0F);
            float serverScale = VALUES.getOrDefault("stagger_server", 1.0F);
            expect("concussive resets a struck player's attack on the server (" + serverScale + ")", serverScale < 0.1F);
            expect("concussive stagger resets the struck player's attack bar on their client (" + before + " -> " + client + ")", before >= 1.0F && client < 0.3F);
            onServer(server, () -> player(server).removeAllEffects());
        });
        return t;
    }

    private static float weakMelee(MinecraftServer server, String key) {
        ServerPlayer player = player(server);
        ((AttackTickerAccessor) player).fightClub$setAttackStrengthTicker(0);
        player.attack(DUMMIES.get(key));
        return lost(key);
    }

    private static void throwFrom(LivingEntity owner, ItemStack stack, LivingEntity target) {
        ThrownTrident trident = new ThrownTrident(owner.level(), owner, stack.copy());
        trident.shoot(target.getX() - trident.getX(), target.getY(0.5) - trident.getY(), target.getZ() - trident.getZ(), 2.5F, 0.0F);
        owner.level().addFreshEntity(trident);
    }

    private static void moveTo(MinecraftServer server, double x) {
        run(server, String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f 0.5 0 0", x + 0.5, Y));
    }

    private static ServerPlayer reset(MinecraftServer server, double x, ItemStack stack) {
        moveTo(server, x);
        ServerPlayer player = player(server);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.getCooldowns().removeCooldown(stack.getItem());
        return player;
    }

    private static float melee(MinecraftServer server, String key) {
        ServerPlayer player = player(server);
        LivingEntity target = DUMMIES.get(key);
        ((AttackTickerAccessor) player).fightClub$setAttackStrengthTicker(1000);
        player.attack(target);
        return lost(key);
    }

    private static float lost(String key) {
        LivingEntity target = DUMMIES.get(key);
        return target == null ? -1.0F : target.getMaxHealth() - target.getHealth();
    }

    private static void throwAt(ServerPlayer player, ItemStack stack, LivingEntity target) {
        double dy = player.getEyeY() - target.getY(0.5);
        double dist = Math.sqrt(player.distanceToSqr(target.getX(), player.getEyeY(), target.getZ()));
        throwTrident(player, stack, (float) Math.toDegrees(Math.atan2(dy, dist)));
    }

    private static void throwTrident(ServerPlayer player, ItemStack stack, float pitch) {
        ThrownTrident trident = new ThrownTrident(player.level(), player, stack.copy());
        trident.shootFromRotation(player, pitch, 0.0F, 0.0F, 2.5F, 0.0F);
        player.level().addFreshEntity(trident);
    }

    private static <T extends Mob> T dummy(ServerPlayer player, EntityType<T> type, double dx, double dz) {
        ServerLevel level = player.serverLevel();
        T mob = type.create(level);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        mob.setHealth(500.0F);
        mob.moveTo(player.getX() + dx, player.getY(), player.getZ() + dz, 180.0F, 0.0F);
        level.addFreshEntity(mob);
        return mob;
    }

    private static ItemStack enchanted(MinecraftServer server, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        if (level <= 0) return stack;
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        mutable.set(ench(server, key), level);
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        return stack;
    }

    private static void supports(MinecraftServer server, String id, Item item, boolean expected) {
        boolean actual = ench(server, fc(id)).value().canEnchant(new ItemStack(item));
        expect(id + (expected ? " applies to " : " does not apply to ") + BuiltInRegistries.ITEM.getKey(item), actual == expected);
    }

    private static void compatible(MinecraftServer server, ResourceKey<Enchantment> a, ResourceKey<Enchantment> b, boolean expected) {
        boolean actual = Enchantment.areCompatible(ench(server, a), ench(server, b));
        expect(a.location().getPath() + (expected ? " combines with " : " is exclusive with ") + b.location().getPath(), actual == expected);
    }

    private static Holder<Enchantment> ench(MinecraftServer server, ResourceKey<Enchantment> key) {
        return server.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(key).orElse(null);
    }

    private static ResourceKey<Enchantment> fc(String id) {
        return ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(FightClub.MOD_ID, id));
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static Item spear() {
        return com.craisinlord.fightclub.combat.CombatWeapons.registersOwn("iron", "spear") ? item("fight_club:iron_spear")
                : com.craisinlord.fightclub.combat.CombatWeapons.backportSpear("iron");
    }

    private static String tooltip(Minecraft mc, ItemStack stack) {
        return stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream()
                .map(Component::getString).collect(Collectors.joining(" | "));
    }

    private static boolean near(float value, float expected) {
        return near(value, expected, 0.01F);
    }

    private static boolean near(float value, float expected, float tolerance) {
        return Math.abs(value - expected) <= Math.max(tolerance, Math.abs(expected) * tolerance);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void onServer(MinecraftServer server, Runnable runnable) {
        server.execute(() -> {
            try {
                runnable.run();
            } catch (RuntimeException e) {
                fail("server step threw " + e);
                FightClub.LOGGER.error("ENCHANTTEST", e);
            }
        });
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static synchronized void expect(String name, boolean ok) {
        if (ok) {
            passed++;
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
        FightClub.LOGGER.info("ENCHANTTEST {}", message);
    }

    private static synchronized void writeResults(Minecraft mc) {
        try {
            Files.write(mc.gameDirectory.toPath().resolve(RESULTS), LINES, StandardCharsets.UTF_8);
        } catch (IOException e) {
            FightClub.LOGGER.error("ENCHANTTEST couldn't write results", e);
        }
    }

    private static void deleteTree(File file) {
        if (!file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }
}
