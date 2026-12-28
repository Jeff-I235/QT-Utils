package com.qtutils.client.features.end.golem;

import com.qtutils.client.data.GameData;
import com.qtutils.client.features.end.boss.BossEvents;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * Feeds {@link GolemFight} from the game and finds the risen golem, whichever features are on. The entities are only looked
 * through while the golem may be up.
 */
public final class GolemWatch {

    private final GolemFight fight = new GolemFight(ServerClock.shared());
    private ClientLevel level;
    private ClientPacketListener connection;
    private Entity golem;
    //Where the golem was last seen, kept after it is removed so its death has a place
    private Vec3 lastPlace;

    public GolemFight fight() {
        return fight;
    }

    //The risen golem: the Iron Golem, or the name tag above it while only that is in sight, or null
    public Entity golem() {
        return golem;
    }

    public void onChat(String text) {
        fight.onChat(text, QtServer.now());
    }

    /**
     * Reads the tab list and looks for the golem. Call every tick, before the features.
     *
     * @param client the client
     */
    public void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            if (level != null) changeLobby(null, null);
            return;
        }
        if (client.level != level) changeLobby(client.level, client.getConnection());
        long now = QtServer.now();
        long ticks = ServerClock.shared().ticks();
        String line = protectorLine();
        fight.onTabRead(GolemStage.fromTabLine(line), now);
        if (fight.tracker().isWaiting()) {
            //One still lying around is the last one
            golem = null;
            lastPlace = null;
        }
        findGolem(line != null);
        if (golem != null) fight.onGolemSeen(now, ticks);
        fight.onCountdown(now, ticks);
    }

    //How the fight that just ended went
    public BossEvents.Fight finishedFight() {
        Vec3 place = golem != null && !golem.isRemoved() ? golem.position() : lastPlace;
        return new BossEvents.Fight(fight.elapsed(QtServer.now(), ServerClock.shared().ticks()), fight.isTimed(), fight.isFromSpawn(),
                place == null ? Double.NaN : place.x, place == null ? Double.NaN : place.y,
                place == null ? Double.NaN : place.z);
    }

    public void onDeath() {
        fight.onDeath();
        golem = null;
        lastPlace = null;
    }

    private void changeLobby(ClientLevel next, ClientPacketListener nextConnection) {
        //A new connection brings a new tab list, which cannot still show the old lobby
        fight.lobbyChanged(next != null && nextConnection != connection);
        level = next;
        if (next != null) connection = nextConnection;
        golem = null;
        lastPlace = null;
    }

    //The tab list's row about the golem, or null
    private static String protectorLine() {
        for (String text : GameData.shared().tabList().texts()) {
            if (text.toLowerCase(Locale.ROOT).startsWith("protector")) return text;
        }
        return null;
    }

    /**
     * Looks for the risen golem while it may be there: at stage 5, once it has spawned, or when the tab list has a golem line it
     * does not understand. This also finds it when joining a lobby after it rose, when there is no head left.
     *
     * @param hasLine whether the tab list has a line about the golem
     */
    private void findGolem(boolean hasLine) {
        if (golem != null && (golem.isRemoved() || golem.level() != level)) golem = null;
        if (golem != null) lastPlace = golem.position();
        GolemTracker tracker = fight.tracker();
        if (tracker.isDead() || golem instanceof IronGolem) return;
        GolemStage stage = tracker.stage();
        if (!tracker.isSpawned() && stage != GolemStage.SUMMONED && (stage != null || !hasLine)) return;
        Entity tag = null;
        for (Entity entity : GameData.shared().entities()) {
            if (entity instanceof IronGolem) {
                golem = entity;
                return;
            }
            if (tag == null && isNamed(entity)) tag = entity;
        }
        if (golem == null) golem = tag;
    }

    private static boolean isNamed(Entity entity) {
        Component name = entity.getCustomName();
        return name != null && GolemTracker.isProtectorName(name.getString());
    }
}
