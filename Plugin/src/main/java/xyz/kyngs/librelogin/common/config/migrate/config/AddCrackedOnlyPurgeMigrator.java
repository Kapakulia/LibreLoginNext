/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.config.migrate.config;

import xyz.kyngs.librelogin.api.Logger;
import xyz.kyngs.librelogin.common.config.ConfigurateHelper;
import xyz.kyngs.librelogin.common.config.migrate.ConfigurationMigrator;

/**
 * Revision 2 (0.26.4-2): inactive purge keeps premium accounts unless {@code
 * privacy.auto-purge-cracked-only} is set. Existing files gain the key as {@code true}.
 */
public class AddCrackedOnlyPurgeMigrator implements ConfigurationMigrator {

    static final String KEY = "privacy.auto-purge-cracked-only";

    @Override
    public void migrate(ConfigurateHelper helper, Logger logger) {
        var node = helper.resolve(KEY);
        if (node.virtual()) {
            helper.set(KEY, true);
            if (logger != null) {
                logger.info(
                        "Added "
                                + KEY
                                + " = true. Inactive purge now keeps premium accounts and linked"
                                + " Bedrock accounts.");
            }
        }
    }
}
