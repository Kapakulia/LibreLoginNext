/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InactivePurgeTest {

    @Test
    void floodgateIdsAreTheZeroPrefixAndOfflineIdsAreNot() {
        var bedrock = new UUID(0, 0x1234L);
        assertTrue(InactivePurge.isFloodgateId(bedrock));
        assertTrue(bedrock.toString().startsWith("00000000-0000-0000-"));

        var offline =
                UUID.nameUUIDFromBytes("OfflinePlayer:Steve".getBytes(StandardCharsets.UTF_8));
        assertFalse(InactivePurge.isFloodgateId(offline));
        assertFalse(offline.toString().startsWith("00000000-0000-0000-"));
        assertFalse(InactivePurge.isFloodgateId(null));
    }

    @Test
    void crackedOnlyKeepsPremiumAndLinkedBedrockAndEveryoneOnline() {
        var cracked = InactivePurge.where(true, 0);
        assertTrue(cracked.contains("premium_uuid IS NULL"));
        assertTrue(cracked.contains("uuid NOT LIKE '00000000-0000-0000-%'"));
        assertTrue(
                cracked.contains("hashed_password IS NULL AND secret IS NULL AND email IS NULL"));
        assertFalse(cracked.contains("NOT IN"));

        var withOnline = InactivePurge.where(true, 2);
        assertTrue(withOnline.contains("uuid NOT IN (?,?)"));

        var everyone = InactivePurge.where(false, 1);
        assertFalse(everyone.contains("premium_uuid"));
        assertTrue(everyone.startsWith("last_seen < ?"));
        assertTrue(everyone.contains("uuid NOT IN (?)"));
    }

    @Test
    void onlineParametersSkipNulls() {
        var id = UUID.randomUUID();
        assertEquals(List.of(id.toString()), InactivePurge.onlineParameters(List.of(id)));
        assertTrue(InactivePurge.onlineParameters(null).isEmpty());
    }
}
