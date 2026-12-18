package com.qtutils.client.features.skyblock;

import com.qtutils.client.features.domain.ItemSnapshot;
import com.qtutils.client.features.util.ChatObserver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Replays a tracker recording through the real counting engine, with the recorded timestamps, and
 * compares the count with every Bestiary checkpoint in the recording. It drives the engine the way
 * {@code ZealotTrackerFeature} does, so a change to the engine can be scored without the game.
 *
 * <p>Usage: {@code java Replay <recording> [options]}. Options are {@code -Darea=nest|hideout} to
 * set the farming area, {@code -Dfollow=true} to start there and then follow the areas the
 * action bar names, {@code -Dcoins=<properties file>} for the saved coin data,
 * {@code -Devent=<percent>} for the event XP bonus (30 by default), {@code -Dtags=false} to leave
 * the name tags out, {@code -Ddeaths=false} to leave the mob deaths out, {@code -Dverbose=true} to
 * print every count, {@code -Dfamilies=true} to compare each mob family with the Bestiary at every
 * checkpoint and {@code -Dtypes=true} to print the mobs the engine counts at each event. Special
 * Zealot pity values ({@code PITY} lines) are compared with the count as they come, and correct
 * it as in the game unless {@code -Dpitycorrect=false}.
 */
public final class Replay {

    private static final long TICK_MS = 50L;
    private static final Pattern WISDOM = Pattern.compile("Combat Wisdom:\\s*☯?([0-9][0-9,.]*)");
    private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ([0-9][0-9,.]*)");
    private static final Pattern PURSE_GAIN = Pattern.compile("\\(\\+([0-9][0-9,]{0,8})");
    private static final Pattern ENCHANTS = Pattern.compile(
            "scavenger=(\\d+) champion=(\\d+) toxophilite=(\\d+)");
    private static final Pattern ITEM = Pattern.compile("slot=(\\d+) name=(.*?) data=(.*)$");
    private static final Pattern ITEM_ID = Pattern.compile("\\bid:\"([A-Z0-9_]+)\"");
    private static final Pattern BANK = Pattern.compile("\\bultimate_bank:(\\d+)");
    private static final Pattern TAG = Pattern.compile("^id=(\\d+) dist=([0-9.]+) .*? text=(.*)$");
    private static final Pattern CHECKPOINT = Pattern.compile("Zealots: Bestiary (\\d+), tracker (\\d+)");
    private static final Pattern PET_OUT = Pattern.compile("Pet out: ([A-Z_]+) level (\\d+)");

    private final ZealotKillEngine engine = new ZealotKillEngine();
    private final CoinSources coinSources = new CoinSources();
    private final List<ChatObserver> chat = new ArrayList<>();
    private final ZealotKillEngine.Area forcedArea;
    private final boolean followArea;
    private final boolean useTags;
    private final boolean verbose;
    private final int eventPercent;
    private ZealotKillEngine.Area lastSeenArea = ZealotKillEngine.Area.NONE;
    private double tabWisdom = -1;
    private int scavengerLevel;
    private int championLevel;
    private int xpEnchantLevel;
    private int weaponCoins;
    private final List<ItemSnapshot> armor = new ArrayList<>();
    private long armorMillis = -1;
    private int startTotal = -1;
    private final PityCheck pityCheck = newPityCheck();
    private static final boolean PITY_CORRECT = Boolean.parseBoolean(System.getProperty("pitycorrect", "true"));
    private int specialsAtPity;
    private int specialKillsAtPity;
    private static final boolean DEATHS = Boolean.parseBoolean(System.getProperty("deaths", "true"));
    private static final Pattern DEATH = Pattern.compile("id=(\\d+) type=(\\S+) dist=([\\d.]+)");
    private static final boolean TYPES = Boolean.parseBoolean(System.getProperty("types", "false"));
    private static final boolean FAMILIES = Boolean.parseBoolean(System.getProperty("families", "false"));
    private static final Pattern FAMILY = Pattern.compile("^\\s*The End > ([A-Za-z ]+): \\+(\\d+)");
    private static final Pattern TALLY = Pattern.compile("^Nest tally - (.+): (\\d+)$");
    private final Map<String, Integer> truthFamilies = new java.util.HashMap<>();
    private Map<String, Integer> startTally = new java.util.HashMap<>();
    private int lastTruth;
    private int lastReplay;
    private int lastLive;

    /**
     * Creates a replay.
     *
     * @param forcedArea   the area to use throughout, or {@code NONE} to follow the action bar
     * @param useTags      {@code true} to pass name tags to the engine
     * @param verbose      {@code true} to print every count
     * @param eventPercent the event XP bonus in percent
     */
    private Replay(ZealotKillEngine.Area forcedArea, boolean useTags, boolean verbose, int eventPercent) {
        this.forcedArea = forcedArea;
        this.followArea = Boolean.parseBoolean(System.getProperty("follow", "false"));
        this.useTags = useTags;
        this.verbose = verbose;
        this.eventPercent = eventPercent;
        chat.add(new ZealotChatObserver(engine));
        chat.add(coinSources);
    }

    /**
     * Runs the replay.
     *
     * @param args the recording path
     * @throws IOException if a file cannot be read
     */
    public static void main(String[] args) throws IOException {
        String areaName = System.getProperty("area", "").toLowerCase(Locale.ROOT);
        ZealotKillEngine.Area area = switch (areaName) {
            case "nest" -> ZealotKillEngine.Area.DRAGONS_NEST;
            case "hideout" -> ZealotKillEngine.Area.BRUISER_HIDEOUT;
            default -> ZealotKillEngine.Area.NONE;
        };
        boolean tags = Boolean.parseBoolean(System.getProperty("tags", "true"));
        boolean verbose = Boolean.parseBoolean(System.getProperty("verbose", "false"));
        int event = Integer.parseInt(System.getProperty("event", "30"));
        Replay replay = new Replay(area, tags, verbose, event);
        String coins = System.getProperty("coins", "");
        if (!coins.isEmpty()) replay.coinSources.load(Files.readString(Path.of(coins)));
        replay.run(Path.of(args[0]));
    }

    /**
     * Feeds every event of a recording to the engine, ticking it every 50 ms in between.
     *
     * @param file the recording
     * @throws IOException if it cannot be read
     */
    private void run(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        long nextTick = 0;
        for (String line : lines) {
            String[] parts = line.split("\t", 3);
            if (parts.length < 3) continue;
            long now;
            try {
                now = Long.parseLong(parts[0]);
            } catch (NumberFormatException exception) {
                continue;
            }
            while (nextTick <= now) {
                tick(nextTick);
                nextTick += TICK_MS;
            }
            handle(now, parts[1], parts[2]);
        }
        System.out.printf(Locale.ROOT, "%s%nTOTAL truth %d replay %d (live %d) error %+d%n",
                file.getFileName(), lastTruth, lastReplay, lastLive, lastReplay - lastTruth);
    }

    /**
     * Does what the feature does on each client tick.
     *
     * @param now the tick time
     */
    private void tick(long now) {
        applyContext(now);
        engine.tick(now);
        if (!armor.isEmpty() && armorMillis >= 0) {
            coinSources.readArmor(armor);
            armorMillis = -1;
        }
    }

    /**
     * Passes one recorded event to the engine.
     *
     * @param now   the event time
     * @param kind  the event kind
     * @param value the event text
     */
    private void handle(long now, String kind, String value) {
        Map<String, Integer> before = TYPES ? tally() : null;
        int totalBefore = engine.total();
        handleEvent(now, kind, value);
        if (TYPES) {
            Map<String, Integer> after = tally();
            for (Map.Entry<String, Integer> e : after.entrySet()) {
                int d = e.getValue() - before.getOrDefault(e.getKey(), 0);
                if (d != 0) System.out.println("TYPE\t" + now + "\t" + e.getKey() + "\t" + d);
            }
            int dt = engine.total() - totalBefore;
            if (dt != 0) System.out.println("TOTAL\t" + now + "\t" + dt);
        }
    }

    /**
     * Passes one recorded event to the engine, without the type trace.
     *
     * @param now   the event time
     * @param kind  the event kind
     * @param value the event text
     */
    private void handleEvent(long now, String kind, String value) {
        switch (kind) {
            case "ACTIONBAR" -> onActionBar(now, value);
            case "SOUND" -> onSound(now, value);
            case "PURSE" -> onPurse(now, value);
            case "CHAT" -> dispatch(value.trim(), now, false);
            case "CHATHIDDEN" -> dispatch(value.trim(), now, true);
            case "WISDOM" -> onWisdom(value);
            case "HELD" -> weaponCoins = value.toUpperCase(Locale.ROOT).contains("RAIDER")
                    ? CoinEngine.RAIDER_COINS : 0;
            case "ENCHANTS" -> onEnchants(value);
            case "ITEM" -> onItem(now, value);
            case "TAG" -> onTag(now, value);
            case "DEATH" -> onDeath(now, value);
            case "PITY" -> onPity(now, value);
            case "COINDATA" -> onCoinData(value);
            case "BESTIARY" -> onBestiary(now, value);
            case "RESET" -> engine.reset();
            default -> {
            }
        }
    }

    /**
     * Sends the current settings to the engine, as the feature's {@code applyContext} does.
     *
     * @param now the current time
     */
    private void applyContext(long now) {
        ZealotKillEngine.Stats stats = new ZealotKillEngine.Stats();
        stats.petWisdom = coinSources.endermanPetWisdom();
        stats.comboWisdomPerTier = coinSources.comboWisdomPerTier();
        stats.eventXpPercent = eventPercent;
        stats.tabWisdom = tabWisdom;
        stats.xpEnchantLevel = xpEnchantLevel;
        stats.scavengerLevel = scavengerLevel;
        stats.championCoinLevel = championLevel;
        stats.weaponCoins = weaponCoins;
        stats.coinSources = coinSources.sources();
        stats.alternatePetCoins = coinSources.possiblePetCoins();
        engine.configure(stats, area(now), true);
    }

    /**
     * Returns the farming area: the forced one, or with {@code -Dfollow=true} the last one the action
     * bar named, starting from the forced one.
     *
     * @param now the current time
     * @return the area
     */
    private ZealotKillEngine.Area area(long now) {
        if (!followArea) return forcedArea;
        //The sidebar names the area all the time but is not recorded, so the last named area stays
        return (lastSeenArea != ZealotKillEngine.Area.NONE) ? lastSeenArea : forcedArea;
    }

    /**
     * Handles an action bar message.
     *
     * @param now  the event time
     * @param text the message
     */
    private void onActionBar(long now, String text) {
        if (text.contains("Zealot Bruiser Hideout") || text.contains("Void Slate")) {
            lastSeenArea = ZealotKillEngine.Area.BRUISER_HIDEOUT;
            applyContext(now);
        } else if (text.contains("Dragon's Nest")) {
            lastSeenArea = ZealotKillEngine.Area.DRAGONS_NEST;
            applyContext(now);
        }
        int before = engine.total();
        engine.onActionBar(now, text);
        int added = engine.total() - before;
        if (verbose && added != 0) System.out.println(now + " COUNTED " + added + " total=" + engine.total());
    }

    /**
     * Counts a kill ding: the orb pickup sound at pitch about 1.49 within 2.5 blocks.
     *
     * @param now   the event time
     * @param value the recorded sound
     */
    private void onSound(long now, String value) {
        if (!value.contains("entity.experience_orb.pickup")) return;
        double pitch = number(value, "pitch=");
        double distance = number(value, "distance=");
        if (pitch >= 1.45 && pitch <= 1.55 && distance <= 2.5) engine.onKillDing(now);
    }

    /**
     * Handles a purse change.
     *
     * @param now   the event time
     * @param value the purse row
     */
    private void onPurse(long now, String value) {
        Matcher matcher = PURSE.matcher(value);
        if (!matcher.find()) return;
        double purse = Double.parseDouble(matcher.group(1).replace(",", ""));
        Matcher gain = PURSE_GAIN.matcher(value);
        int latest = gain.find() ? Integer.parseInt(gain.group(1).replace(",", "")) : -1;
        engine.onPurse(now, purse, latest);
    }

    /**
     * Passes a chat message to the observers.
     *
     * @param text   the message
     * @param now    the event time
     * @param hidden {@code true} if another mod cancelled it
     */
    private void dispatch(String text, long now, boolean hidden) {
        for (ChatObserver observer : chat) observer.onChat(text, now, hidden);
    }

    /**
     * Reads Combat Wisdom from a tab list line.
     *
     * @param value the line
     */
    private void onWisdom(String value) {
        Matcher matcher = WISDOM.matcher(value);
        if (matcher.find()) tabWisdom = Double.parseDouble(matcher.group(1).replace(",", ""));
    }

    /**
     * Reads the held item's enchant levels.
     *
     * @param value the recorded levels
     */
    private void onEnchants(String value) {
        Matcher matcher = ENCHANTS.matcher(value);
        if (!matcher.find()) return;
        scavengerLevel = Integer.parseInt(matcher.group(1));
        championLevel = Integer.parseInt(matcher.group(2));
        int bonus = Math.max(championLevel, Integer.parseInt(matcher.group(3)));
        if (bonus > 0) xpEnchantLevel = bonus;
    }

    /**
     * Reads a worn armor piece (slots 36 to 39).
     *
     * @param now   the event time
     * @param value the recorded item
     */
    private void onItem(long now, String value) {
        Matcher matcher = ITEM.matcher(value);
        if (!matcher.find()) return;
        int slot = Integer.parseInt(matcher.group(1));
        if (slot < 36 || slot > 39) return;
        String data = matcher.group(3);
        Matcher id = ITEM_ID.matcher(data);
        Matcher bank = BANK.matcher(data);
        ItemSnapshot piece = new ItemSnapshot(matcher.group(2), List.of(),
                id.find() ? id.group(1) : "", "", bank.find() ? Integer.parseInt(bank.group(1)) : 0);
        if (armorMillis != now) {
            armor.clear();
            armorMillis = now;
        }
        armor.add(piece);
    }

    /**
     * Passes a health name tag to the engine, as the scanner does in the Dragon's Nest.
     *
     * @param now   the event time
     * @param value the recorded tag
     */
    private void onTag(long now, String value) {
        if (!useTags || area(now) != ZealotKillEngine.Area.DRAGONS_NEST) return;
        Matcher matcher = TAG.matcher(value);
        if (!matcher.find()) return;
        engine.onNameTag(now, Integer.parseInt(matcher.group(1)), Double.parseDouble(matcher.group(2)),
                matcher.group(3));
    }

    /**
     * Makes the pity comparison, with the bridge check from {@code -Dpitybridge} (default the
     * game's; -1 starts the comparison over at every reset).
     *
     * @return the comparison
     */
    private static PityCheck newPityCheck() {
        PityCheck.setBridgeCheck(Integer.getInteger("pitybridge", PityCheck.bridgeCheck()));
        return new PityCheck();
    }

    /**
     * Compares the replay's count with a Special Zealot pity value from the tab list, and prints the
     * drift since the widget's last reset.
     *
     * @param now   the event time
     * @param value the tab line
     */
    private void onPity(long now, String value) {
        int pity = PityCheck.parse(value);
        if (engine.specials() != specialsAtPity) {
            specialsAtPity = engine.specials();
            pityCheck.onSpecialSpawned();
        }
        if (engine.specialKills() != specialKillsAtPity) {
            pityCheck.onSpecialKilled(engine.specialKills() - specialKillsAtPity);
            specialKillsAtPity = engine.specialKills();
        }
        pityCheck.setCorrecting(PITY_CORRECT);
        if (pity < 0 || !pityCheck.onPity(pity, engine.total(), now)) return;
        int correction = pityCheck.takeCorrection();
        if (correction != 0) {
            engine.correct(correction);
            System.out.printf(Locale.ROOT, "PITYFIX %7.1fs %+d%n", now / 1000.0, correction);
        }
        if (pityCheck.hasDrift()) {
            System.out.printf(Locale.ROOT, "PITY %7.1fs pity %3d replay %5d drift %+d%n", now / 1000.0, pity,
                    engine.total(), pityCheck.drift());
        } else {
            System.out.printf(Locale.ROOT, "PITY %7.1fs pity %3d (new baseline)%n", now / 1000.0, pity);
        }
    }

    /**
     * Passes a mob death to the engine, unless deaths are turned off with {@code -Ddeaths=false}.
     *
     * @param now   the event time
     * @param value the death row
     */
    private void onDeath(long now, String value) {
        if (!DEATHS) return;
        Matcher matcher = DEATH.matcher(value);
        if (!matcher.find()) return;
        engine.onDeath(now, Integer.parseInt(matcher.group(1)), Double.parseDouble(matcher.group(3)),
                matcher.group(2));
    }

    /**
     * Takes the pet that was out at the start of the recording from its coin data summary.
     *
     * @param value the summary line
     */
    private void onCoinData(String value) {
        Matcher matcher = PET_OUT.matcher(value);
        if (matcher.find()) coinSources.load("active=" + matcher.group(1) + "," + matcher.group(2) + ",");
    }

    /**
     * Reads the engine's Nest tally by mob.
     *
     * @return the kills per mob label
     */
    private Map<String, Integer> tally() {
        Map<String, Integer> tally = new java.util.HashMap<>();
        for (String line : engine.describe()) {
            Matcher m = TALLY.matcher(line);
            if (m.find()) tally.put(m.group(1), Integer.parseInt(m.group(2)));
        }
        return tally;
    }

    /**
     * Compares the replay with a Bestiary checkpoint.
     *
     * @param now   the event time
     * @param value the checkpoint line
     */
    private void onBestiary(long now, String value) {
        Matcher family = FAMILY.matcher(value);
        if (family.find()) truthFamilies.put(family.group(1), Integer.parseInt(family.group(2)));
        if (value.contains("start checkpoint complete")) {
            startTally = tally();
            startTotal = engine.total();
            return;
        }
        Matcher matcher = CHECKPOINT.matcher(value);
        if (!matcher.find() || startTotal < 0) return;
        int truth = Integer.parseInt(matcher.group(1));
        int live = Integer.parseInt(matcher.group(2));
        int replay = engine.total() - startTotal;
        System.out.printf(Locale.ROOT, "CP %7.1fs truth %4d (+%3d) replay %4d (+%3d) live %4d  interval %+d  net %+d%n",
                now / 1000.0, truth, truth - lastTruth, replay, replay - lastReplay, live,
                (replay - lastReplay) - (truth - lastTruth), replay - truth);
        if (FAMILIES) {
            Map<String, Integer> tally = tally();
            StringBuilder line = new StringBuilder("    families truth/replay since start:");
            for (String name : List.of("Zealot", "Seer", "Obsidian Defender", "Endermite")) {
                int t = truthFamilies.getOrDefault(name, 0);
                int r = 0;
                for (Map.Entry<String, Integer> e : tally.entrySet()) {
                    if (e.getKey().startsWith(name.equals("Seer") ? "Watcher" : name)) r += e.getValue() - startTally.getOrDefault(e.getKey(), 0);
                }
                line.append(String.format(Locale.ROOT, "  %s %d/%d", name, t, r));
            }
            System.out.println(line);
        }
        lastTruth = truth;
        lastReplay = replay;
        lastLive = live;
    }

    /**
     * Reads the number after a key in a recorded line.
     *
     * @param text the line
     * @param key  the key, such as {@code pitch=}
     * @return the number, or {@code NaN}
     */
    private static double number(String text, String key) {
        int start = text.indexOf(key);
        if (start < 0) return Double.NaN;
        start += key.length();
        int end = text.indexOf(' ', start);
        String digits = (end < 0) ? text.substring(start) : text.substring(start, end);
        return Double.parseDouble(digits);
    }
}
