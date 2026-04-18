package com.example.examplemod;

import com.robertx22.mine_and_slash.capability.entity.EntityData;
import com.robertx22.mine_and_slash.uncommon.datasaving.Load;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Mod.EventBusSubscriber(modid = "examplemod")
public class MnsDistanceScalingHandler {

    private static final String TAG_DONE = "examplemod.mns_distance_scaled";
    private static final String TAG_RARITY_RATE = "examplemod.mns_rarity_rate";

    // ===== 距離スケーリング =====
    private static final int MIN_LEVEL = 1;
    private static final int MAX_LEVEL = 100; // 要件: 100上限
    private static final double XZ_SUM_FOR_LV100 = 20000.0;      // |x|+|z|=20000 -> Lv100
    private static final double XZ_SUM_FOR_MAX_RARITY = 40000.0; // |x|+|z|=40000 -> rarityRate=1.0
    private static final double PLAYER_CHECK_RADIUS = 96.0;      // 近くの最低プレイヤーレベルに合わせる
    private static final List<PendingScale> QUEUE = new ArrayList<>();

    // ===== 杖マナ回復 =====
    private static final double HIT_MIN = 0.04;   // 4%
    private static final double HIT_MAX = 0.06;   // 6%
    private static final double CRIT_MIN = 0.05;  // 5%
    private static final double CRIT_MAX = 0.10;  // 10%
    private static final double PER_CAST_CAP = 0.20; // ヒット+クリ合算20%上限
    private static final double PASSIVE_REGEN_PER_SEC = 0.01; // 1%/sec
    private static final int CAST_WINDOW_TICKS = 20; // 1秒でキャスト区切り
    private static final Map<UUID, CastState> CAST_MANA = new HashMap<>();
    private static final Map<UUID, Integer> PASSIVE_TICK = new HashMap<>();
    private static final Map<UUID, Integer> CRIT_MARK = new HashMap<>();

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof LivingEntity living)) return;
        if (living.getPersistentData().getBoolean(TAG_DONE)) return;

        // MNS初期化後に上書きするため1tick遅延
        QUEUE.add(new PendingScale(level.dimension().location().toString(), living.getUUID(), 1));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        // 1) 距離スケーリング処理
        if (!QUEUE.isEmpty()) {
            Iterator<PendingScale> it = QUEUE.iterator();
            while (it.hasNext()) {
                PendingScale job = it.next();
                job.waitTicks--;
                if (job.waitTicks > 0) continue;

                ServerLevel level = event.getServer().getLevel(event.getServer().levelKeys().stream()
                        .filter(k -> k.location().toString().equals(job.dimensionId))
                        .findFirst()
                        .orElse(null));

                if (level == null) {
                    it.remove();
                    continue;
                }

                var entity = level.getEntity(job.entityId);
                if (!(entity instanceof LivingEntity mob) || !mob.isAlive()) {
                    it.remove();
                    continue;
                }

                if (mob.getPersistentData().getBoolean(TAG_DONE)) {
                    it.remove();
                    continue;
                }

                EntityData mobData = Load.Unit(mob);
                if (mobData == null) {
                    it.remove();
                    continue;
                }

                int distanceLevel = calcDistanceLevelFromXZ(mob);
                int minNearbyPlayerLevel = findMinNearbyPlayerLevel(level, mob, PLAYER_CHECK_RADIUS);

                int finalLevel = distanceLevel;
                if (minNearbyPlayerLevel > 0) {
                    // 低レベルプレイヤー優先
                    finalLevel = Math.min(distanceLevel, minNearbyPlayerLevel);
                }
                finalLevel = clamp(finalLevel, MIN_LEVEL, MAX_LEVEL);

                mobData.setLevel(finalLevel);
                mobData.setEquipsChanged();
                mobData.sync.setDirty();

                double rarityRate = calcRarityRateFromXZ(mob);
                mob.getPersistentData().putDouble(TAG_RARITY_RATE, rarityRate);

                mob.getPersistentData().putBoolean(TAG_DONE, true);
                it.remove();
            }
        }

        // 2) 杖パッシブ回復 + キャスト窓/クリ窓のtick進行
        for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
            UUID id = sp.getUUID();

            CastState st = CAST_MANA.get(id);
            if (st != null && st.castTickLeft > 0) st.castTickLeft--;

            int c = CRIT_MARK.getOrDefault(id, 0);
            if (c > 0) CRIT_MARK.put(id, c - 1);

            if (!isStaff(sp.getMainHandItem())) continue;

            int t = PASSIVE_TICK.getOrDefault(id, 0) + 1;
            if (t >= 20) {
                addManaPercent(sp, PASSIVE_REGEN_PER_SEC);
                t = 0;
            }
            PASSIVE_TICK.put(id, t);
        }
    }

    @SubscribeEvent
    public static void onCrit(CriticalHitEvent event) {
        Player p = event.getEntity();
        if (!(p instanceof ServerPlayer sp)) return;
        if (!isStaff(sp.getMainHandItem())) return;

        // 次の短時間ヒットをクリ扱い
        CRIT_MARK.put(sp.getUUID(), 10); // 0.5秒
    }

    @SubscribeEvent
    public static void onStaffHit(LivingHurtEvent event) {
        DamageSource src = event.getSource();
        if (!(src.getEntity() instanceof ServerPlayer sp)) return;
        if (!isStaff(sp.getMainHandItem())) return;

        UUID id = sp.getUUID();
        CastState st = CAST_MANA.computeIfAbsent(id, k -> new CastState());

        // キャスト窓リセット
        if (st.castTickLeft <= 0) {
            st.recoveredThisCast = 0.0;
            st.castTickLeft = CAST_WINDOW_TICKS;
        }

        boolean isCrit = CRIT_MARK.getOrDefault(id, 0) > 0;
        double roll = isCrit ? rand(CRIT_MIN, CRIT_MAX) : rand(HIT_MIN, HIT_MAX);

        // 20%上限（ヒット+クリ合算）
        double remain = PER_CAST_CAP - st.recoveredThisCast;
        if (remain <= 0) return;

        double apply = Math.min(roll, remain);
        if (apply <= 0) return;

        if (addManaPercent(sp, apply)) {
            st.recoveredThisCast += apply;
            st.castTickLeft = CAST_WINDOW_TICKS;
        }
    }

    // ===== 距離系ヘルパー =====

    private static int calcDistanceLevelFromXZ(LivingEntity mob) {
        int xzSum = Math.abs(mob.getBlockX()) + Math.abs(mob.getBlockZ());
        int lv = (int) Math.floor((xzSum / XZ_SUM_FOR_LV100) * 100.0);
        return clamp(lv, MIN_LEVEL, MAX_LEVEL);
    }

    private static double calcRarityRateFromXZ(LivingEntity mob) {
        int xzSum = Math.abs(mob.getBlockX()) + Math.abs(mob.getBlockZ());
        return Math.min(1.0, xzSum / XZ_SUM_FOR_MAX_RARITY);
    }

    private static int findMinNearbyPlayerLevel(ServerLevel level, LivingEntity mob, double radius) {
        double r2 = radius * radius;
        int min = Integer.MAX_VALUE;

        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            if (p.distanceToSqr(mob) > r2) continue;

            EntityData pd = Load.Unit(p);
            if (pd == null) continue;
            min = Math.min(min, pd.getLevel());
        }
        return min == Integer.MAX_VALUE ? -1 : min;
    }

    // ===== マナ系ヘルパー =====

    private static double rand(double min, double max) {
        return ThreadLocalRandom.current().nextDouble(min, max);
    }

    private static boolean isStaff(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String id = String.valueOf(stack.getItem());
        // 必要に応じて厳密ID判定に変更
        return id.contains("staff") || id.contains("wand");
    }

    /**
     * TODO: MNSのマナAPIに接続する。
     * percent=0.05なら最大マナの5%回復。
     */
    private static boolean addManaPercent(ServerPlayer player, double percent) {
        // ここをMNSマナ取得/設定に置き換え
        return true;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static class PendingScale {
        private final String dimensionId;
        private final UUID entityId;
        private int waitTicks;

        private PendingScale(String dimensionId, UUID entityId, int waitTicks) {
            this.dimensionId = dimensionId;
            this.entityId = entityId;
            this.waitTicks = waitTicks;
        }
    }

    private static class CastState {
        double recoveredThisCast = 0.0;
        int castTickLeft = 0;
    }
}