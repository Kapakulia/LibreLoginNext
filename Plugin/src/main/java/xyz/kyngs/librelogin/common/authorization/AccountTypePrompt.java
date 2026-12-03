/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.authorization;

import static xyz.kyngs.librelogin.common.config.ConfigurationKeys.ACCOUNT_TYPE_IGNORE_AFTER_SECONDS;
import static xyz.kyngs.librelogin.common.config.ConfigurationKeys.ACCOUNT_TYPE_ON_IGNORE;
import static xyz.kyngs.librelogin.common.config.ConfigurationKeys.ACCOUNT_TYPE_PROMPT_ENABLED;
import static xyz.kyngs.librelogin.common.config.ConfigurationKeys.MILLISECONDS_TO_REFRESH_NOTIFICATION;
import static xyz.kyngs.librelogin.common.config.ConfigurationKeys.USE_TITLES;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import xyz.kyngs.librelogin.api.database.User;
import xyz.kyngs.librelogin.common.AuthenticLibreLogin;
import xyz.kyngs.librelogin.common.command.InvalidCommandArgument;
import xyz.kyngs.librelogin.common.command.commands.staff.LibreLoginCommand;
import xyz.kyngs.librelogin.common.database.AuthenticDatabaseProvider;
import xyz.kyngs.librelogin.lib.adventure.audience.Audience;
import xyz.kyngs.librelogin.lib.adventure.text.Component;
import xyz.kyngs.librelogin.lib.adventure.text.TextComponent;
import xyz.kyngs.librelogin.lib.adventure.title.Title;

/**
 * Asks a player who has no registration and no premium autologin whether they are Premium or
 * Cracked, then either runs the existing premium enable flow or continues with registration.
 *
 * <p>The cracked choice is stored in {@code librepremium_account_choice} so a player who leaves
 * before registering is not asked again. Premium is stored as the account's premium UUID, the same
 * column {@code /premium confirm} writes.
 *
 * @param <P> the platform player type
 * @param <S> the platform server type
 */
public class AccountTypePrompt<P, S> {

    private final AuthenticAuthorizationProvider<P, S> authorization;
    private final AuthenticLibreLogin<P, S> plugin;
    // Choice lookups happen on every new connection; the row is read once per proxy.
    private final Cache<UUID, Boolean> crackedChoice =
            Caffeine.newBuilder()
                    .expireAfterAccess(30, TimeUnit.MINUTES)
                    .maximumSize(100_000)
                    .build();
    // Players currently looking at the prompt. Reminders and the ignore timer key off this.
    private final Set<UUID> awaiting = ConcurrentHashMap.newKeySet();
    // One choice at a time per player. A second click while Mojang is being asked is ignored.
    private final Set<UUID> choosing = ConcurrentHashMap.newKeySet();

    /**
     * Creates the prompt.
     *
     * @param authorization the authorization provider that continues with login or registration
     */
    public AccountTypePrompt(
            AuthenticAuthorizationProvider<P, S> authorization, AuthenticLibreLogin<P, S> plugin) {
        this.authorization = authorization;
        this.plugin = plugin;
    }

    /**
     * Whether a new unregistered, non-premium account should be asked.
     *
     * @param enabled the feature toggle
     * @param registered whether the account already has a password
     * @param premium whether autologin is already enabled
     * @param choseCracked whether the player already chose cracked
     * @return true if the prompt should be shown
     */
    public static boolean shouldAsk(
            boolean enabled, boolean registered, boolean premium, boolean choseCracked) {
        return enabled && !registered && !premium && !choseCracked;
    }

    /**
     * Whether this user should see the prompt.
     *
     * @param user the database user
     * @return true if the prompt should be shown
     */
    public boolean shouldAsk(User user) {
        if (user == null) return false;
        return shouldAsk(
                enabled(),
                user.isRegistered(),
                user.autoLoginEnabled(),
                hasChosenCracked(user.getUuid()));
    }

    /**
     * Whether the feature is enabled.
     *
     * @return true when new players are asked
     */
    public boolean enabled() {
        return plugin.getConfiguration().get(ACCOUNT_TYPE_PROMPT_ENABLED);
    }

    /**
     * Whether an unanswered prompt is repeated instead of defaulting to cracked.
     *
     * @return true when {@code on-ignore} is {@code REMIND}
     */
    public boolean reminds() {
        return AccountTypeIgnoreMode.REMIND
                .name()
                .equals(plugin.getConfiguration().get(ACCOUNT_TYPE_ON_IGNORE));
    }

    /**
     * Whether the player is currently being asked.
     *
     * @param uuid the player UUID
     * @return true if the prompt is pending
     */
    public boolean isAwaiting(UUID uuid) {
        return uuid != null && awaiting.contains(uuid);
    }

    /**
     * Loads the stored cracked choice for an unregistered player. Called from pre-login, which is
     * already off the server thread.
     *
     * @param user the database user
     */
    public void prefetch(User user) {
        if (user == null || !enabled() || user.isRegistered() || user.autoLoginEnabled()) return;
        crackedChoice.get(user.getUuid(), this::readChoice);
    }

    /**
     * Forgets a stored choice and any in-memory prompt state. Called when the account row is
     * removed, so the next player with that UUID is asked again.
     *
     * @param uuid the account UUID
     */
    public void invalidate(UUID uuid) {
        if (uuid == null) return;
        crackedChoice.invalidate(uuid);
        awaiting.remove(uuid);
        choosing.remove(uuid);
    }

    /** Forgets every cached choice. Used after a bulk account purge. */
    public void invalidateAll() {
        crackedChoice.invalidateAll();
    }

    /**
     * Drops the in-progress prompt when the player leaves. The stored choice is kept.
     *
     * @param uuid the player UUID
     */
    public void onDisconnect(UUID uuid) {
        awaiting.remove(uuid);
        choosing.remove(uuid);
    }

    /**
     * Shows the prompt and, when configured, schedules the cracked default.
     *
     * @param player the player
     * @param user the database user
     * @param audience the player's audience
     */
    public void begin(P player, User user, Audience audience) {
        if (!shouldAsk(user)) return;
        var uuid = uuid(player);
        if (uuid == null) return;
        awaiting.add(uuid);
        send(player, audience, false);
        if (reminds()) return;
        var seconds = plugin.getConfiguration().get(ACCOUNT_TYPE_IGNORE_AFTER_SECONDS);
        plugin.cancelOnExit(
                plugin.delay(
                        () -> {
                            if (!awaiting.contains(uuid)) return;
                            if (plugin.getPlayerForUUID(uuid) != player) return;
                            try {
                                chooseCracked(
                                        player,
                                        plugin.getPlatformHandle().getAudienceForPlayer(player),
                                        true);
                            } catch (InvalidCommandArgument ignored) {
                                // The player chose in the meantime, or the name can no longer
                                // take the cracked path.
                            }
                        },
                        seconds * 1000L),
                player);
    }

    /**
     * Sends the prompt again.
     *
     * @param player the player
     * @param audience the player's audience
     */
    public void remind(P player, Audience audience) {
        if (!isAwaiting(uuid(player))) return;
        send(player, audience, true);
    }

    /**
     * Sends the account-type action bar, when action bars are enabled by the caller.
     *
     * @param audience the player's audience
     */
    public void sendActionBar(Audience audience) {
        if (audience == null) return;
        audience.sendActionBar(message("action-bar.account-type"));
    }

    /**
     * The feature was turned off while the player was still being asked. Continue with
     * registration.
     *
     * @param player the player
     * @param user the database user
     * @param audience the player's audience
     */
    public void continueWithoutPrompt(P player, User user, Audience audience) {
        awaiting.remove(uuid(player));
        authorization.showLoginOrRegister(user, player, audience);
    }

    /**
     * Enables Mojang autologin the same way {@code /premium confirm} does: verify the name against
     * Mojang, store the premium UUID, then kick so the proxy forces online mode on reconnect. There
     * is no password yet, so the button click is the confirmation.
     *
     * @param player the player
     * @param audience the player's audience
     * @throws InvalidCommandArgument when the name is not a paid account or the player cannot
     *     choose
     */
    public void choosePremium(P player, Audience audience) {
        var uuid = uuid(player);
        if (!markChoosing(uuid)) return;
        try {
            var user = eligibleUser(uuid);
            var previous = user.getPremiumUUID();
            LibreLoginCommand.enablePremium(player, user, plugin, true);
            try {
                plugin.getDatabaseProvider().updateUser(user);
            } catch (RuntimeException e) {
                user.setPremiumUUID(previous);
                throw e;
            }
            awaiting.remove(uuid);
            if (plugin.getPlayerForUUID(uuid) != player) return;
            if (audience != null && !plugin.getMessages().isEmpty("info.enabling")) {
                audience.sendMessage(message("info.enabling"));
            }
            var dialogs = plugin.getAuthDialogs();
            if (dialogs != null) dialogs.clear(player);
            plugin.getPlatformHandle().kick(player, message("kick.premium-info-enabled"));
        } catch (InvalidCommandArgument e) {
            if (retriable(e)) {
                var dialogs = plugin.getAuthDialogs();
                if (dialogs != null) dialogs.showAccountType(player, e.getErrorMessage());
            }
            throw e;
        } finally {
            choosing.remove(uuid);
        }
    }

    /**
     * Records a cracked choice and continues with the normal register or login prompt.
     *
     * @param player the player
     * @param audience the player's audience
     * @param defaulted true when the ignore timer made the choice
     * @throws InvalidCommandArgument when the player cannot choose
     */
    public void chooseCracked(P player, Audience audience, boolean defaulted) {
        var uuid = uuid(player);
        if (!markChoosing(uuid)) return;
        try {
            if (!enabled()) {
                awaiting.remove(uuid);
                var user = plugin.getDatabaseProvider().getByUUID(uuid);
                if (user != null && plugin.getPlayerForUUID(uuid) == player) {
                    authorization.showLoginOrRegister(user, player, audience);
                }
                return;
            }
            var user = eligibleUser(uuid);
            if (!hasChosenCracked(uuid)) storeCracked(uuid);
            awaiting.remove(uuid);
            if (plugin.getPlayerForUUID(uuid) != player) return;
            if (defaulted && audience != null) {
                var defaultedMessage = readMessage("prompt.account-type.defaulted");
                if (defaultedMessage != null) audience.sendMessage(defaultedMessage);
            }
            authorization.showLoginOrRegister(user, player, audience);
        } finally {
            choosing.remove(uuid);
        }
    }

    private boolean markChoosing(UUID uuid) {
        return uuid != null && choosing.add(uuid);
    }

    private User eligibleUser(UUID uuid) {
        if (!enabled()) {
            throw new InvalidCommandArgument(message("error.account-type-disabled"));
        }
        var user = plugin.getDatabaseProvider().getByUUID(uuid);
        if (user == null) {
            throw new InvalidCommandArgument(message("error.unknown"));
        }
        if (user.isRegistered()) {
            throw new InvalidCommandArgument(message("error.already-registered"));
        }
        if (user.autoLoginEnabled()) {
            throw new InvalidCommandArgument(message("error.not-cracked"));
        }
        if (hasChosenCracked(uuid)) {
            throw new InvalidCommandArgument(message("error.account-type-already-chosen"));
        }
        return user;
    }

    private boolean retriable(InvalidCommandArgument error) {
        var shown = error.getErrorMessage();
        return shown != null
                && (shown.equals(message("error.not-paid"))
                        || shown.equals(message("error.premium-throttled"))
                        || shown.equals(message("error.premium-unknown")));
    }

    private void send(P player, Audience audience, boolean reminder) {
        if (audience == null) return;
        boolean dialogShown = false;
        if (!reminder) {
            try {
                var dialogs = plugin.getAuthDialogs();
                dialogShown = dialogs != null && dialogs.showAccountType(player, null);
            } catch (RuntimeException e) {
                plugin.getLogger()
                        .warn("Could not show the Premium/Cracked dialog: " + e.getMessage());
            }
        }
        try {
            var introKey = reminder ? "prompt.account-type.reminder" : "prompt.account-type.text";
            if (unavailable(introKey)) introKey = "prompt.account-type.text";
            audience.sendMessage(
                    AccountTypeMessages.chatPrompt(
                            readMessage(introKey, "Are you a Premium or Cracked player?"),
                            readMessage("prompt.account-type.premium", "[Premium]"),
                            readMessage(
                                    "prompt.account-type.premium-hover", "Paid Minecraft account"),
                            readMessage("prompt.account-type.cracked", "[Cracked]"),
                            readMessage(
                                    "prompt.account-type.cracked-hover",
                                    "Offline account, register a password")));
        } catch (RuntimeException e) {
            plugin.getLogger()
                    .warn("Could not send the Premium/Cracked chat prompt: " + e.getMessage());
        }
        if (dialogShown || !plugin.getConfiguration().get(USE_TITLES)) return;
        try {
            var refresh = plugin.getConfiguration().get(MILLISECONDS_TO_REFRESH_NOTIFICATION);
            var title = readMessage("title.account-type");
            var subtitle = readMessage("subtitle.account-type");
            if (title == null || subtitle == null) return;
            audience.showTitle(
                    Title.title(
                            title,
                            subtitle,
                            Title.Times.times(
                                    Duration.ofMillis(0),
                                    Duration.ofMillis(refresh > 0 ? (long) (refresh * 1.1) : 10000),
                                    Duration.ofMillis(0))));
        } catch (RuntimeException e) {
            plugin.getLogger().warn("Could not show the Premium/Cracked title: " + e.getMessage());
        }
    }

    /**
     * Reads a message without letting a broken messages.conf abort the prompt. A missing or
     * unreadable key is logged and replaced with {@code fallback} when one is given.
     */
    private TextComponent readMessage(String key, String fallback) {
        var message = readMessage(key);
        return message != null ? message : Component.text(fallback);
    }

    private TextComponent readMessage(String key) {
        try {
            if (plugin.getMessages().isEmpty(key)) return null;
            return plugin.getMessages().getMessage(key);
        } catch (RuntimeException e) {
            plugin.getLogger().warn("Could not read message '" + key + "': " + e.getMessage());
            return null;
        }
    }

    private boolean unavailable(String key) {
        return readMessage(key) == null;
    }

    private boolean hasChosenCracked(UUID uuid) {
        var cached = crackedChoice.getIfPresent(uuid);
        if (cached != null) return cached;
        // The server thread must not wait on the database. A missing prefetch asks once; the
        // choice is read on the next connection.
        if (plugin.mainThread()) return false;
        return Boolean.TRUE.equals(crackedChoice.get(uuid, this::readChoice));
    }

    private boolean readChoice(UUID uuid) {
        var database = plugin.getDatabaseProvider();
        if (database instanceof AuthenticDatabaseProvider<?> provider) {
            return provider.hasCrackedAccountChoice(uuid);
        }
        return false;
    }

    private void storeCracked(UUID uuid) {
        crackedChoice.put(uuid, true);
        var database = plugin.getDatabaseProvider();
        if (database instanceof AuthenticDatabaseProvider<?> provider) {
            provider.setCrackedAccountChoice(uuid);
        }
    }

    private UUID uuid(P player) {
        return player == null ? null : plugin.getPlatformHandle().getUUIDForPlayer(player);
    }

    private TextComponent message(String key) {
        return plugin.getMessages().getMessage(key);
    }
}
