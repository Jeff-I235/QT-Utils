package com.qtutils.client.features.sound;

import com.qtutils.client.data.Sidebar;
import com.qtutils.client.data.SkyBlockPresence;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Mutes a group of Minecraft's sounds while the player is on SkyBlock. Each group is a feature.
 */
public final class MuteSoundsFeature extends Feature {

    private static final long NANOS_PER_MS = 1_000_000;

    private final Set<Identifier> muted;
    private final SkyBlockPresence presence = new SkyBlockPresence();
    private final boolean onlyInVoidstorm;
    //Whether a Voidstorm is going on, looked at once a tick
    private boolean voidstorm;

    private MuteSoundsFeature(String name, String description, boolean onlyInVoidstorm, SoundEvent... sounds) {
        super(name, description, Category.GENERAL, false);
        this.onlyInVoidstorm = onlyInVoidstorm;
        muted = Stream.of(sounds).map(SoundEvent::location).collect(Collectors.toUnmodifiableSet());
        observeSidebar(this::readSidebar);
        if (onlyInVoidstorm) {
            observeTabList(tab ->
                    voidstorm = Voidstorm.isActive(System.currentTimeMillis(), tab.area(), tab.texts()));
        }
    }

    //Standing near a portal, standing in it and going through
    public static MuteSoundsFeature portals() {
        return new MuteSoundsFeature("Mute Portal Sounds", "Mutes the sounds of standing near a portal and going through it, on SkyBlock.", false,
                SoundEvents.PORTAL_AMBIENT, SoundEvents.PORTAL_TRIGGER, SoundEvents.PORTAL_TRAVEL);
    }

    //Being hit and teleporting still sound
    public static MuteSoundsFeature endermen() {
        return new MuteSoundsFeature("Mute Enderman Sounds", "Mutes their ambient, scream, stare and death sounds on SkyBlock.", false,
                SoundEvents.ENDERMAN_AMBIENT, SoundEvents.ENDERMAN_SCREAM, SoundEvents.ENDERMAN_STARE,
                SoundEvents.ENDERMAN_DEATH);
    }

    //Lightning outside a Voidstorm, such as a slayer boss's, still sounds
    public static MuteSoundsFeature voidstormThunder() {
        return new MuteSoundsFeature("Mute Thunder from Voidstorm", "Thunder at other times still plays.", true,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundEvents.LIGHTNING_BOLT_IMPACT);
    }

    @Override
    public String getSubgroup() {
        return "Sounds";
    }

    @Override
    public boolean blocksSound(Identifier soundId) {
        return (!onlyInVoidstorm || voidstorm) && presence.isOnSkyBlock() && muted.contains(soundId);
    }

    private void readSidebar(Sidebar sidebar) {
        presence.update(sidebar.present(), sidebar.isSkyBlock(), System.nanoTime() / NANOS_PER_MS);
    }
}
