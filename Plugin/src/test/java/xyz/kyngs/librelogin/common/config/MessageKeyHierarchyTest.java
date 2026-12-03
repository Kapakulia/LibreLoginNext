/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.config;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Field;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import xyz.kyngs.librelogin.common.config.key.ConfigurationKey;

class MessageKeyHierarchyTest {

    @Test
    void noMessageKeyIsBothAValueAndAParent() throws Exception {
        var scalars = new ArrayList<String>();
        for (Field field : MessageKeys.class.getDeclaredFields()) {
            if (!ConfigurationKey.class.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            var key = (ConfigurationKey<?>) field.get(null);
            if (key.defaultValue() != null) scalars.add(key.key());
        }
        for (var parent : scalars) {
            var prefix = parent + ".";
            for (var child : scalars) {
                assertFalse(
                        child.startsWith(prefix),
                        parent + " is a value and also the parent of " + child);
            }
        }
    }
}
