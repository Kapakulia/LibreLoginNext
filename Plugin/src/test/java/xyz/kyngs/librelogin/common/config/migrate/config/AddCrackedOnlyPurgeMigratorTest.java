/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.config.migrate.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.util.Set;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.spongepowered.configurate.CommentedConfigurationNode;
import xyz.kyngs.librelogin.api.BiHolder;
import xyz.kyngs.librelogin.common.JULLogger;
import xyz.kyngs.librelogin.common.config.ConfigurateConfiguration;
import xyz.kyngs.librelogin.common.config.ConfigurateHelper;
import xyz.kyngs.librelogin.common.config.ConfigurationKeys;

class AddCrackedOnlyPurgeMigratorTest {

    @TempDir java.nio.file.Path folder;

    @Test
    void addsTheDefaultWhenTheKeyIsMissing() {
        var root = CommentedConfigurationNode.root();
        new AddCrackedOnlyPurgeMigrator().migrate(new ConfigurateHelper(root), null);
        assertEquals(Boolean.TRUE, root.node("privacy", "auto-purge-cracked-only").getBoolean());
    }

    @Test
    void leavesAnExplicitFalseUntouched() {
        var root = CommentedConfigurationNode.root();
        root.node("privacy", "auto-purge-cracked-only").raw(false);
        new AddCrackedOnlyPurgeMigrator().migrate(new ConfigurateHelper(root), null);
        assertEquals(Boolean.FALSE, root.node("privacy", "auto-purge-cracked-only").getBoolean());
    }

    @Test
    void existingConfigGainsTheDefaultOnLoad() throws Exception {
        Files.writeString(
                folder.resolve("config.conf"),
                """
                revision=1
                privacy {
                  auto-purge-inactive-days=90
                }
                """);
        var loaded =
                new ConfigurateConfiguration(
                        folder.toFile(),
                        "config.conf",
                        Set.of(new BiHolder<>(ConfigurationKeys.class, "")),
                        "test",
                        new JULLogger(Logger.getLogger("test"), () -> false),
                        new RemoveDefaultJdbcUrlMigrator(),
                        new AddCrackedOnlyPurgeMigrator());
        assertEquals(
                Boolean.TRUE, loaded.getHelper().get(ConfigurationKeys.AUTO_PURGE_CRACKED_ONLY));
        assertTrue(
                Files.readString(folder.resolve("config.conf"))
                        .contains("auto-purge-cracked-only"));
        assertEquals(90, loaded.getHelper().get(ConfigurationKeys.AUTO_PURGE_INACTIVE_DAYS));
    }
}
