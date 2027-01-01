package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record MessageSettings(
        @Setting("display-action-bar") boolean displayActionBar,
        @Setting("display-boss-bar") boolean displayBossBar,
        @Setting("remind-vanished-on-join") boolean remindVanishedOnJoin,
        @Setting("hide-real-join-quit") boolean hideRealJoinQuit,
        @Setting("announce-real-join-quit-to-staff") boolean announceRealJoinQuitToStaff,
        @Setting("reappear-on-quit-hide-message") boolean reappearOnQuitHideMessage,
        @Setting("broadcast") @Required @NotNull BroadcastSettings broadcast
) {
}
