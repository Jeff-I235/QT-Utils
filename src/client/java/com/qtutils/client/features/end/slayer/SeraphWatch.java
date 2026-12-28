package com.qtutils.client.features.end.slayer;

import com.qtutils.client.config.ConfigFolder;
import com.qtutils.client.config.PropertiesFile;
import com.qtutils.client.data.GameData;
import com.qtutils.client.features.util.ServerClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Finds and follows the player's own Voidgloom Seraph and keeps the personal bests, whichever features are on.
 */
public final class SeraphWatch {

    /**
     * A kill of the player's own boss.
     *
     * @param tier    1 to 4, or 0 if it was never read
     * @param seconds how long it took, or -1 if the boss was not seen from its start
     * @param outcome what it did to the personal best
     * @param best    the personal best now, or -1 if there is none
     * @param place   where the boss died
     */
    public record Kill(int tier, double seconds, KillBests.Outcome outcome, double best, Vec3 place) {}

    private final SeraphFollow follow = new SeraphFollow();
    private final KillBests bests = new KillBests();
    private final PropertiesFile bestsFile = new PropertiesFile(ConfigFolder.file("qtutils-slayer-bests.properties"),
            "QTUtils slayer personal bests, in tenths of a second");
    private final List<Consumer<Kill>> killListeners = new ArrayList<>();
    private final List<IntConsumer> minuteListeners = new ArrayList<>();
    private ClientLevel level;
    private boolean bossIsUp;

    public SeraphWatch() {
        bestsFile.load(bests::load);
    }

    //Subscribes to the player's kills, told in the tick the boss starts dying
    public void onKill(Consumer<Kill> listener) {
        killListeners.add(listener);
    }

    //Subscribes to the boss having a minute left, told the seconds left. It can come late if the boss was out of sight
    public void onMinuteLeft(IntConsumer listener) {
        minuteListeners.add(listener);
    }

    public SeraphFollow follow() {
        return follow;
    }

    //Whether the sidebar says the player's boss is up, seen or not
    public boolean isBossUp() {
        return bossIsUp;
    }

    /**
     * Looks for the boss and at it. Call every tick, before the features.
     *
     * @param client the client
     */
    public void tick(Minecraft client) {
        if (client.level != level) {
            level = client.level;
            follow.reset();
        }
        bossIsUp = SeraphFinder.saysBossIsUp(GameData.shared().sidebar().lines());
        if (level == null || client.player == null) return;
        long now = ServerClock.shared().ticks();
        EnderMan boss = bossIn(level);
        if (follow.wantsSearch(bossIsUp, boss != null)) {
            EnderMan found = SeraphFinder.find(level, GameData.shared().entities(), client.player.getScoreboardName());
            if (found != null) {
                follow.found(found.getId(), now);
                boss = found;
            }
        }
        int id = follow.bossId();
        if (id == 0) return;
        int secondsLeft = VoidgloomTag.seconds(VoidgloomTag.time(SeraphFinder.nameOf(level.getEntity(id + VoidgloomTag.TIMER_OFFSET))));
        SeraphFollow.Event event = follow.onTick(boss != null,
                VoidgloomTag.tier(SeraphFinder.nameOf(level.getEntity(id + VoidgloomTag.NAME_OFFSET))),
                secondsLeft, boss != null && boss.isDeadOrDying());
        switch (event) {
            case KILLED -> onKilled(boss.position(), follow.seconds(now));
            case MINUTE_LEFT -> {
                for (IntConsumer listener : minuteListeners) listener.accept(secondsLeft);
            }
            case NONE -> {}
        }
    }

    //The boss in the world, or null while it is out of sight or there is none
    EnderMan bossIn(ClientLevel world) {
        return follow.bossId() != 0 && world.getEntity(follow.bossId()) instanceof EnderMan boss ? boss : null;
    }

    private void onKilled(Vec3 place, double seconds) {
        int tier = follow.tier();
        double old = bests.best(tier);
        KillBests.Outcome outcome = bests.record(tier, seconds);
        if (bests.best(tier) != old) saveBests();
        Kill kill = new Kill(tier, seconds, outcome, bests.best(tier), place);
        for (Consumer<Kill> listener : killListeners) listener.accept(kill);
    }

    private void saveBests() {
        Properties properties = new Properties();
        bests.save(properties);
        bestsFile.save(properties);
    }
}
