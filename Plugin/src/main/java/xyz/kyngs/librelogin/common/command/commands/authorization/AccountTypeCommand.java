/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.command.commands.authorization;

import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Private;
import co.aikar.commands.annotation.Subcommand;
import co.aikar.commands.annotation.Syntax;
import java.util.concurrent.CompletionStage;
import xyz.kyngs.librelogin.common.AuthenticLibreLogin;
import xyz.kyngs.librelogin.lib.adventure.audience.Audience;

/**
 * Choice command for the new-player Premium / Cracked prompt. Chat clicks and players who type it
 * themselves both land here. The same permission as {@code /register} is required, because the
 * choice is the step in front of registration.
 *
 * @param <P> the platform-specific player type
 */
@Private
@CommandAlias("accounttype")
@CommandPermission("librelogin.command.register")
public class AccountTypeCommand<P> extends AuthorizationCommand<P> {

    /**
     * Constructs the account-type command.
     *
     * @param plugin the plugin instance
     */
    public AccountTypeCommand(AuthenticLibreLogin<P, ?> plugin) {
        super(plugin);
    }

    /**
     * Chooses Mojang autologin. Verifies the name, stores the premium UUID and kicks so the next
     * connection uses online mode, the same sequence as {@code /premium confirm}.
     *
     * @param sender the player
     * @return a completion stage representing execution
     */
    @Subcommand("premium")
    @Syntax("{@@syntax.account-type-premium}")
    public CompletionStage<Void> onPremium(Audience sender) {
        return runAsync(() -> {
            var player = getPlayer(sender);
            checkUnauthorized(player);
            plugin.getAuthorizationProvider().getAccountTypePrompt().choosePremium(player, sender);
        });
    }

    /**
     * Chooses cracked registration and continues with the normal register prompt.
     *
     * @param sender the player
     * @return a completion stage representing execution
     */
    @Subcommand("cracked")
    @Syntax("{@@syntax.account-type-cracked}")
    public CompletionStage<Void> onCracked(Audience sender) {
        return runAsync(() -> {
            var player = getPlayer(sender);
            checkUnauthorized(player);
            plugin.getAuthorizationProvider()
                    .getAccountTypePrompt()
                    .chooseCracked(player, sender, false);
        });
    }
}
