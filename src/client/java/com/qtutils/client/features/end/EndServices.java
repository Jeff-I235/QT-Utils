package com.qtutils.client.features.end;

import com.qtutils.client.data.GameData;
import com.qtutils.client.features.end.boss.BossEvents;
import com.qtutils.client.features.end.boss.BossEvents.Boss;
import com.qtutils.client.features.end.boss.LootScan;
import com.qtutils.client.features.end.boss.LootWindow;
import com.qtutils.client.features.end.dragon.DragonDrops;
import com.qtutils.client.features.end.golem.GolemLootParser;
import com.qtutils.client.features.end.golem.GolemTracker.Alert;
import com.qtutils.client.features.end.golem.GolemWatch;
import com.qtutils.client.features.end.golem.SharedS4;
import com.qtutils.client.features.end.slayer.SeraphWatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * What the End and slayer features share: the golem and the Voidgloom Seraph as they are followed, the boss events, the loot found after a kill and stage 4. It
 * belongs to none of them and runs whichever are on, so the trackers can count while the tools are
 * off.
 */
public final class EndServices {

    //How long after a kill its loot is looked for (20 ticks = 1 second)
    private static final int LOOT_TICKS = 300;
    //How far away the loot can lie, in blocks
    private static final double GOLEM_RADIUS = 24.0;
    private static final double DRAGON_RADIUS = 30.0;

    private final BossEvents bosses = new BossEvents();
    private final LootScan<GolemLootParser.Drop> golemLoot = new LootScan<>(new LootWindow<>(LOOT_TICKS,
            GolemLootParser::parse, GolemLootParser.Drop::item), GOLEM_RADIUS);
    private final LootScan<DragonDrops.Drop> dragonLoot = new LootScan<>(new LootWindow<>(LOOT_TICKS,
            DragonDrops::parse, drop -> drop.item().key()), DRAGON_RADIUS);
    private final SharedS4 stage4 = new SharedS4();
    private final GolemWatch golem = new GolemWatch();
    private final SeraphWatch seraph = new SeraphWatch();
    private ClientLevel level;

    public EndServices() {
        bosses.timeWith(Boss.GOLEM, golem::finishedFight);
        bosses.onDeath(Boss.GOLEM, death -> golem.onDeath());
        golem.fight().onStage((reached, start, waited) -> {
            if (reached == Alert.STAGE_5) bosses.golemSpawnWaited(waited);
        });
        bosses.onDeath(Boss.GOLEM, death -> openFor(golemLoot, death));
        bosses.onDeath(Boss.DRAGON, death -> openFor(dragonLoot, death));
    }

    //A boss the player did not hit gives no loot
    private static void openFor(LootScan<?> loot, BossEvents.Death death) {
        if (!death.result().damaged()) return;
        BossEvents.Fight fight = death.fight();
        if (fight != null && fight.hasPlace()) loot.openAt(fight.x(), fight.y(), fight.z());
        else loot.open();
    }

    //The golem's and the dragons' deaths, and the golem's spawns
    public BossEvents bosses() {
        return bosses;
    }

    //The golem, its stage and its fight
    public GolemWatch golem() {
        return golem;
    }

    //The player's own Voidgloom Seraph
    public SeraphWatch seraph() {
        return seraph;
    }

    //The golem's drops
    public LootScan<GolemLootParser.Drop> golemLoot() {
        return golemLoot;
    }

    //The dragons' drops
    public LootScan<DragonDrops.Drop> dragonLoot() {
        return dragonLoot;
    }

    //When the golem's stage 4 began, also from other players
    public SharedS4 stage4() {
        return stage4;
    }

    //Follows the bosses, before the features look at them
    public void follow(Minecraft client) {
        golem.tick(client);
        seraph.tick(client);
    }

    /**
     * Reads the loot labels, and forgets the old lobby when the world changes. Call at the end of
     * each client tick, after the features.
     *
     * @param client the client
     */
    public void tick(Minecraft client) {
        if (client.level != level) {
            level = client.level;
            bosses.reset();
            golemLoot.close();
            dragonLoot.close();
        }
        golemLoot.tick(client, GameData.shared().entities());
        dragonLoot.tick(client, GameData.shared().entities());
    }
}
