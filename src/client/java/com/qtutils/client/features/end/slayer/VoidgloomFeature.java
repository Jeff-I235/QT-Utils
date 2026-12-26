package com.qtutils.client.features.end.slayer;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.slayer.GlyphWatch.State;
import com.qtutils.client.features.end.slayer.VoidgloomFight.Laser;
import com.qtutils.client.features.highlight.WorldGizmos;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.util.TickCountdown;
import com.qtutils.client.hud.HealthBarWidget;
import com.qtutils.client.hud.HudRenderer;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Voidgloom Tools: follows the player's own Voidgloom Seraph. It shows its health, shield and laser,
 * and warns about the Yang Glyphs it throws. Other players' bosses are left alone, which the owner
 * tag over each boss tells apart. What the boss does is read from the boss itself: its health, the
 * block it holds and whether it sits; only the shield hits and the time left come from its tags.
 */
public final class VoidgloomFeature extends Feature {

    private static final String SHIELD_ID = "voidgloom_shield";
    private static final String GLYPH_ID = "voidgloom_glyph";
    private static final String LASER_ID = "voidgloom_laser";

    //The scoreboard says this from just before the boss spawns until it is dead
    private static final String BOSS_IS_UP = "Slay the boss!";
    private static final String BOSS_NAME = "Voidgloom Seraph";

    //How long the bar stays up after the boss died, and after it went out of sight (client ticks)
    private static final int DEAD_TICKS = 60;
    private static final int UNSEEN_TICKS = 100;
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
    private static final int BANNER_SCALE = 4;

    private final Part hud;
    private final Part alerts;
    private final Part visuals;
    private final BooleanSetting healthBar;
    private final BooleanSetting shieldCounter;
    private final BooleanSetting glyphTimer;
    private final BooleanSetting laserTimer;
    private final BooleanSetting glyphSound;
    private final BooleanSetting lastLaserBanner;
    private final BooleanSetting lastLaserSound;
    private final BooleanSetting glyphHighlight;
    private final ColorSetting glyphColor;

    private final BossHealth health = new BossHealth();
    private VoidgloomFight fight = new VoidgloomFight();
    private GlyphWatch glyph = new GlyphWatch();

    private Iterable<Entity> nearby = List.of();
    private boolean bossIsUp;
    private ClientLevel lastLevel;
    //The boss's entity id, or 0 without one; it keeps its id when it goes out of sight and comes back
    private int bossId;
    private String bossName = BOSS_NAME;
    private int tier;
    private String timeLeft = "";
    private boolean dead;
    private int unseen;
    private boolean lastChanceSaid;
    private ArmorStand carrier;
    private Vec3 carrierAt;
    private BlockPos glyphPos;

    /**
     * Creates the feature and its HUD elements.
     */
    public VoidgloomFeature() {
        super("Voidgloom Tools", "", Category.END, false);
        this.hud = startPart("HUD", "Only for your own boss.");
        this.healthBar = registerSetting(new BooleanSetting("Health Bar",
                "With the time left. Lines mark the shields, notches the lasers.", false));
        this.shieldCounter = registerSetting(new BooleanSetting("Shield Counter",
                "Hits left, your speed and when it breaks.", false));
        this.glyphTimer = registerSetting(new BooleanSetting("Glyph Timer",
                "Starts when the boss picks up the beacon.", false));
        this.laserTimer = registerSetting(new BooleanSetting("Laser Timer", "", false));
        this.alerts = startPart("Alerts", "");
        this.glyphSound = registerSetting(new BooleanSetting("Glyph Sound",
                "When the boss picks up a beacon and when it throws it.", false));
        this.lastLaserBanner = registerSetting(new BooleanSetting("Last Laser Banner",
                "Counts down the time you have to kill it before the beams.", false));
        this.lastLaserSound = registerSetting(new BooleanSetting("Last Laser Sound", "", false));
        this.visuals = startPart("Visuals", "");
        this.glyphHighlight = registerSetting(new BooleanSetting("Glyph Highlight",
                "A box around your glyph, also through walls.", false));
        this.glyphColor = registerSetting(new ColorSetting("Glyph Color", "", () -> GLYPH_RED));

        observeSidebar(sidebar -> bossIsUp = saysBossIsUp(sidebar.lines()));
        observeEntities(entities -> nearby = entities);
        WorldGizmos.register(this::drawGlyph);
        registerHudWidget(new HealthBarWidget("voidgloom_health", "Voidgloom Health", 0.37, 0.14,
                () -> isPartOn(hud) && healthBar.getValue(), this::healthDisplay, () -> 0,
                new HealthBarWidget.Display("Voidgloom Seraph IV  3:12", 0.71, "149.4M / 210M (71%)",
                        VoidgloomFight.shieldMarks(), VoidgloomFight.laserMarks(4))));
        registerHudWidget(new ShieldCard());
        registerHudWidget(new GlyphCard());
        registerHudWidget(new LaserCard());
    }

    @Override
    public String getSubgroup() {
        return "Enderman Slayer";
    }

    @Override
    protected void onDisable() {
        forgetBoss();
        lastLevel = null;
    }

    private static boolean saysBossIsUp(List<String> lines) {
        boolean up = false;
        boolean voidgloom = false;
        for (String line : lines) {
            up |= line.contains(BOSS_IS_UP);
            voidgloom |= line.contains(BOSS_NAME);
        }
        return up && voidgloom;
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
    }

    /**
     * Finds the boss and follows it.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (client.level != lastLevel) {
            lastLevel = client.level;
            forgetBoss();
        }
        if (client.level == null || client.player == null) return;
        EnderMan boss = bossIn(client.level);
        //A new boss replaces one that is dead or out of sight
        if (bossIsUp && (boss == null || dead)) {
            EnderMan found = findBoss(client.level, client.player.getScoreboardName());
            if (found != null && found.getId() != bossId) {
                forgetBoss();
                bossId = found.getId();
                boss = found;
            }
        }
        if (bossId == 0) return;
        unseen = boss == null || dead ? unseen + 1 : 0;
        if (unseen > (dead ? DEAD_TICKS : UNSEEN_TICKS)) {
            forgetBoss();
            return;
        }
        if (dead) return;
        if (boss != null) readBoss(client.level, boss);
        if (!dead) followGlyph(client.level, boss);
        warn(client);
    }

    private EnderMan bossIn(ClientLevel level) {
        return bossId != 0 && level.getEntity(bossId) instanceof EnderMan boss ? boss : null;
    }

    //The boss with this player's name over it. Its owner tag has an id a little above its own
    private EnderMan findBoss(ClientLevel level, String player) {
        for (Entity entity : nearby) {
            if (!(entity instanceof ArmorStand) || !player.equals(VoidgloomTag.owner(nameOf(entity)))) continue;
            for (int offset = 1; offset <= VoidgloomTag.MAX_OWNER_OFFSET; offset++) {
                int id = entity.getId() - offset;
                if (!(level.getEntity(id) instanceof EnderMan boss)) continue;
                String name = nameOf(level.getEntity(id + VoidgloomTag.NAME_OFFSET));
                if (VoidgloomTag.tier(name) > 0 && !boss.isDeadOrDying()) return boss;
            }
        }
        return null;
    }

    private static String nameOf(Entity entity) {
        Component name = entity == null ? null : entity.getCustomName();
        return name == null ? "" : name.getString();
    }

    private void readBoss(ClientLevel level, EnderMan boss) {
        String tag = nameOf(level.getEntity(bossId + VoidgloomTag.NAME_OFFSET));
        if (VoidgloomTag.tier(tag) > 0) {
            bossName = VoidgloomTag.name(tag);
            tier = VoidgloomTag.tier(tag);
        }
        String time = VoidgloomTag.time(nameOf(level.getEntity(bossId + VoidgloomTag.TIMER_OFFSET)));
        if (!time.isEmpty()) timeLeft = time;
        health.feedEntity(boss.getHealth(), boss.getMaxHealth(), boss.getAttributeBaseValue(Attributes.MAX_HEALTH),
                BossHealth.fromNameTag(tag));
        if (boss.isDeadOrDying()) {
            dead = true;
            health.markDead();
            fight = new VoidgloomFight();
            glyph = new GlyphWatch();
            carrier = null;
            glyphPos = null;
            return;
        }
        fight.update(ServerClock.shared().ticks(), health.fraction(), VoidgloomTag.hits(tag), boss.isPassenger());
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
    }

    private static void play(Minecraft client, SoundEvent sound, float pitch) {
        client.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 1.0f));
    }

    private HealthBarWidget.Display healthDisplay() {
        if (bossId == 0 || !health.isKnown()) return null;
        String name = timeLeft.isEmpty() || dead ? bossName : bossName + "  " + timeLeft;
        return new HealthBarWidget.Display(name, health.fraction(), health.valueText(),
                VoidgloomFight.shieldMarks(), VoidgloomFight.laserMarks(tier));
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
     * Draws the last laser's banner.
     *
     * @param graphics    the graphics
     * @param partialTick the frame interpolation
     */
    @Override
    public void onRenderHud(GuiGraphicsExtractor graphics, float partialTick) {
        if (unseen > 0 || !fight.isLastChance() || HudRenderer.isEditing() || !isPartOn(alerts) || !lastLaserBanner.getValue()) return;
        Font font = Minecraft.getInstance().font;
        Component text = Component.literal("FINISH IT " + TickCountdown.format(fight.laserTicksLeft()))
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2f, graphics.guiHeight() * 0.22f);
        graphics.pose().scale(BANNER_SCALE, BANNER_SCALE);
        graphics.centeredText(font, text, 0, -font.lineHeight / 2, 0xFFFFFFFF);
        graphics.pose().popMatrix();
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
            String key = fight.laser() == Laser.WINDUP ? "Laser in" : "Laser ends in";
            return List.of(line(key, TickCountdown.format(fight.laserTicksLeft())));
        }

        @Override
        List<Component> sampleLines() {
            return List.of(line("Laser ends in", "5.2s"));
        }
    }
}
