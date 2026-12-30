package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.combat.CombatChargeState;
import com.craisinlord.fightclub.combat.CombatTooltips;
import com.craisinlord.fightclub.combat.CombatWeapons;
import com.craisinlord.fightclub.combat.ExternalWeapons;
import com.craisinlord.fightclub.combat.LongswordSpin;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

final class DevBetterCombatTest {
    private static final Map<String, float[]> DEALT = new HashMap<>();
    private static LivingEntity first, second;
    private static float fell;
    private static boolean released;

    private DevBetterCombatTest() {}

    static int schedule(Map<Integer, Runnable> steps, MinecraftServer server, int t) {
        steps.put(t += 2, () -> DevCompatTest.onServer(server, () -> {
            Map<String, String> raw = new HashMap<>(ExternalWeapons.rawJson());
            raw.put("test:weapon_items/hammers.json", "{\"weapon\":\"mace\",\"items\":[\"simplyswords:iron_greathammer\"]}");
            ExternalWeapons.apply(raw);
            ItemStack hammer = DevCompatTest.stack("simplyswords:iron_greathammer");
            check("greathammer is a mace", "mace".equals(CombatTooltips.kindOf(hammer)) && CombatWeapons.isMace(hammer.getItem())
                    && CombatTooltips.specFor(hammer) != null, CombatTooltips.kindOf(hammer));
        }));
        for (String path : new String[]{"simplyswords:iron_claymore", "simplyswords:iron_spear", "simplyswords:iron_greathammer",
                "simplyswords:iron_sai", "minecraft:iron_sword", "minecraft:mace", "minecraft:trident", "fight_club:wood_longsword"}) {
            t = swing(steps, server, t + 5, path, true, true);
            t = swing(steps, server, t + 5, path, true, false);
            steps.put(t += 1, () -> {
                float[] on = DEALT.get(path + true + true), off = DEALT.get(path + true + false);
                check("one Better Combat hit per target " + path, on[0] > 0 && on[1] > 0 && Math.abs(on[0] - off[0]) < 0.01F && Math.abs(on[1] - off[1]) < 0.01F,
                        on[0] + "/" + on[1] + " against " + off[0] + "/" + off[1]);
            });
        }
        for (String path : new String[]{"simplyswords:iron_spear", "simplyswords:iron_greathammer", "simplyswords:iron_claymore"}) {
            t = swing(steps, server, t + 5, path, false, true);
            steps.put(t += 1, () -> {
                float[] dealt = DEALT.get(path + false + true);
                check("own sweep or pierce outside Better Combat " + path, dealt[0] > 0 && dealt[1] > 0, dealt[0] + "/" + dealt[1]);
            });
        }
        t = charge(steps, server, t + 5, "simplyswords:iron_spear", true, 0);
        t = charge(steps, server, t + 5, "minecraft:mace", false, 0);
        t = charge(steps, server, t + 5, "simplyswords:iron_greathammer", false, 0);
        t = charge(steps, server, t + 5, "minecraft:mace", false, 5);
        t = charge(steps, server, t + 5, "simplyswords:iron_greathammer", false, 5);
        for (String weapon : new String[]{"runic_longsword", "runic_claymore", "runic_sai", "runic_spear"}) {
            for (String gem : new String[]{"momentum", "ward", "immolation", "throwing", "float", "freeze", "empty_power"}) {
                if (gem.equals("throwing") && weapon.equals("runic_spear")) continue;
                t = gem(steps, server, t + 3, weapon, gem);
            }
        }
        return t;
    }

    private static int swing(Map<Integer, Runnable> steps, MinecraftServer server, int t, String path, boolean betterCombat, boolean extras) {
        steps.put(t, () -> DevCompatTest.onServer(server, () -> place(DevCompatTest.arena(server, path), path.contains("spear") || path.contains("trident"))));
        steps.put(t + 40, () -> DevCompatTest.onServer(server, () -> {
            ServerPlayer player = DevCompatTest.player(server);
            CombatConfig.applySynced(Map.of(CombatConfig.DATA_SWEEPS, "" + extras, CombatConfig.PENETRATION, "" + extras));
            if (betterCombat) BetterCombat.swing(server, player, List.of(first.getId(), second.getId()));
            else player.attack(first);
        }));
        steps.put(t + 45, () -> DevCompatTest.onServer(server, () -> {
            ServerPlayer player = DevCompatTest.player(server);
            CombatConfig.applySynced(Map.of(CombatConfig.DATA_SWEEPS, "true", CombatConfig.PENETRATION, "true"));
            DEALT.put(path + betterCombat + extras, dealt());
            if (betterCombat && extras && CombatWeapons.isMace(player.getMainHandItem().getItem())) {
                AttributeModifier streak = player.getAttribute(Attributes.ATTACK_SPEED).getModifier(ResourceLocation.fromNamespaceAndPath("fight_club", "mace_hit_streak"));
                check("one streak step per swing " + path, streak != null && Math.abs(streak.amount() - 0.2) < 0.001, streak);
            }
            clear();
        }));
        return t + 55;
    }

    private static int charge(Map<Integer, Runnable> steps, MinecraftServer server, int t, String path, boolean line, int height) {
        steps.put(t, () -> DevCompatTest.onServer(server, () -> {
            ServerPlayer player = DevCompatTest.arena(server, path);
            place(player, line);
            CombatChargeState.handle(player, CombatChargeState.START);
        }));
        if (height > 0) steps.put(t + 30, () -> DevCompatTest.onServer(server, () -> {
            ServerPlayer player = DevCompatTest.player(server);
            player.connection.teleport(player.getX(), player.getY() + height, player.getZ(), 0.0F, 80.0F);
        }));
        released = false;
        for (int wait = 34; wait <= (height > 0 ? 80 : 34); wait++) steps.put(t + wait, () -> DevCompatTest.onServer(server, () -> {
            ServerPlayer player = DevCompatTest.player(server);
            if (waiting(height, player)) return;
            released = true;
            fell = player.fallDistance;
            CombatChargeState.handle(player, CombatChargeState.RELEASE, first.getId());
            float[] dealt = dealt();
            String detail = dealt[0] + "/" + dealt[1] + " after falling " + fell + ", now " + player.fallDistance;
            if (height > 0) check("falling smash " + path, fell > 1.5F && dealt[0] > 10.0F && player.fallDistance == 0.0F, detail);
            else check("charged hit reaches both " + path, dealt[0] > 0 && dealt[1] > 0, detail);
            clear();
        }));
        steps.put(t + 85, () -> released = false);
        return t + 90;
    }

    private static boolean waiting(int height, ServerPlayer player) {
        return released || height > 0 && player.fallDistance <= 2.0F;
    }

    private static int gem(Map<Integer, Runnable> steps, MinecraftServer server, int t, String weapon, String gem) {
        boolean own = List.of("momentum", "ward", "immolation", "throwing").contains(gem);
        steps.put(t, () -> DevCompatTest.onServer(server, () -> {
            ServerPlayer player = DevCompatTest.arena(server, "simplyswords:" + weapon);
            player.getCooldowns().removeCooldown(player.getMainHandItem().getItem());
            Gems.socket(player.getMainHandItem(), gem);
        }));
        steps.put(t + 12, () -> DevCompatTest.onServer(server, () -> {
            ServerPlayer player = DevCompatTest.player(server);
            ItemStack stack = player.getMainHandItem();
            boolean keeps = CombatWeapons.keepsOwnUse(stack);
            Vec3 before = player.getDeltaMovement();
            var result = stack.use(player.level(), player, InteractionHand.MAIN_HAND);
            int duration = stack.isEmpty() ? 0 : stack.getUseDuration(player);
            boolean fightClub = player.isUsingItem() && duration == 72000;
            String detail = "keeps=" + keeps + " result=" + result.getResult() + " using=" + player.isUsingItem() + " duration=" + duration
                    + " spin=" + LongswordSpin.hasSpin(stack) + " moved=" + player.getDeltaMovement().subtract(before).length()
                    + " effects=" + player.getActiveEffects().stream().map(effect -> effect.getEffect().getRegisteredName()).toList();
            check((own ? "gem keeps right-click " : "Fight Club right-click ") + weapon + " " + gem, keeps == own && fightClub != own, detail);
            player.stopUsingItem();
            player.removeAllEffects();
            player.serverLevel().getEntities(player, player.getBoundingBox().inflate(32), entity -> !(entity instanceof LivingEntity))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        }));
        return t + 13;
    }

    private static void place(ServerPlayer player, boolean line) {
        first = DevCompatTest.dummy(player, 2.0);
        Zombie other = DevCompatTest.dummy(player, line ? 3.0 : 2.0);
        if (!line) other.moveTo(player.getX() + 1.0, player.getY(), player.getZ() + 2.0, 180.0F, 0.0F);
        second = other;
    }

    private static float[] dealt() {
        return new float[]{first.getMaxHealth() - first.getHealth(), second.getMaxHealth() - second.getHealth()};
    }

    private static void clear() {
        first.discard();
        second.discard();
    }

    private static void check(String name, boolean passed, Object detail) {
        DevCompatTest.log("{} {}: {}", passed ? "PASS" : "FAIL", name, detail);
    }

    private static final class BetterCombat {
        static void swing(MinecraftServer server, ServerPlayer player, List<Integer> targets) {
            net.bettercombat.network.ServerNetwork.handleAttackRequest(new net.bettercombat.network.Packets.C2S_AttackRequest(0, false,
                    player.getInventory().selected, targets.get(0), targets.stream().mapToInt(Integer::intValue).toArray()), server, player, player.connection);
        }
    }

    private static final class Gems {
        @SuppressWarnings("unchecked")
        static void socket(ItemStack stack, String gem) {
            try {
                Object component = Class.forName("net.sweenus.simplyswords.power.GemPowerComponent").getMethod("runic", ResourceLocation.class)
                        .invoke(null, ResourceLocation.fromNamespaceAndPath("simplyswords", gem));
                Object type = Class.forName("net.sweenus.simplyswords.registry.ComponentTypeRegistry").getField("GEM_POWER").get(null);
                stack.set((DataComponentType<Object>) ((Supplier<?>) type).get(), component);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException(exception);
            }
        }
    }
}
