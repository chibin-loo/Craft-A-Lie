package com.artlu.craftalie.game;

import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public final class Sounds {
    private Sounds() {
    }

    // ---------- Game moments ----------

    public static void gameStart(MinecraftServer server) {
        all(server, SoundEvents.RAID_HORN, 0.6f, 1.0f);
    }

    public static void roleReveal(ServerPlayer player, boolean imposter) {
        if (imposter) {
            play(player, SoundEvents.ELDER_GUARDIAN_CURSE, 1.0f, 1.0f);
        } else {
            play(player, SoundEvents.PLAYER_LEVELUP, 1.0f, 1.0f);
        }
    }

    public static void newRound(MinecraftServer server) {
        all(server, SoundEvents.NOTE_BLOCK_CHIME, 1.0f, 1.0f);
    }

    /** Gets higher-pitched as the timer gets closer to zero. */
    public static void countdown(MinecraftServer server, int secondsLeft) {
        float pitch = 0.5f + (5 - secondsLeft) * 0.25f; // 0.5 at 5s up to 1.5 at 1s
        all(server, SoundEvents.NOTE_BLOCK_PLING, 1.0f, pitch);
    }

    public static void timesUp(MinecraftServer server) {
        all(server, SoundEvents.BELL_BLOCK, 1.0f, 1.0f);
    }

    public static void voteStart(MinecraftServer server) {
        all(server, SoundEvents.BELL_RESONATE, 1.0f, 1.0f);
    }

    public static void voteCast(ServerPlayer voter) {
        play(voter, SoundEvents.UI_BUTTON_CLICK, 1.0f, 1.0f);
    }

    public static void caught(MinecraftServer server) {
        all(server, SoundEvents.ANVIL_LAND, 0.8f, 1.0f);
    }

    public static void gameOver(MinecraftServer server, boolean imposterWins) {
        if (imposterWins) {
            all(server, SoundEvents.ENDER_DRAGON_GROWL, 0.7f, 1.0f);
        } else {
            all(server, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        }
    }

    /** Gathering has a minute (or 30 seconds) left. */
    public static void timeWarning(MinecraftServer server) {
        all(server, SoundEvents.NOTE_BLOCK_BELL, 1.0f, 0.8f);
    }

    /** Show & tell, turn-based: the presenter's cue... */
    public static void yourTurn(ServerPlayer player) {
        play(player, SoundEvents.PLAYER_LEVELUP, 0.7f, 1.3f);
    }

    /** ...and everyone else's. */
    public static void turnChange(ServerPlayer player) {
        play(player, SoundEvents.NOTE_BLOCK_HARP, 0.8f, 1.2f);
    }

    /** Someone readied up (higher) or changed their mind (lower). */
    public static void ready(ServerPlayer player, boolean ready) {
        play(player, SoundEvents.NOTE_BLOCK_HAT, 1.0f, ready ? 1.4f : 0.8f);
    }

    /** A host skipped ahead, or everyone readied up. */
    public static void skipped(MinecraftServer server) {
        all(server, SoundEvents.NOTE_BLOCK_XYLOPHONE, 1.0f, 1.0f);
    }

    /** You were made host or co-host. */
    public static void becameHost(ServerPlayer player) {
        send(player, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
    }

    /** Saved something: a custom word, the custom kit. */
    public static void saved(ServerPlayer player) {
        send(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 1.0f);
    }

    // ---------- Settings menu ----------
    // Only the person clicking hears these, so they play even with game sounds off.

    public static void uiClick(ServerPlayer player) {
        send(player, SoundEvents.UI_BUTTON_CLICK, 0.5f, 1.0f);
    }

    public static void uiTab(ServerPlayer player) {
        send(player, SoundEvents.UI_BUTTON_CLICK, 0.5f, 1.4f);
    }

    public static void uiDeny(ServerPlayer player) {
        send(player, SoundEvents.NOTE_BLOCK_BASS, 0.8f, 0.6f);
    }

    // ---------- Plumbing ----------
    // Minecraft stores some sounds as SoundEvent and some as Holder<SoundEvent>.
    // Having both versions of each method means either kind just works.

    private static void all(MinecraftServer server, SoundEvent sound, float volume, float pitch) {
        all(server, Holder.direct(sound), volume, pitch);
    }

    private static void all(MinecraftServer server, Holder<SoundEvent> sound, float volume, float pitch) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            play(player, sound, volume, pitch);
        }
    }

    private static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        play(player, Holder.direct(sound), volume, pitch);
    }

    private static void play(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
        if (GameSettings.soundsEnabled) {
            send(player, sound, volume, pitch);
        }
    }

    private static void send(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        send(player, Holder.direct(sound), volume, pitch);
    }

    /** Plays a sound only this player hears, right at their position. */
    private static void send(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(
                sound, SoundSource.MASTER,
                player.getX(), player.getY(), player.getZ(),
                volume, pitch, player.getRandom().nextLong()));
    }
}