package com.waenhancer.library.core;

import static com.waenhancer.library.core.LibraryFixture.ME;
import static com.waenhancer.library.core.LibraryFixture.W4B;
import static com.waenhancer.library.core.LibraryFixture.WA;
import static com.waenhancer.library.core.LibraryFixture.jpeg;
import static com.waenhancer.library.core.LibraryFixture.mp4;
import static com.waenhancer.library.core.LibraryFixture.request;
import static com.waenhancer.library.core.LibraryFixture.source;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Regression tests for view-once caption preservation, metadata complementation, deduplication
 * with distinct captions, lookup/cache invalidation, view-once badge rules, and timestamp
 * resolution.
 */
public class ViewOnceMetadataAndPresentationTest {
    private static final String ALICE = "5511888880000@s.whatsapp.net";
    private static final String BOB = "5511777770000@s.whatsapp.net";
    private static final String MULTILINE_UNICODE = "Line 1 — café ☕\nLine 2: 🚀🎉✨\n  Indented line\twith tab";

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
    public void viewOncePhotoAndVideoPreserveCaptionsTimestampsAndOriginAcrossRestarts() throws Exception {
        long photoTs = 1_730_000_111_000L;
        long videoTs = 1_730_000_222_000L;
        long ownPhotoTs = 1_730_000_333_000L;

        library.importMedia(request(ALICE, "VO_P_CAP").viewOnce(true).userInitiated(false)
                .keepReceivedViewOnce(true).messageTimestamp(photoTs).caption(MULTILINE_UNICODE).build(),
                source(jpeg(1)));
        library.importMedia(request(ALICE, "VO_P_NOCAP").viewOnce(true).userInitiated(false)
                .keepReceivedViewOnce(true).messageTimestamp(photoTs + 1).build(),
                source(jpeg(2)));
        library.importMedia(request(ALICE, "VO_V_CAP").viewOnce(true).userInitiated(false)
                .keepReceivedViewOnce(true).messageTimestamp(videoTs).caption("Video caption 🎬").build(),
                source(mp4(3, 40_000)));
        library.importMedia(request(ALICE, "VO_V_NOCAP").viewOnce(true).userInitiated(false)
                .keepReceivedViewOnce(true).messageTimestamp(videoTs + 1).build(),
                source(mp4(4, 40_000)));
        library.importMedia(request(ALICE, "VO_OWN").fromMe(true).viewOnce(true).userInitiated(true)
                .messageTimestamp(ownPhotoTs).caption("Own view-once").build(),
                source(jpeg(5)));

        // Reopen catalog to verify full persistence across process restarts.
        MediaLibrary reopened = fixture.open();

        LibraryItem pCap = reopened.lookup(WA, ME, ALICE, null, "VO_P_CAP", false);
        assertNotNull(pCap);
        assertEquals(MULTILINE_UNICODE, pCap.caption);
        assertEquals(photoTs, pCap.messageTimestamp);
        assertTrue(pCap.viewOnce);
        assertTrue(pCap.viewOnceKnown);
        assertFalse(pCap.isVideo());

        LibraryItem pNoCap = reopened.lookup(WA, ME, ALICE, null, "VO_P_NOCAP", false);
        assertNotNull(pNoCap);
        assertNull(pNoCap.caption);
        assertEquals(photoTs + 1, pNoCap.messageTimestamp);
        assertTrue(pNoCap.viewOnce);

        LibraryItem vCap = reopened.lookup(WA, ME, ALICE, null, "VO_V_CAP", false);
        assertNotNull(vCap);
        assertEquals("Video caption 🎬", vCap.caption);
        assertEquals(videoTs, vCap.messageTimestamp);
        assertTrue(vCap.isVideo());
        assertTrue(vCap.viewOnce);

        LibraryItem vNoCap = reopened.lookup(WA, ME, ALICE, null, "VO_V_NOCAP", false);
        assertNotNull(vNoCap);
        assertNull(vNoCap.caption);
        assertTrue(vNoCap.isVideo());

        LibraryItem own = reopened.lookup(WA, ME, ALICE, null, "VO_OWN", true);
        assertNotNull(own);
        assertEquals("Own view-once", own.caption);
        assertEquals(ownPhotoTs, own.messageTimestamp);
        assertTrue(own.fromMe);
        assertTrue(own.viewOnce);
        assertTrue(own.viewOnceKnown);
    }

    @Test
    public void alreadyPresentReimportComplementsMissingMetadataWithoutReadingBytesOrOverwritingExisting() throws Exception {
        // Initial import without caption or timestamp (simulating pre-fix catalog row).
        MediaLibrary.ImportResult first = library.importMedia(
                request(ALICE, "COMP1").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(0L).build(),
                source(jpeg(10)));
        assertEquals(MediaLibrary.ImportStatus.CREATED, first.status);
        assertNull(first.item.caption);
        assertEquals(0L, first.item.messageTimestamp);
        long genAfterCreate = library.generation();

        // Later re-import of the same message with valid caption & timestamp complements metadata.
        AtomicInteger streamOpened = new AtomicInteger();
        MediaLibrary.ImportResult complemented = library.importMedia(
                request(ALICE, "COMP1").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(1_730_111_000_000L).caption("Recovered caption").build(),
                LibraryFixture.unreadable(streamOpened));
        assertEquals(MediaLibrary.ImportStatus.ALREADY_PRESENT, complemented.status);
        assertEquals("bytes must not be re-read when blob is intact", 0, streamOpened.get());
        assertEquals("Recovered caption", complemented.item.caption);
        assertEquals(1_730_111_000_000L, complemented.item.messageTimestamp);
        long genAfterComplement = library.generation();
        assertTrue("generation must bump when metadata is complemented", genAfterComplement > genAfterCreate);

        // Subsequent re-import with missing caption must NEVER erase the stored caption or bump generation.
        MediaLibrary.ImportResult missingCaption = library.importMedia(
                request(ALICE, "COMP1").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(0L).caption(null).build(),
                LibraryFixture.unreadable(streamOpened));
        assertEquals(MediaLibrary.ImportStatus.ALREADY_PRESENT, missingCaption.status);
        assertEquals("Recovered caption", missingCaption.item.caption);
        assertEquals(1_730_111_000_000L, missingCaption.item.messageTimestamp);
        assertEquals("no-op reimport must not bump generation", genAfterComplement, library.generation());

        // Subsequent re-import with a different caption must not overwrite the already stored caption.
        MediaLibrary.ImportResult otherCaption = library.importMedia(
                request(ALICE, "COMP1").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(1_730_999_000_000L).caption("Different text").build(),
                LibraryFixture.unreadable(streamOpened));
        assertEquals("Recovered caption", otherCaption.item.caption);
        assertEquals(1_730_111_000_000L, otherCaption.item.messageTimestamp);
        assertEquals(genAfterComplement, library.generation());
    }

    @Test
    public void repairAndTrashRestoreComplementMissingCaptionWithoutErasingExistingCaption() throws Exception {
        byte[] bytes = jpeg(20);
        MediaLibrary.ImportResult created = library.importMedia(
                request(ALICE, "REP_CAP").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(0L).build(),
                source(bytes));
        assertNull(created.item.caption);

        // Simulate missing blob -> repair complements caption and timestamp.
        assertTrue(library.fileOf(created.item).delete());
        MediaLibrary.ImportResult repaired = library.importMedia(
                request(ALICE, "REP_CAP").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(1_730_222_000_000L).caption("Caption on repair").build(),
                source(bytes));
        assertEquals(MediaLibrary.ImportStatus.REPAIRED, repaired.status);
        assertEquals("Caption on repair", repaired.item.caption);
        assertEquals(1_730_222_000_000L, repaired.item.messageTimestamp);

        // Another repair without caption must keep the existing caption intact.
        assertTrue(library.fileOf(repaired.item).delete());
        MediaLibrary.ImportResult repairedWithoutCaption = library.importMedia(
                request(ALICE, "REP_CAP").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(0L).caption(null).build(),
                source(bytes));
        assertEquals(MediaLibrary.ImportStatus.REPAIRED, repairedWithoutCaption.status);
        assertEquals("Caption on repair", repairedWithoutCaption.item.caption);
        assertEquals(1_730_222_000_000L, repairedWithoutCaption.item.messageTimestamp);

        // Trash restore also complements missing caption.
        MediaLibrary.ImportResult trashedItem = library.importMedia(
                request(ALICE, "TRASH_CAP").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true).build(),
                source(jpeg(21)));
        assertTrue(library.trash(trashedItem.item.uuid));
        MediaLibrary.ImportResult restored = library.importMedia(
                request(ALICE, "TRASH_CAP").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .caption("Added on restore").build(),
                LibraryFixture.unreadable(new AtomicInteger()));
        assertEquals(MediaLibrary.ImportStatus.RESTORED_FROM_TRASH, restored.status);
        assertEquals("Added on restore", restored.item.caption);
    }

    @Test
    public void identicalBytesOnDifferentMessagesKeepDistinctCaptionsAndDeduplicateBlob() throws Exception {
        byte[] sharedPhoto = jpeg(30);
        MediaLibrary.ImportResult m1 = library.importMedia(
                request(ALICE, "DUP1").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(1_000L).caption("Caption for Alice").build(),
                source(sharedPhoto));
        MediaLibrary.ImportResult m2 = library.importMedia(
                request(BOB, "DUP2").viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(2_000L).caption("Caption for Bob").build(),
                source(sharedPhoto));
        MediaLibrary.ImportResult m3 = library.importMedia(
                request(ALICE, "DUP1").packageName(W4B).viewOnce(true).userInitiated(false).keepReceivedViewOnce(true)
                        .messageTimestamp(3_000L).caption("Caption in W4B").build(),
                source(sharedPhoto));

        assertEquals(MediaLibrary.ImportStatus.CREATED, m1.status);
        assertEquals(MediaLibrary.ImportStatus.DEDUPLICATED, m2.status);
        assertEquals(MediaLibrary.ImportStatus.DEDUPLICATED, m3.status);
        assertEquals("one deduplicated blob on disk", 1, library.blobs().listBlobs().size());
        assertEquals(m1.item.sha256, m2.item.sha256);
        assertEquals(m1.item.sha256, m3.item.sha256);
        assertNotEquals(m1.item.uuid, m2.item.uuid);
        assertEquals("Caption for Alice", library.lookup(WA, ME, ALICE, null, "DUP1", false).caption);
        assertEquals("Caption for Bob", library.lookup(WA, ME, BOB, null, "DUP2", false).caption);
        assertEquals("Caption in W4B", library.lookup(W4B, ME, ALICE, null, "DUP1", false).caption);
    }

    @Test
    public void initialImportPropagatesCaptionFromCandidatesToImporter() throws Exception {
        File mediaFile = new File(fixture.root, "sweep-photo.jpg");
        Files.write(mediaFile.toPath(), jpeg(40));

        List<InitialImport.Candidate> rows = Collections.singletonList(
                new InitialImport.Candidate(10L, ALICE, null, "SWEEP_1", false, 1_730_555_000_000L,
                        mediaFile, MULTILINE_UNICODE));
        List<String> receivedCaptions = new ArrayList<>();
        InitialImport.Candidates candidates = new InitialImport.Candidates() {
            @Override
            public List<InitialImport.Candidate> page(long afterRowId, int limit) {
                return afterRowId < 10L ? rows : Collections.emptyList();
            }

            @Override
            public long maxRowId() {
                return 10L;
            }
        };
        MediaLibrary.SweepState[] state = { new MediaLibrary.SweepState(0, false, 0) };
        InitialImport.Progress progress = new InitialImport.Progress() {
            @Override public MediaLibrary.SweepState load() { return state[0]; }
            @Override public void save(MediaLibrary.SweepState next) { state[0] = next; }
        };

        InitialImport.Report report = InitialImport.run(candidates, candidate -> {
            receivedCaptions.add(candidate.caption);
            return InitialImport.Settled.IMPORTED;
        }, progress, 10, () -> false);

        assertEquals(1, report.imported);
        assertEquals(Collections.singletonList(MULTILINE_UNICODE), receivedCaptions);
    }

    @Test
    public void inlineBinderPropagatesMetadataAndRefreshesWhenCaptionIsComplemented() throws Exception {
        library.importMedia(request(ALICE, "BIND1").viewOnce(true).userInitiated(false)
                .keepReceivedViewOnce(true).messageTimestamp(1_730_666_000_000L).build(), source(jpeg(50)));

        InlineBinder<Object> binder = new InlineBinder<>();
        InlineBinder.Source source = new InlineBinder.Source() {
            @Override
            public String stateToken() {
                return library.generation() + ":vo1";
            }

            @Override
            public InlineBinder.Answer lookup(InlineBinder.Ref ref) {
                LibraryItem item = library.lookup(ref.packageName, ref.ownJid, ref.chatJid, ref.chatAltJid,
                        ref.messageKey, ref.fromMe);
                if (item == null || !item.isAvailable()) return new InlineBinder.Answer("", "");
                return new InlineBinder.Answer(item.uuid, item.sha256, item.mediaKind, item.caption,
                        item.messageTimestamp, item.viewOnce, item.viewOnceKnown);
            }
        };

        Object row = new Object();
        InlineBinder.Ref ref = new InlineBinder.Ref(WA, ME, ALICE, null, "BIND1", false);
        InlineBinder.Answer before = binder.resolve(binder.bind(row, ref), source, fixture.clock.get());
        assertNotNull(before);
        assertNull(before.caption);
        assertEquals(1_730_666_000_000L, before.messageTimestamp);
        assertTrue(before.isConfirmedViewOnce());
        assertFalse(before.isVideo());

        // Complement caption -> library generation bumps -> InlineBinder cache misses and serves new caption.
        library.importMedia(request(ALICE, "BIND1").viewOnce(true).userInitiated(false)
                .keepReceivedViewOnce(true).messageTimestamp(1_730_666_000_000L).caption("Late caption").build(),
                LibraryFixture.unreadable(new AtomicInteger()));

        InlineBinder.Answer after = binder.resolve(binder.bind(row, ref), source, fixture.clock.get());
        assertNotNull(after);
        assertEquals("Late caption", after.caption);
        assertEquals(before.uuid, after.uuid);
    }

    @Test
    public void viewOnceBadgeTimestampAndCaptionResolutionFollowOriginAndPrecedenceRules() {
        // Confirmed catalog origin always decides.
        assertTrue(InlinePresentation.showViewOnceBadge(false, true, true));
        assertTrue(InlinePresentation.showViewOnceBadge(true, true, true));
        assertFalse("confirmed normal media never gets badge", InlinePresentation.showViewOnceBadge(true, false, true));
        assertFalse(InlinePresentation.showViewOnceBadge(false, false, true));
        // Unknown catalog origin (legacy migrated row) falls back to live row state.
        assertTrue(InlinePresentation.showViewOnceBadge(true, false, false));
        assertFalse(InlinePresentation.showViewOnceBadge(false, false, false));

        // Timestamp precedence: catalog > live message > 0.
        assertEquals(1000L, InlinePresentation.resolveMessageTimestamp(1000L, 2000L));
        assertEquals(2000L, InlinePresentation.resolveMessageTimestamp(0L, 2000L));
        assertEquals(0L, InlinePresentation.resolveMessageTimestamp(0L, -5L));

        // Caption precedence: catalog > live message > null, preserving whitespace/newlines.
        assertEquals("from catalog", InlinePresentation.resolveCaption("from catalog", "from msg"));
        assertEquals("  line1\nline2  ", InlinePresentation.resolveCaption(null, "  line1\nline2  "));
        assertEquals("  line1\nline2  ", InlinePresentation.resolveCaption("", "  line1\nline2  "));
        assertNull(InlinePresentation.resolveCaption("", ""));
        assertNull(InlinePresentation.resolveCaption(null, null));
    }

    @Test
    public void clampCaptionPreservesUnicodeAndDoesNotSplitSurrogatePairs() {
        assertNull(ImportRequest.clampCaption(null));
        assertNull(ImportRequest.clampCaption(""));
        assertEquals(MULTILINE_UNICODE, ImportRequest.clampCaption(MULTILINE_UNICODE));

        // Build a string where the 4096th UTF-16 char is a high surrogate of a rocket emoji.
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ImportRequest.MAX_CAPTION - 1; i++) sb.append('a');
        sb.append("🚀"); // 2 UTF-16 code units -> total length MAX_CAPTION + 1
        String clamped = ImportRequest.clampCaption(sb.toString());
        assertNotNull(clamped);
        assertEquals(ImportRequest.MAX_CAPTION - 1, clamped.length());
        assertFalse(Character.isHighSurrogate(clamped.charAt(clamped.length() - 1)));
    }
}
