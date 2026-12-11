package com.waenhancer.library.core;

import static com.waenhancer.library.core.LibraryFixture.ME;
import static com.waenhancer.library.core.LibraryFixture.WA;
import static com.waenhancer.library.core.LibraryFixture.mp4;
import static com.waenhancer.library.core.LibraryFixture.request;
import static com.waenhancer.library.core.LibraryFixture.source;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;

/**
 * Tests for video viewport fitting, duration formatting, playback speed cycling, sender label
 * resolution, schema v5 duration persistence, lazy backfill, and backup round-trip.
 */
public class ViewerPresentationAndDurationTest {
    private static final String ALICE = "5511888880000@s.whatsapp.net";
    private static final String ALICE_LID = "123456789012345@lid";

    private LibraryFixture fixture;
    private MediaLibrary library;

    @Before
    public void setUp() throws Exception {
        fixture = new LibraryFixture();
        library = fixture.open();
    }

    @After
    public void tearDown() throws Exception {
        fixture.close();
    }

    @Test
    public void fitSizeUpscalesLowResAndDownscalesHighResWithoutDistortion() {
        // Low-res portrait video (360x640) on 1440x3120 screen -> scales up to full width 1440x2560
        assertArrayEquals(new int[] { 1440, 2560 }, ViewerPresentation.fitSize(360, 640, 1440, 3120));
        // Landscape video (1920x1080) on portrait screen (1080x2400) -> 1080x608
        assertArrayEquals(new int[] { 1080, 608 }, ViewerPresentation.fitSize(1920, 1080, 1080, 2400));
        // Landscape video on landscape screen (2400x1080) -> height-constrained 1920x1080
        assertArrayEquals(new int[] { 1920, 1080 }, ViewerPresentation.fitSize(1920, 1080, 2400, 1080));
        // Square video (480x480) on 1080x2400 -> upscaled to 1080x1080
        assertArrayEquals(new int[] { 1080, 1080 }, ViewerPresentation.fitSize(480, 480, 1080, 2400));
        // Invalid inputs fail safely
        assertNull(ViewerPresentation.fitSize(0, 480, 1080, 2400));
        assertNull(ViewerPresentation.fitSize(480, 0, 1080, 2400));
        assertNull(ViewerPresentation.fitSize(480, 480, 0, 2400));
    }

    @Test
    public void thumbnailAndPlayerDurationFormattingMatchWhatsAppConventions() {
        assertEquals("", ViewerPresentation.formatThumbDuration(0L));
        assertEquals("", ViewerPresentation.formatThumbDuration(-100L));
        assertEquals("0:01", ViewerPresentation.formatThumbDuration(200L));
        assertEquals("0:05", ViewerPresentation.formatThumbDuration(5_000L));
        assertEquals("0:25", ViewerPresentation.formatThumbDuration(25_200L));
        assertEquals("1:32", ViewerPresentation.formatThumbDuration(92_000L));
        assertEquals("1:02:15", ViewerPresentation.formatThumbDuration(3_735_000L));

        assertEquals("00:00", ViewerPresentation.formatPlayerTime(0L));
        assertEquals("00:00", ViewerPresentation.formatPlayerTime(-50L));
        assertEquals("00:03", ViewerPresentation.formatPlayerTime(3_400L));
        assertEquals("00:13", ViewerPresentation.formatPlayerTime(13_000L));
        assertEquals("01:32", ViewerPresentation.formatPlayerTime(92_000L));
        assertEquals("1:02:15", ViewerPresentation.formatPlayerTime(3_735_000L));
    }

    @Test
    public void playbackSpeedCyclesPredictablyAndFormats() {
        assertEquals(1.5f, ViewerPresentation.nextPlaybackSpeed(1.0f), 0.001f);
        assertEquals(2.0f, ViewerPresentation.nextPlaybackSpeed(1.5f), 0.001f);
        assertEquals(0.5f, ViewerPresentation.nextPlaybackSpeed(2.0f), 0.001f);
        assertEquals(1.0f, ViewerPresentation.nextPlaybackSpeed(0.5f), 0.001f);
        assertEquals(1.0f, ViewerPresentation.nextPlaybackSpeed(9.9f), 0.001f);
        assertEquals("1.0x", ViewerPresentation.formatSpeed(1.0f));
        assertEquals("1.5x", ViewerPresentation.formatSpeed(1.5f));
        assertEquals("2.0x", ViewerPresentation.formatSpeed(2.0f));
        assertEquals("0.5x", ViewerPresentation.formatSpeed(0.5f));
    }

    @Test
    public void senderLabelUsesYouForOwnMessagesAndAvoidsRawJids() {
        assertEquals("You", ViewerPresentation.senderLabel(true, "Alice", null, ALICE, null, "You"));
        assertEquals("Você", ViewerPresentation.senderLabel(true, "Alice", null, ALICE, null, "Você"));
        assertEquals("Bruno Venancio", ViewerPresentation.senderLabel(false, "Bruno Venancio", null, ALICE, null, "You"));
        // Never show a raw JID when chatTitle accidentally carries one
        assertEquals("+5511888880000", ViewerPresentation.senderLabel(false, ALICE, null, ALICE, null, "You"));
        // LID falls back to phone alt JID rather than showing raw @lid
        assertEquals("+5511888880000", ViewerPresentation.senderLabel(false, null, null, ALICE_LID, ALICE, "You"));
        assertEquals("", ViewerPresentation.senderLabel(false, null, null, ALICE_LID, null, "You"));
        // Group chats must show the sending participant, never the group name
        String groupJid = "120363012345678901@g.us";
        assertEquals("+5511999990000", ViewerPresentation.senderLabel(
                false, "Family Group", "5511999990000@s.whatsapp.net", groupJid, null, "You"));
        assertEquals("", ViewerPresentation.senderLabel(
                false, "Family Group", null, groupJid, null, "You"));
        assertEquals("You", ViewerPresentation.senderLabel(
                true, "Family Group", "5511999990000@s.whatsapp.net", groupJid, null, "You"));
    }

    @Test
    public void videoDurationPersistsOnImportBackfillAndBackupRestore() throws Exception {
        library.setDecodeProbe(new MediaLibrary.DecodeProbe() {
            @Override
            public String check(File file, String mimeType) {
                return null;
            }

            @Override
            public long durationMs(File file, String mimeType) {
                return 25_000L;
            }
        });
        LibraryItem withProbe = library.importMedia(
                request(ALICE, "VID1").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true).build(),
                source(mp4(1, 30_000))).item;
        assertEquals(25_000L, withProbe.durationMs);

        // Without probe (pre-existing video): duration starts at 0 and can be lazily backfilled once.
        library.setDecodeProbe(null);
        LibraryItem withoutProbe = library.importMedia(
                request(ALICE, "VID2").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true).build(),
                source(mp4(2, 30_000))).item;
        assertEquals(0L, withoutProbe.durationMs);
        assertTrue(library.updateBlobDuration(withoutProbe.sha256, 92_000L));
        assertFalse("already populated duration is not overwritten",
                library.updateBlobDuration(withoutProbe.sha256, 12_000L));

        MediaLibrary reopened = fixture.open();
        assertEquals(25_000L, reopened.lookup(WA, ME, ALICE, null, "VID1", false).durationMs);
        assertEquals(92_000L, reopened.lookup(WA, ME, ALICE, null, "VID2", false).durationMs);

        // Backup & restore into a fresh library preserves durations.
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new LibraryBackup(reopened).export(out, "strongpass".toCharArray());
        try (LibraryFixture restoredFixture = new LibraryFixture()) {
            MediaLibrary restored = restoredFixture.open();
            new LibraryBackup(restored).restore(new ByteArrayInputStream(out.toByteArray()), "strongpass".toCharArray());
            LibraryItem r1 = restored.lookup(WA, ME, ALICE, null, "VID1", false);
            LibraryItem r2 = restored.lookup(WA, ME, ALICE, null, "VID2", false);
            assertNotNull(r1);
            assertNotNull(r2);
            assertEquals(25_000L, r1.durationMs);
            assertEquals(92_000L, r2.durationMs);
        }
    }
}
