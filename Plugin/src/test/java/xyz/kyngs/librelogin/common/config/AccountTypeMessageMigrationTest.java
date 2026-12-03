/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.util.Set;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import xyz.kyngs.librelogin.api.BiHolder;
import xyz.kyngs.librelogin.common.JULLogger;

class AccountTypeMessageMigrationTest {

    @TempDir java.nio.file.Path folder;

    @Test
    void objectShapedAccountTypeGainsTheTextChildAndKeepsCustomButtons() throws Exception {
        Files.writeString(
                folder.resolve("messages.conf"),
                """
                revision=0
                prompt {
                  account-type {
                    premium="CUSTOM PREMIUM"
                    premium-hover="hover p"
                    cracked="CUSTOM CRACKED"
                    cracked-hover="hover c"
                    reminder="remind me"
                    defaulted="defaulted"
                  }
                }
                """);

        var helper = load().getHelper();

        assertEquals(
                MessageKeys.PROMPT_ACCOUNT_TYPE.defaultValue(),
                helper.getString("prompt.account-type.text"));
        assertEquals("CUSTOM PREMIUM", helper.getString("prompt.account-type.premium"));
        assertEquals("CUSTOM CRACKED", helper.getString("prompt.account-type.cracked"));
        assertTrue(helper.resolve("prompt.account-type").isMap());
        assertFalse(helper.resolve("prompt.account-type.text").isMap());
        assertTrue(
                Files.readString(folder.resolve("messages.conf"))
                                .contains("prompt.account-type.text")
                        || Files.readString(folder.resolve("messages.conf")).contains("text="));
    }

    @Test
    void oldScalarAccountTypeIsKeptAsTheTextChild() throws Exception {
        Files.writeString(
                folder.resolve("messages.conf"),
                """
                revision=0
                prompt {
                  account-type="My custom question"
                }
                """);

        var helper = load().getHelper();

        assertEquals("My custom question", helper.getString("prompt.account-type.text"));
        assertEquals(
                MessageKeys.PROMPT_ACCOUNT_TYPE_PREMIUM.defaultValue(),
                helper.getString("prompt.account-type.premium"));
        assertTrue(helper.resolve("prompt.account-type").isMap());
    }

    private ConfigurateConfiguration load() throws Exception {
        return new ConfigurateConfiguration(
                folder.toFile(),
                "messages.conf",
                Set.of(new BiHolder<>(MessageKeys.class, "")),
                "test",
                new JULLogger(Logger.getLogger("test"), () -> false));
    }
}
