/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.online;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class OnlineKindTest {

    @Test
    void bedrockIsSeparateFromPremiumAndCracked() {
        assertEquals(OnlineKind.BEDROCK, OnlineKind.classify(true, true, true));
        assertEquals(OnlineKind.BEDROCK, OnlineKind.classify(true, false, false));
    }

    @Test
    void premiumAutologinIsNotPending() {
        assertEquals(OnlineKind.PREMIUM, OnlineKind.classify(false, true, true));
        assertEquals(OnlineKind.PREMIUM, OnlineKind.classify(false, true, false));
    }

    @Test
    void unauthorizedJavaPlayersArePendingUntilTheyFinishLogin() {
        assertEquals(OnlineKind.PENDING, OnlineKind.classify(false, false, false));
        assertEquals(OnlineKind.CRACKED, OnlineKind.classify(false, false, true));
    }

    @Test
    void percentIsRoundedAndSafeAtZero() {
        assertEquals(0, OnlineKind.percent(0, 0));
        assertEquals(0, OnlineKind.percent(1, 0));
        assertEquals(33, OnlineKind.percent(1, 3));
        assertEquals(67, OnlineKind.percent(2, 3));
    }

    @Test
    void profileRoundTripKeepsTheNameAndDropsBrokenValues() {
        var stored = OnlineKind.profile(OnlineKind.CRACKED, "Steve");
        var parsed = OnlineKind.parse(stored);
        assertEquals(OnlineKind.CRACKED, parsed.kind());
        assertEquals("Steve", parsed.name());

        assertEquals(OnlineKind.BEDROCK, OnlineKind.parse("bedrock").kind());
        assertNull(OnlineKind.parse("bedrock").name());
        assertEquals("Alex", OnlineKind.parse("premium\nAlex\nextra").name());
        assertNull(OnlineKind.parse("nope"));
        assertNull(OnlineKind.parse(null));
        assertNull(OnlineKind.parse("pending\n  \n").name());
    }

    @Test
    void tallyDoesNotDoubleCount() {
        var tally =
                new OnlineKind.Tally(0, 0, 0, 0)
                        .plus(OnlineKind.PREMIUM)
                        .plus(OnlineKind.PREMIUM)
                        .plus(OnlineKind.CRACKED)
                        .plus(OnlineKind.BEDROCK)
                        .plus(OnlineKind.PENDING);
        assertEquals(2, tally.premium());
        assertEquals(1, tally.cracked());
        assertEquals(1, tally.bedrock());
        assertEquals(1, tally.pending());
        assertEquals(5, tally.total());
    }
}
