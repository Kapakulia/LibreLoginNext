/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.online;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * How an online player is counted by {@code /librelogin online}.
 *
 * <p>Bedrock is a Floodgate UUID and is never also Premium or Cracked. Premium is a Java player
 * whose account has premium autologin (a stored Mojang UUID). Cracked is a Java player who has
 * finished logging in without autologin. Pending is still at login, registration, the account-type
 * prompt, or the 2FA code, and is not included in the other totals.
 */
public enum OnlineKind {
    PREMIUM,
    CRACKED,
    BEDROCK,
    PENDING;

    private static final int MAX_NAME_LENGTH = 32;

    /**
     * Classifies one player.
     *
     * @param floodgate true when the UUID is a Floodgate (Bedrock) id
     * @param premiumAutoLogin true when the account has a premium UUID
     * @param authorized true when this connection has finished authentication
     * @return the single category for the player
     */
    public static OnlineKind classify(
            boolean floodgate, boolean premiumAutoLogin, boolean authorized) {
        if (floodgate) return BEDROCK;
        if (premiumAutoLogin) return PREMIUM;
        if (!authorized) return PENDING;
        return CRACKED;
    }

    /**
     * Whole-number percentage of {@code total}. Zero when there is nothing to divide by.
     *
     * @param count the category count
     * @param total the number of online players
     * @return a percentage from 0 to 100
     */
    public static int percent(int count, int total) {
        if (total <= 0 || count <= 0) return 0;
        return (int) Math.round(count * 100.0 / total);
    }

    /**
     * Wire form stored next to a Redis presence key: {@code kind} or {@code kind\nname}.
     *
     * @param kind the category
     * @param name the current username, or null
     * @return the stored value
     */
    public static String profile(OnlineKind kind, @Nullable String name) {
        var safe = sanitize(name);
        return safe == null ? kind.wire() : kind.wire() + "\n" + safe;
    }

    /**
     * Reads a value written by {@link #profile}.
     *
     * @param raw the stored value, or null
     * @return the profile, or null when the value is missing or not a known category
     */
    public static @Nullable Profile parse(@Nullable String raw) {
        if (raw == null || raw.isBlank()) return null;
        var split = raw.indexOf('\n');
        var kindPart = split < 0 ? raw : raw.substring(0, split);
        OnlineKind kind;
        try {
            kind = valueOf(kindPart.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
        String name = null;
        if (split >= 0) {
            var namePart = raw.substring(split + 1);
            var nextLine = namePart.indexOf('\n');
            if (nextLine >= 0) namePart = namePart.substring(0, nextLine);
            name = sanitize(namePart);
        }
        return new Profile(kind, name);
    }

    private String wire() {
        return name().toLowerCase(Locale.ROOT);
    }

    private static @Nullable String sanitize(@Nullable String name) {
        if (name == null) return null;
        var cleaned = name.replace('\n', ' ').replace('\r', ' ').trim();
        if (cleaned.isEmpty()) return null;
        return cleaned.length() <= MAX_NAME_LENGTH
                ? cleaned
                : cleaned.substring(0, MAX_NAME_LENGTH);
    }

    /**
     * A category and the username published with it.
     *
     * @param kind the category
     * @param name the username, or null
     */
    public record Profile(OnlineKind kind, @Nullable String name) {}

    /**
     * Counts of each category.
     *
     * @param premium premium autologin players
     * @param cracked authorized offline-mode players
     * @param bedrock Floodgate players
     * @param pending players who have not finished authentication
     */
    public record Tally(int premium, int cracked, int bedrock, int pending) {

        /**
         * All four categories.
         *
         * @return the sum
         */
        public int total() {
            return premium + cracked + bedrock + pending;
        }

        /**
         * Adds one player.
         *
         * @param kind the player's category
         * @return the updated tally
         */
        public Tally plus(OnlineKind kind) {
            return switch (kind) {
                case PREMIUM -> new Tally(premium + 1, cracked, bedrock, pending);
                case CRACKED -> new Tally(premium, cracked + 1, bedrock, pending);
                case BEDROCK -> new Tally(premium, cracked, bedrock + 1, pending);
                case PENDING -> new Tally(premium, cracked, bedrock, pending + 1);
            };
        }
    }
}
