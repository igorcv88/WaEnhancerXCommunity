package com.waenhancer.library.android;

import android.content.Context;

import com.waenhancer.library.core.GalleryAlbums;
import com.waenhancer.library.core.LibraryItem;
import com.waenhancer.library.core.MediaLibrary;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Shared explicit "Save to gallery" export used by both {@code MediaLibraryActivity} and
 * {@code LibraryViewerActivity}. Preserves existing access policy, album routing
 * ({@code DCIM/WhatsApp View Once} vs {@code DCIM/WhatsApp}), and {@link GallerySaver} pending
 * publication semantics.
 */
public final class GalleryExportHelper {
    private GalleryExportHelper() { }

    public static boolean canExport(LibraryItem item) {
        return item != null && !item.isTrashed() && item.isAvailable() && GallerySaver.supported();
    }

    /**
     * Exports {@code item} to the public gallery album and returns the relative album path on
     * success. Call from a background thread only after an explicit user action.
     */
    public static String export(Context context, MediaLibrary library, LibraryItem item) throws IOException {
        if (!canExport(item)) throw new IOException("Export not permitted or unavailable");
        String album = GalleryAlbums.relativePathFor(item.viewOnce);
        long timestampMs = item.messageTimestamp < 100_000_000_000L
                ? item.messageTimestamp * 1000L : item.messageTimestamp;
        String displayName = GalleryAlbums.displayName(item.sha256, timestampMs, item.mimeType);
        try (InputStream in = new FileInputStream(library.fileOf(item))) {
            GallerySaver.save(context.getContentResolver(), in, item.mimeType, displayName, album);
        }
        return album;
    }
}
