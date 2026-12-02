/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.authorization;

/** What happens when a new player does not answer the Premium / Cracked prompt. */
public enum AccountTypeIgnoreMode {

    /** Keep showing the prompt until the player chooses or the login time limit kicks them. */
    REMIND,

    /** After the configured delay, continue with the cracked registration flow. */
    CRACKED
}
