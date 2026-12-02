/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.authorization;

/**
 * Commands an unauthorized player may always run, in addition to {@code
 * allowed-commands-while-unauthorized}. Kept in code so an existing config that was generated
 * before the account-type prompt still lets the clickable buttons through.
 */
public final class UnauthorizedCommands {

    /** Root of the Premium / Cracked prompt command. */
    public static final String ACCOUNT_TYPE = "accounttype";

    private UnauthorizedCommands() {}

    /**
     * Whether the command root is always allowed before login.
     *
     * @param root the command root, without a leading slash or namespace
     * @return true if the command must not be blocked
     */
    public static boolean alwaysAllowed(String root) {
        return ACCOUNT_TYPE.equals(root);
    }
}
