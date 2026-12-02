/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.authorization;

import xyz.kyngs.librelogin.lib.adventure.text.Component;
import xyz.kyngs.librelogin.lib.adventure.text.TextComponent;
import xyz.kyngs.librelogin.lib.adventure.text.event.ClickEvent;
import xyz.kyngs.librelogin.lib.adventure.text.event.HoverEvent;

/**
 * Chat fallback for the Premium / Cracked prompt. The buttons run {@code /accounttype}, which is
 * allowed while the player is still unauthorized. Dialog clients (1.21.6+) get a native window in
 * addition to this line, matching the login dialogs.
 */
public final class AccountTypeMessages {

    public static final String PREMIUM_COMMAND = "/accounttype premium";
    public static final String CRACKED_COMMAND = "/accounttype cracked";

    private AccountTypeMessages() {}

    /**
     * Builds the clickable chat prompt.
     *
     * @param intro the sentence before the buttons
     * @param premiumLabel the visible Premium button
     * @param premiumHover hover text for the Premium button
     * @param crackedLabel the visible Cracked button
     * @param crackedHover hover text for the Cracked button
     * @return the combined component
     */
    public static TextComponent chatPrompt(
            TextComponent intro,
            TextComponent premiumLabel,
            TextComponent premiumHover,
            TextComponent crackedLabel,
            TextComponent crackedHover) {
        var premium =
                orEmpty(premiumLabel)
                        .clickEvent(ClickEvent.runCommand(PREMIUM_COMMAND))
                        .hoverEvent(HoverEvent.showText(orEmpty(premiumHover)));
        var cracked =
                orEmpty(crackedLabel)
                        .clickEvent(ClickEvent.runCommand(CRACKED_COMMAND))
                        .hoverEvent(HoverEvent.showText(orEmpty(crackedHover)));
        return orEmpty(intro)
                .append(Component.newline())
                .append(premium)
                .append(Component.space())
                .append(cracked);
    }

    private static TextComponent orEmpty(TextComponent component) {
        return component == null ? Component.empty() : component;
    }
}
