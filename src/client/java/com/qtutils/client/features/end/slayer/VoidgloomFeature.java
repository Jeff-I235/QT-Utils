package com.qtutils.client.features.end.slayer;

import com.qtutils.client.hud.Banner;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.boss.BossReport;
import com.qtutils.client.features.end.boss.BossText;
import com.qtutils.client.features.end.slayer.GlyphWatch.State;
import com.qtutils.client.features.end.slayer.VoidgloomFight.Laser;
import com.qtutils.client.features.highlight.BodyColors;
import com.qtutils.client.features.highlight.HighlightMode;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import com.qtutils.client.features.highlight.WorldGizmos;
import com.qtutils.client.features.highlight.WorldShapes;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.util.TickCountdown;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HudRenderer;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import com.qtutils.client.record.GameText;
import com.qtutils.client.visibility.EntityVisibility;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Voidgloom Tools: follows the player's own Voidgloom Seraph. It shows its health, shield and laser,
 * warns about the Yang Glyphs it throws and when its time runs out, says how long it took to kill, and colors it and its heads. Other players' bosses are left alone, which the owner
 * tag over each boss tells apart. What the boss does is read from the boss itself: its health, the
 * block it holds and whether it sits; only the shield hits and the time left come from its tags.
 */
public final class VoidgloomFeature extends Feature {

    private static final String HEALTH_ID = "voidgloom_health";
    private static final String SHIELD_ID = "voidgloom_shield";
    private static final String GLYPH_ID = "voidgloom_glyph";
    private static final String LASER_ID = "voidgloom_laser";

    private static final String BOSS_NAME = SeraphFinder.BOSS_NAME;
    private static final String[] ROMAN = {"", "I", "II", "III", "IV"};

    //A thrown glyph starts this close to the boss (blocks)
    private static final double THROW_REACH = 5.0;
    //The block a glyph lands on is this close to where it was last seen (blocks)
    private static final int LANDING_REACH = 3;
    //Where the beacon is on the armor stand that carries it, above its feet, and half its size (blocks)
    private static final double CARRIED_HEIGHT = 1.7;
    private static final double CARRIED_HALF = 0.35;
    private static final int GLYPH_RED = 0xFFFF5555;
    private static final int GLYPH_FILL_ALPHA = 0x50;
    private static final float GLYPH_LINE = 3f;
    //Glyph time at which its color turns to red and to yellow (server ticks)
    private static final int URGENT_TICKS = 60;
    private static final int SOON_TICKS = 100;
    //How long the time warning stays (client ticks), and from how many seconds left it says a minute
    private static final int WARNING_TICKS = 80;
    private static final int ABOUT_A_MINUTE = 55;
    //The start of the skin of a Nukekubi head
    private static final String HEAD_SKIN = "eb07594e2df2";
    //A head counts as new for this long (client ticks): what it wears can come a moment after it
    private static final int NEW_HEAD_TICKS = 10;
    private static final int HEAD_RED = 0xFFFF5555;
    private static final int BOSS_PURPLE = 0xFFCC66FF;

    //Where on the boss the countdown can float
    private static final String AT_FEET = "feet";
    private static final String AT_CHEST = "chest";
    private static final String AT_HEAD = "head";
    //The same as shares of the boss's height
    private static final double FEET_HEIGHT = 0.1;
    private static final double CHEST_HEIGHT = 0.55;
    private static final double HEAD_HEIGHT = 0.9;
    private static final float COUNTDOWN_SCALE = 1f;
    //When other bosses and their lasers are hidden
    private static final String WITH_BOSS = "with_boss";
    private static final String ALWAYS = "always";

    private final Part hud;
    private final Part alerts;
    private final Part visuals;
    private final BooleanSetting healthAndTime;
    private final BooleanSetting shieldCounter;
    private final BooleanSetting glyphTimer;
    private final BooleanSetting laserTimer;
    private final BooleanSetting glyphSound;
    private final BooleanSetting lastLaserBanner;
    private final BooleanSetting lastLaserSound;
    private final BooleanSetting timeWarning;
    private final BooleanSetting killTime;
    private final BooleanSetting personalBest;
    private final BooleanSetting colorBoss;
    private final ColorSetting bossColor;
    private final BooleanSetting headHighlight;
    private final ColorSetting headColor;
    private final BooleanSetting glyphHighlight;
    private final ColorSetting glyphColor;
    private final BooleanSetting bossCountdown;
    private final ChoiceSetting countdownPlace;
    private final BooleanSetting hideOthers;
    private final BooleanSetting hideLasers;
    private final ChoiceSetting hideWhen;

    private final BossHealth health = new BossHealth();
    private VoidgloomFight fight = new VoidgloomFight();
    private GlyphWatch glyph = new GlyphWatch();
    private final DamageWatch damage = new DamageWatch();
    private final SeraphWatch watch;
    //Other players' bosses, the tags over them and their beams, by entity id, while they are hidden
    private final IntSet hidden = new IntOpenHashSet();
    private String hidingSaid = "";
    //The Nukekubi heads looked at so far, and those of the player's own boss, by entity id
    private final Set<Integer> knownHeads = new HashSet<>();
    private final Set<Integer> ownHeads = new HashSet<>();

    private Iterable<Entity> nearby = List.of();
    private ClientLevel lastLevel;
    //The boss the rest of this is about, see SeraphFollow, and how it was at this tick
    private int bossId;
    private String timeLeft = "";
    //The shield hits left as the name tag writes them, such as "43 Hits"
    private Component hitsText = Component.empty();
    private String warning = "";
    private int warningTicks;
    private boolean dead;
    private int unseen;
    private boolean lastChanceSaid;
    private ArmorStand carrier;
    private Vec3 carrierAt;
    private BlockPos glyphPos;

    /**
     * Creates the feature and its HUD elements.
     *
     * @param watch follows the player's own boss
     */
    public VoidgloomFeature(SeraphWatch watch) {
        super("Voidgloom Tools", "", Category.SLAYER, false);
        this.watch = watch;
        watch.onKill(guard().consumer(this::sayKill));
        watch.onMinuteLeft(left -> guard().run(() -> sayMinuteLeft(left)));
        this.hud = startPart("HUD", "Only for your own boss.");
        this.healthAndTime = registerSetting(new BooleanSetting("Health & Time Left", "", false).key("health_bar"));
        this.shieldCounter = registerSetting(new BooleanSetting("Shield Counter",
                "Shows the hits left, your hits per second and when the shield breaks.", false));
        this.glyphTimer = registerSetting(new BooleanSetting("Glyph Timer",
                "Shows how long until a Yang Glyph kills you.", false));
        this.laserTimer = registerSetting(new BooleanSetting("Laser Timer",
                "Shows how long until the beams start and until the laser is over.", false));
        this.alerts = startPart("Alerts & Chat", "");
        alerts.on().key("alerts");
        registerSetting(new HeadingSetting("Alerts"));
        this.timeWarning = registerSetting(new BooleanSetting("1 Minute Warning",
                "Shows a red alert when your boss has 1 minute left.", false));
        this.glyphSound = registerSetting(new BooleanSetting("Glyph Sound",
                "Plays when the boss picks up a beacon and when it throws it.", false));
        this.lastLaserBanner = registerSetting(new BooleanSetting("Last Laser Banner",
                "Counts down the time you have to kill the boss before its last laser.", false));
        this.lastLaserSound = registerSetting(new BooleanSetting("Last Laser Sound", "", false));
        registerSetting(new HeadingSetting("Chat"));
        this.killTime = registerSetting(new BooleanSetting("Kill Time", "Says how long your boss took to kill.", false));
        this.personalBest = registerSetting(new BooleanSetting("Personal Best",
                "Says when you beat your fastest kill of a tier.", false));
        this.visuals = startPart("Visuals", "");
        this.colorBoss = registerSetting(new BooleanSetting("Recolor Boss", "Only your own boss.", false));
        this.bossColor = registerSetting(new ColorSetting("Boss Color", "", () -> BOSS_PURPLE));
        this.headHighlight = registerSetting(new BooleanSetting("Nukekubi Head Highlight",
                "Makes your boss's heads glow.", false));
        this.headColor = registerSetting(new ColorSetting("Head Color", "", () -> HEAD_RED));
        this.glyphHighlight = registerSetting(new BooleanSetting("Glyph Highlight",
                "Draws a box around your glyph, also through walls.", false));
        this.glyphColor = registerSetting(new ColorSetting("Glyph Color", "", () -> GLYPH_RED));
        this.bossCountdown = registerSetting(new BooleanSetting("Laser Countdown on Boss",
                "Shows the time left of the laser, floating on your boss.", false));
        this.countdownPlace = registerSetting(new ChoiceSetting("Countdown Position", "",
                List.of(new ChoiceSetting.Option(AT_FEET, "Feet"), new ChoiceSetting.Option(AT_CHEST, "Chest"),
                        new ChoiceSetting.Option(AT_HEAD, "Head")), AT_CHEST));
        this.hideOthers = registerSetting(new BooleanSetting("Hide Other Bosses",
                "Hides other players' bosses and lasers. They show again if you don't damage your boss for 5 seconds.",
                false));
        this.hideLasers = registerSetting(new BooleanSetting("Hide Other Lasers",
                "Hides only the lasers of other players' bosses, with the same 5 second rule.", false));
        this.hideWhen = registerSetting(new ChoiceSetting("Hide Others When", "Applies to both settings above.",
                List.of(new ChoiceSetting.Option(WITH_BOSS, "My Boss Is Up"), new ChoiceSetting.Option(ALWAYS, "Always")),
                WITH_BOSS));

        observeEntities(entities -> nearby = entities);
        WorldGizmos.register(guard(), this::drawGlyph);
        WorldGizmos.register(guard(), this::drawCountdown);
        EntityVisibility.shared().hideEntities(guard(), EnderMan.class, this::hidesAny, boss -> hidden.contains(boss.getId()));
        EntityVisibility.shared().hideEntities(guard(), ArmorStand.class, this::hidesAny, tag -> hidden.contains(tag.getId()));
        //The game draws a guardian's beam with the guardian, even an invisible one's
        EntityVisibility.shared().hideEntities(guard(), Guardian.class, this::hidesAny, beam -> hidden.contains(beam.getId()));
        Highlights.add(guard(), ArmorStand.class, () -> isPartOn(visuals) && headHighlight.getValue() && !ownHeads.isEmpty(),
                stand -> ownHeads.contains(stand.getId())
                        ? new HighlightStyle(HighlightMode.GLOW, headColor.getValue(), false, false) : null);
        BodyColors.add(guard(), () -> isPartOn(visuals) && colorBoss.getValue() && bossId != 0,
                boss -> boss.getId() == bossId ? bossColor.getValue() : null);
        registerHudWidget(new HealthCard(), healthAndTime);
        registerHudWidget(new ShieldCard(), shieldCounter);
        registerHudWidget(new GlyphCard(), glyphTimer);
        registerHudWidget(new LaserCard(), laserTimer);
    }

    @Override
    protected void onDisable() {
        forgetBoss();
        damage.reset();
        warningTicks = 0;
        hidden.clear();
        lastLevel = null;
    }

    private void forgetBoss() {
        bossId = 0;
        health.reset();
        fight = new VoidgloomFight();
        glyph = new GlyphWatch();
        timeLeft = "";
        dead = false;
        unseen = 0;
        lastChanceSaid = false;
        carrier = null;
        carrierAt = null;
        glyphPos = null;
        knownHeads.clear();
        ownHeads.clear();
    }

    /**
     * Reads the boss and hides the others.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        hidden.clear();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            forgetBoss();
            damage.reset();
            warningTicks = 0;
        }
        if (client.level == null || client.player == null) return;
        followBoss(client);
        hideOthers(client);
    }

    //Reads the player's own boss, if there is one
    private void followBoss(Minecraft client) {
        SeraphFollow follow = watch.follow();
        if (follow.bossId() != bossId) {
            forgetBoss();
            bossId = follow.bossId();
        }
        boolean wasDead = dead;
        dead = follow.isDead();
        unseen = follow.unseen();
        if (bossId == 0 || wasDead) return;
        EnderMan boss = watch.bossIn(client.level);
        if (boss != null) readBoss(client.level, boss);
        if (!dead) followGlyph(client.level, boss);
        warn(client);
        if (dead) {
            warningTicks = 0;
            return;
        }
        if (boss != null) findHeads(client.level, boss);
        damage.update(bossId, ServerClock.shared().ticks(), health.fraction(), fight.hitsLeft(),
                boss != null && fight.laser() == Laser.BEAMS);
    }

    //Notes which bosses and beams are not the player's, to be left out of the drawing
    private void hideOthers(Minecraft client) {
        boolean followed = bossId != 0 && !dead;
        damage.expect(watch.isBossUp(), followed, ServerClock.shared().ticks());
        boolean bosses = hideOthers.getValue();
        if (!isPartOn(visuals) || !bosses && !hideLasers.getValue()) return;
        EnderMan own = followed ? watch.bossIn(client.level) : null;
        if (!damage.mayHide(followed)) {
            sayHiding(followed ? "shown, no damage to yours for 5 s" : "shown, yours is up but was not found");
            return;
        }
        if (own == null && !ALWAYS.equals(hideWhen.getValue())) {
            sayHiding(watch.isBossUp() ? "shown, yours is not in sight" : "shown, you have no boss");
            return;
        }
        sayHiding("hidden");
        //The bosses that are, or could be, the player's
        List<EnderMan> kept = new ArrayList<>();
        if (own != null) kept.add(own);
        //Hiding the bosses takes their lasers along, whatever the other switch says
        hideBeams(kept, findOthers(client.level, client.player.getScoreboardName(), bosses, own == null, kept));
    }

    //In debug mode, so a recording says why other bosses were there
    private void sayHiding(String what) {
        if (what.equals(hidingSaid)) return;
        hidingSaid = what;
        if (DebugMode.isEnabled()) QtChat.detail("Other bosses: " + what + ".");
    }

    private boolean hidesAny() {
        return isEnabled() && !hidden.isEmpty();
    }

    /**
     * Finds every Voidgloom Seraph that is not the player's own.
     *
     * @param level  the world
     * @param player the player's name
     * @param hide   whether to hide them too, with their name, timer and owner tags
     * @param byName whether only a tag with someone else's name will do, as without the own boss in sight
     * @param kept   takes the bosses that could be the player's
     * @return the bosses
     */
    private List<EnderMan> findOthers(ClientLevel level, String player, boolean hide, boolean byName, List<EnderMan> kept) {
        List<EnderMan> others = new ArrayList<>();
        for (Entity entity : nearby) {
            if (!(entity instanceof EnderMan boss) || boss.getId() == bossId) continue;
            int id = boss.getId();
            int nameTag = id + VoidgloomTag.NAME_OFFSET;
            boolean named = VoidgloomTag.tier(nameOf(level.getEntity(nameTag))) > 0;
            if (!named && !VoidgloomFight.isBossHealth(boss.getAttributeBaseValue(Attributes.MAX_HEALTH))) continue;
            int ownerTag = ownerTagOf(level, id);
            if (ownerTag == 0 ? byName : player.equals(VoidgloomTag.owner(nameOf(level.getEntity(ownerTag))))) {
                kept.add(boss);
                continue;
            }
            others.add(boss);
            if (!hide) continue;
            hidden.add(id);
            if (named) hidden.add(nameTag);
            int timer = id + VoidgloomTag.TIMER_OFFSET;
            if (!VoidgloomTag.time(nameOf(level.getEntity(timer))).isEmpty()) hidden.add(timer);
            if (ownerTag != 0) hidden.add(ownerTag);
        }
        return others;
    }

    private void hideBeams(List<EnderMan> kept, List<EnderMan> others) {
        if (others.isEmpty()) return;
        for (Entity entity : nearby) {
            if (!(entity instanceof Guardian)) continue;
            if (VoidgloomFight.isOthersBeam(toNearest(entity, others), toNearest(entity, kept))) hidden.add(entity.getId());
        }
    }

    private static double toNearest(Entity entity, List<EnderMan> bosses) {
        double nearest = Double.MAX_VALUE;
        for (EnderMan boss : bosses) nearest = Math.min(nearest, distanceAcross(entity, boss));
        return nearest;
    }

    //The distance seen from above, since the beams are stacked up over the boss
    private static double distanceAcross(Entity one, Entity other) {
        return Math.hypot(one.getX() - other.getX(), one.getZ() - other.getZ());
    }

    //The entity id of the tag that says whose boss it is, or 0 if there is none in sight
    private static int ownerTagOf(ClientLevel level, int boss) {
        for (int offset = 1; offset <= VoidgloomTag.MAX_OWNER_OFFSET; offset++) {
            if (VoidgloomTag.owner(nameOf(level.getEntity(boss + offset))) != null) return boss + offset;
        }
        return 0;
    }

    private static String nameOf(Entity entity) {
        return SeraphFinder.nameOf(entity);
    }

    private void readBoss(ClientLevel level, EnderMan boss) {
        String tag = nameOf(level.getEntity(bossId + VoidgloomTag.NAME_OFFSET));
        String time = VoidgloomTag.time(nameOf(level.getEntity(bossId + VoidgloomTag.TIMER_OFFSET)));
        if (!time.isEmpty()) timeLeft = time;
        health.feedEntity(boss.getHealth(), boss.getMaxHealth(), boss.getAttributeBaseValue(Attributes.MAX_HEALTH),
                BossHealth.fromNameTag(tag));
        if (dead) {
            health.markDead();
            fight = new VoidgloomFight();
            glyph = new GlyphWatch();
            carrier = null;
            glyphPos = null;
            return;
        }
        fight.update(ServerClock.shared().ticks(), health.fraction(), VoidgloomTag.hits(tag), boss.isPassenger());
        int hitsStart = VoidgloomTag.hitsStart(tag);
        if (hitsStart < 0) return;
        //The display name is what the game draws; without a team it is the custom name
        hitsText = styledFrom(level.getEntity(bossId + VoidgloomTag.NAME_OFFSET).getDisplayName(), tag, hitsStart);
    }

    //The end of a text from a position on, in its own colors
    private static Component styledFrom(Component shown, String tag, int from) {
        int start = Math.max(0, shown.getString().indexOf(tag)) + from;
        MutableComponent end = Component.empty();
        int[] at = {0};
        shown.visit((style, part) -> {
            int skipped = Math.max(0, start - at[0]);
            at[0] += part.length();
            if (skipped < part.length()) {
                end.append(Component.literal(part.substring(skipped)).withStyle(looks(style)));
            }
            return Optional.<Object>empty();
        }, Style.EMPTY);
        return end;
    }

    //How the text looks. Without a color of its own the game draws a name tag white, not in the element's color
    private static Style looks(Style style) {
        Style looks = Style.EMPTY.withColor(style.getColor()).withBold(style.isBold()).withItalic(style.isItalic());
        return style.getColor() == null ? looks.withColor(ChatFormatting.WHITE) : looks;
    }

    //Looks at the Nukekubi heads that just appeared. One starts on its boss and then flies off, so only then it shows whose it is
    private void findHeads(ClientLevel level, EnderMan boss) {
        if (!isPartOn(visuals) || !headHighlight.getValue()) return;
        for (Entity entity : nearby) {
            if (!(entity instanceof ArmorStand stand) || stand.tickCount > NEW_HEAD_TICKS) continue;
            if (knownHeads.contains(stand.getId()) || !isNukekubi(stand)) continue;
            knownHeads.add(stand.getId());
            double toOther = Double.MAX_VALUE;
            for (Entity other : nearby) {
                if (other == boss || !(other instanceof EnderMan)) continue;
                if (VoidgloomTag.tier(nameOf(level.getEntity(other.getId() + VoidgloomTag.NAME_OFFSET))) == 0) continue;
                toOther = Math.min(toOther, stand.distanceTo(other));
            }
            if (VoidgloomFight.isOwnHead(stand.distanceTo(boss), toOther)) ownHeads.add(stand.getId());
        }
    }

    private static boolean isNukekubi(ArmorStand stand) {
        ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
        return head.is(Items.PLAYER_HEAD) && HEAD_SKIN.equals(GameText.skin(head.get(DataComponents.PROFILE)));
    }

    /**
     * Follows a glyph from the boss's hands to the ground. In the air it is an armor stand with a
     * beacon on its head that starts at the boss, on the ground a real beacon.
     *
     * @param level the world
     * @param boss  the boss, or {@code null} while it is out of sight
     */
    private void followGlyph(ClientLevel level, EnderMan boss) {
        boolean holding = boss != null && boss.getCarriedBlock() != null && boss.getCarriedBlock().is(Blocks.BEACON);
        glyph.update(ServerClock.shared().ticks(), holding, fight.isShielded());
        if (boss != null && glyph.mayBeThrown()) {
            ArmorStand thrown = findCarrier(boss);
            if (thrown != null) {
                carrier = thrown;
                carrierAt = thrown.position();
                glyphPos = null;
                glyph.thrown();
            }
        }
        switch (glyph.state()) {
            case THROWN -> {
                if (carrier != null && !carrier.isRemoved()) carrierAt = carrier.position();
                glyphPos = findLanded(level);
                if (glyphPos != null) glyph.landed();
            }
            case LANDED -> {
                if (glyphPos == null || !level.getBlockState(glyphPos).is(Blocks.BEACON)) glyph.gone();
            }
            default -> {}
        }
        if (glyph.state() != State.THROWN) carrier = null;
        if (glyph.state() != State.LANDED) glyphPos = null;
    }

    //The beacon that just left the boss, if there is one
    private ArmorStand findCarrier(EnderMan boss) {
        ArmorStand nearest = null;
        double best = THROW_REACH * THROW_REACH;
        for (Entity entity : nearby) {
            if (!(entity instanceof ArmorStand stand) || !stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.BEACON)) continue;
            double distance = stand.distanceToSqr(boss);
            if (distance >= best) continue;
            best = distance;
            nearest = stand;
        }
        return nearest;
    }

    //The beacon block closest to where the glyph was last seen in the air
    private BlockPos findLanded(ClientLevel level) {
        if (carrierAt == null) return null;
        BlockPos middle = BlockPos.containing(carrierAt);
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-LANDING_REACH, -LANDING_REACH, -LANDING_REACH),
                middle.offset(LANDING_REACH, LANDING_REACH, LANDING_REACH))) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.BEACON)) continue;
            double distance = pos.distToCenterSqr(carrierAt);
            if (distance >= best) continue;
            best = distance;
            nearest = pos.immutable();
        }
        return nearest;
    }

    private void warn(Minecraft client) {
        boolean glyphNow = glyph.takeWarning();
        if (glyphNow && isPartOn(alerts) && glyphSound.getValue()) play(client, SoundEvents.BELL_BLOCK, 1.0f);
        boolean lastChance = fight.isLastChance();
        if (lastChance && !lastChanceSaid && isPartOn(alerts) && lastLaserSound.getValue()) {
            play(client, SoundEvents.PLAYER_LEVELUP, 2.0f);
        }
        lastChanceSaid = lastChance;
        if (warningTicks > 0) warningTicks--;
    }

    private void sayMinuteLeft(int secondsLeft) {
        if (!isEnabled()) return;
        warning = secondsLeft >= ABOUT_A_MINUTE ? "1 MINUTE LEFT" : secondsLeft + " SECONDS LEFT";
        warningTicks = WARNING_TICKS;
    }

    //Says how long a kill took, if the boss was seen from its start. The health is still that of the tick before
    private void sayKill(SeraphWatch.Kill kill) {
        if (kill.seconds() <= 0 || !isEnabled() || !isPartOn(alerts)) return;
        if (killTime.getValue()) sayKillTime(kill);
        if (personalBest.getValue() && kill.outcome().beaten()) {
            QtChat.send(QtChat.line("New personal best! " + BOSS_NAME + " " + ROMAN[kill.tier()] + " in ")
                    .append(Component.literal(KillBests.text(kill.seconds())).withStyle(ChatFormatting.GOLD))
                    .append(Component.literal(" (was " + KillBests.text(kill.outcome().before()) + ")").withStyle(ChatFormatting.GRAY)));
        }
    }

    private void sayKillTime(SeraphWatch.Kill kill) {
        MutableComponent time = Component.literal(KillBests.text(kill.seconds())).withStyle(ChatFormatting.GOLD);
        MutableComponent dps = Component.literal("DPS: ").withStyle(ChatFormatting.WHITE)
                .append(Component.literal(BossText.compact(health.max() / kill.seconds())).withColor(BossReport.primary()));
        if (kill.best() > 0) {
            dps.append(Component.literal("\nPersonal Best: ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(KillBests.text(kill.best())).withStyle(ChatFormatting.GOLD));
        }
        time.setStyle(time.getStyle().withHoverEvent(new HoverEvent.ShowText(dps)));
        QtChat.send(QtChat.line(BOSS_NAME + " slayed in ").append(time));
    }

    private static void play(Minecraft client, SoundEvent sound, float pitch) {
        client.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 1.0f));
    }

    /**
     * Draws a box around the glyph, in the air and on the ground.
     *
     * @param client      the client
     * @param level       the world being drawn
     * @param partialTick the fraction of a tick since the last one
     */
    private void drawGlyph(Minecraft client, ClientLevel level, float partialTick) {
        if (!isEnabled() || !isPartOn(visuals) || !glyphHighlight.getValue() || level != lastLevel) return;
        AABB box = null;
        if (glyphPos != null) {
            box = new AABB(glyphPos);
        } else if (carrier != null && !carrier.isRemoved()) {
            Vec3 at = carrier.getPosition(partialTick).add(0, CARRIED_HEIGHT, 0);
            box = AABB.ofSize(at, CARRIED_HALF * 2, CARRIED_HALF * 2, CARRIED_HALF * 2);
        }
        if (box == null) return;
        int rgb = glyphColor.getValue() & 0xFFFFFF;
        Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xFF000000 | rgb, GLYPH_LINE, (GLYPH_FILL_ALPHA << 24) | rgb))
                .setAlwaysOnTop();
    }

    /**
     * Draws the time until the laser is over on the boss, in front of its body.
     *
     * @param client      the client
     * @param level       the world being drawn
     * @param partialTick the fraction of a tick since the last one
     */
    private void drawCountdown(Minecraft client, ClientLevel level, float partialTick) {
        if (!isEnabled() || !isPartOn(visuals) || !bossCountdown.getValue() || level != lastLevel) return;
        if (dead || unseen > 0 || fight.laser() == Laser.NONE) return;
        EnderMan boss = watch.bossIn(level);
        if (boss == null) return;
        double share = switch (countdownPlace.getValue()) {
            case AT_FEET -> FEET_HEIGHT;
            case AT_HEAD -> HEAD_HEIGHT;
            default -> CHEST_HEIGHT;
        };
        //The game draws floating text downward from its position
        double halfText = client.font.lineHeight * COUNTDOWN_SCALE / WorldShapes.TEXT_PIXELS / 2;
        Vec3 at = boss.getPosition(partialTick).add(0, boss.getBbHeight() * share + halfText, 0);
        String text = TickCountdown.format(fight.laserEndTicks());
        WorldShapes.outlinedText(client.gameRenderer.mainCamera(), text, at, GuiTheme.current().accent(), COUNTDOWN_SCALE);
    }

    /**
     * Draws the last laser's banner or, while there is none, the time warning.
     *
     * @param graphics    the graphics
     * @param partialTick the frame interpolation
     */
    @Override
    public void onRenderHud(GuiGraphicsExtractor graphics, float partialTick) {
        if (HudRenderer.isEditing() || !isPartOn(alerts)) return;
        if (unseen == 0 && fight.isLastChance() && lastLaserBanner.getValue()) {
            drawBanner(graphics, "FINISH IT " + TickCountdown.format(fight.laserTicksLeft()));
        } else if (warningTicks > 0 && bossId != 0 && timeWarning.getValue()) {
            drawBanner(graphics, warning);
        }
    }

    private static void drawBanner(GuiGraphicsExtractor graphics, String words) {
        Banner.draw(graphics, Component.literal(words).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    //A card that shows its live lines, or sample lines in the GUI editor
    private abstract class VoidgloomCard extends HudWidget {

        private final BooleanSetting setting;
        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        VoidgloomCard(String id, String title, double x, double y, BooleanSetting setting) {
            super(id, title, x, y);
            this.setting = setting;
        }

        abstract boolean isLive();

        abstract List<Component> liveLines();

        abstract List<Component> sampleLines();

        final Component line(String key, String value) {
            return HudText.keyValue(id(), key, Component.literal(value));
        }

        @Override
        public boolean isShown() {
            return isSwitchedOn() && isLive();
        }

        @Override
        public boolean isSwitchedOn() {
            return isPartOn(hud) && setting.getValue();
        }

        @Override
        public Size measure(Font font) {
            lines = isLive() ? liveLines() : sampleLines();
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }

    private final class HealthCard extends VoidgloomCard {

        HealthCard() {
            super(HEALTH_ID, "Voidgloom Health", 0.60, 0.30, healthAndTime);
        }

        @Override
        boolean isLive() {
            return bossId != 0 && health.isKnown();
        }

        @Override
        List<Component> liveLines() {
            List<Component> lines = new ArrayList<>();
            lines.add(fight.isShielded() ? HudText.keyValue(id(), "Health", hitsText) : line("Health", health.valueText()));
            if (dead || timeLeft.isEmpty()) return lines;
            MutableComponent time = Component.literal(timeLeft);
            if (VoidgloomTag.seconds(timeLeft) <= BossClock.WARN_SECONDS) time.withStyle(ChatFormatting.RED);
            lines.add(HudText.keyValue(id(), "Time Left", time));
            return lines;
        }

        @Override
        List<Component> sampleLines() {
            return List.of(line("Health", "149.4M / 210M (71%)"), line("Time Left", "3:12"));
        }
    }

    private final class ShieldCard extends VoidgloomCard {

        ShieldCard() {
            super(SHIELD_ID, "Voidgloom Shield", 0.60, 0.40, shieldCounter);
        }

        @Override
        boolean isLive() {
            return unseen == 0 && fight.isShielded();
        }

        @Override
        List<Component> liveLines() {
            List<Component> lines = new ArrayList<>();
            lines.add(line("Shield", String.valueOf(fight.hitsLeft())));
            if (fight.laser() == Laser.BEAMS) {
                lines.add(line("Blocked by Laser", TickCountdown.format(fight.laserTicksLeft())));
                return lines;
            }
            double seconds = fight.secondsToBreak();
            lines.add(line("Hits per Second", String.format(Locale.ROOT, "%.1f", fight.hitsPerSecond())));
            lines.add(line("Breaks in", seconds < 0 ? "..." : String.format(Locale.ROOT, "~%.1fs", seconds)));
            return lines;
        }

        @Override
        List<Component> sampleLines() {
            return List.of(line("Shield", "43"), line("Hits per Second", "28.5"), line("Breaks in", "~1.5s"));
        }
    }

    private final class GlyphCard extends VoidgloomCard {

        GlyphCard() {
            super(GLYPH_ID, "Voidgloom Glyph", 0.60, 0.52, glyphTimer);
        }

        @Override
        boolean isLive() {
            return glyph.state() != State.NONE;
        }

        @Override
        List<Component> liveLines() {
            long left = glyph.ticksLeft();
            //Only the time carries a color, so it can be read without looking at it
            if (left < 0) return List.of(line("Glyph", "Holding"));
            ChatFormatting color = left <= URGENT_TICKS ? ChatFormatting.RED
                    : left <= SOON_TICKS ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
            String text = (glyph.isRough() ? "~" : "") + TickCountdown.format(left);
            return List.of(HudText.keyValue(id(), "Glyph", Component.literal(text).withStyle(color)));
        }

        @Override
        List<Component> sampleLines() {
            return List.of(HudText.keyValue(id(), "Glyph",
                    Component.literal("4.2s").withStyle(ChatFormatting.YELLOW)));
        }
    }

    private final class LaserCard extends VoidgloomCard {

        LaserCard() {
            super(LASER_ID, "Voidgloom Laser", 0.60, 0.58, laserTimer);
        }

        @Override
        boolean isLive() {
            return unseen == 0 && fight.laser() != Laser.NONE;
        }

        @Override
        List<Component> liveLines() {
            Component end = line("Laser ends in", TickCountdown.format(fight.laserEndTicks()));
            if (fight.laser() == Laser.BEAMS) return List.of(end);
            return List.of(line("Laser in", TickCountdown.format(fight.laserTicksLeft())), end);
        }

        @Override
        List<Component> sampleLines() {
            return List.of(line("Laser in", "1.2s"), line("Laser ends in", "7.6s"));
        }
    }
}
