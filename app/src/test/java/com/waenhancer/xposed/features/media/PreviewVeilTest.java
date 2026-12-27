package com.waenhancer.xposed.features.media;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PreviewVeilTest {
    private static int[] fill(int size, int color) {
        int[] pixels = new int[size];
        java.util.Arrays.fill(pixels, color);
        return pixels;
    }

    @Test
    public void keepsTheColoursAndPlacementOfThePhoto() {
        int[] photo = new int[200 * 100];
        for (int i = 0; i < photo.length; i++) photo[i] = i % 200 < 100 ? 0xFFFF0000 : 0xFF0000FF;
        PreviewVeil veil = PreviewVeil.render(photo, 200, 100);
        int row = veil.height / 2 * veil.width;
        assertEquals(0xFFFF0000, veil.pixels[row]);
        assertEquals(0xFF0000FF, veil.pixels[row + veil.width - 1]);
    }

    @Test
    public void detailInsideABlockCannotBeRecovered() {
        // Two photos whose blocks have the same average but opposite fine detail.
        int[] a = new int[200 * 200], b = new int[200 * 200];
        for (int i = 0; i < a.length; i++) {
            boolean on = (i % 200 + i / 200) % 2 == 0;
            a[i] = on ? 0xFFFFFFFF : 0xFF000000;
            b[i] = on ? 0xFF000000 : 0xFFFFFFFF;
        }
        assertArrayEquals(PreviewVeil.render(a, 200, 200).pixels, PreviewVeil.render(b, 200, 200).pixels);
    }

    @Test
    public void blockCountDoesNotGrowWithResolution() {
        for (int[] size : new int[][] { { 90, 160 }, { 720, 1280 }, { 1280, 720 }, { 40, 2000 }, { 3, 3 } }) {
            PreviewVeil veil = PreviewVeil.render(fill(size[0] * size[1], 0xFF336699), size[0], size[1]);
            assertTrue(Math.max(veil.width, veil.height) <= PreviewVeil.CELLS * PreviewVeil.CELL_PX);
            assertEquals(veil.width * veil.height, veil.pixels.length);
            assertEquals(0xFF336699, veil.pixels[veil.pixels.length / 2]);
        }
    }

    @Test
    public void unusableInputIsRefused() {
        assertNull(PreviewVeil.render(null, 1, 1));
        assertNull(PreviewVeil.render(new int[3], 2, 2));
        assertNull(PreviewVeil.render(new int[0], 0, 0));
    }
}
