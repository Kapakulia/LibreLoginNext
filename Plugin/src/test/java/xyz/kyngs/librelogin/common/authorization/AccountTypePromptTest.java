/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.authorization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import xyz.kyngs.librelogin.lib.adventure.text.Component;
import xyz.kyngs.librelogin.lib.adventure.text.event.ClickEvent;
import xyz.kyngs.librelogin.lib.adventure.text.event.HoverEvent;

class AccountTypePromptTest {

    @Test
    void asksOnlyNewPlayersWhoHaveNotChosen() {
        assertTrue(AccountTypePrompt.shouldAsk(true, false, false, false));
        assertFalse(AccountTypePrompt.shouldAsk(false, false, false, false));
        assertFalse(AccountTypePrompt.shouldAsk(true, true, false, false));
        assertFalse(AccountTypePrompt.shouldAsk(true, false, true, false));
        assertFalse(AccountTypePrompt.shouldAsk(true, false, false, true));
    }

    @Test
    void chatButtonsRunTheChoiceCommandAndKeepHoverText() {
        var prompt =
                AccountTypeMessages.chatPrompt(
                        Component.text("Choose"),
                        Component.text("[Premium]"),
                        Component.text("paid account"),
                        Component.text("[Cracked]"),
                        Component.text("offline account"));

        var premium = button(prompt, AccountTypeMessages.PREMIUM_COMMAND);
        var cracked = button(prompt, AccountTypeMessages.CRACKED_COMMAND);
        assertEquals(Component.text("paid account"), hoverText(premium));
        assertEquals(Component.text("offline account"), hoverText(cracked));
        assertTrue(UnauthorizedCommands.alwaysAllowed("accounttype"));
        assertFalse(UnauthorizedCommands.alwaysAllowed("premium"));
        assertFalse(UnauthorizedCommands.alwaysAllowed("register"));
    }

    @SuppressWarnings("unchecked")
    private static Component hoverText(Component component) {
        return ((HoverEvent<Component>) component.hoverEvent()).value();
    }

    private static Component button(Component prompt, String command) {
        for (var child : prompt.children()) {
            var click = child.clickEvent();
            if (click == null || !(click.payload() instanceof ClickEvent.Payload.Text text)) {
                continue;
            }
            if (command.equals(text.value())) return child;
        }
        throw new AssertionError("missing button " + command);
    }
}
