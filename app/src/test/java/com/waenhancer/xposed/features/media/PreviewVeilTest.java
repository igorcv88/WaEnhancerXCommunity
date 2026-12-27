package com.waenhancer.xposed.features.media;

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

    private static int red(int color) {
        return color >> 16 & 0xFF;
    }

    @Test
    public void keepsTheColoursAndPlacementOfThePhoto() {
        int[] photo = new int[200 * 100];
        for (int i = 0; i < photo.length; i++) photo[i] = i % 200 < 100 ? 0xFFFF0000 : 0xFF0000FF;
        PreviewVeil veil = PreviewVeil.render(photo, 200, 100);
        int row = veil.height / 2 * veil.width;
        int left = veil.pixels[row], right = veil.pixels[row + veil.width - 1];
        assertTrue(red(left) > 250 && (left & 0xFF) < 5);
        assertTrue(red(right) < 5 && (right & 0xFF) > 250);
    }

    @Test
    public void detailSmallerThanTheBlurDisappears() {
        // Black and white squares of 1/32 of the photo: full contrast in, a flat grey out.
        int[] photo = new int[256 * 256];
        for (int i = 0; i < photo.length; i++) photo[i] = (i % 256 / 8 + i / 256 / 8) % 2 == 0 ? 0xFFFFFFFF : 0xFF000000;
        PreviewVeil veil = PreviewVeil.render(photo, 256, 256);
        assertTrue(contrast(veil, 4) <= 3);
        // At the very edge the average has fewer neighbours, so a faint trace is left.
        assertTrue(contrast(veil, 0) <= 20);
    }

    private static int contrast(PreviewVeil veil, int margin) {
        int min = 255, max = 0;
        for (int y = margin; y < veil.height - margin; y++) {
            for (int x = margin; x < veil.width - margin; x++) {
                int level = red(veil.pixels[y * veil.width + x]);
                min = Math.min(min, level);
                max = Math.max(max, level);
            }
        }
        return max - min;
    }

    @Test
    public void edgesBecomeGradientsWithoutSteps() {
        int[] photo = new int[256 * 256];
        for (int i = 0; i < photo.length; i++) photo[i] = i % 256 < 128 ? 0xFFFFFFFF : 0xFF000000;
        PreviewVeil veil = PreviewVeil.render(photo, 256, 256);
        int row = veil.height / 2 * veil.width;
        for (int x = 1; x < veil.width; x++) {
            assertTrue(Math.abs(red(veil.pixels[row + x]) - red(veil.pixels[row + x - 1])) < 48);
        }
    }

    @Test
    public void resultStaysSmallWhateverTheResolution() {
        for (int[] size : new int[][] { { 90, 160 }, { 720, 1280 }, { 1280, 720 }, { 40, 2000 }, { 3, 3 }, { 1, 1 } }) {
            PreviewVeil veil = PreviewVeil.render(fill(size[0] * size[1], 0xFF808080), size[0], size[1]);
            assertEquals(PreviewVeil.OUTPUT, Math.max(veil.width, veil.height));
            assertEquals(veil.width * veil.height, veil.pixels.length);
            assertEquals(0x80, red(veil.pixels[veil.pixels.length / 2]), 1);
        }
    }

    @Test
    public void unusableInputIsRefused() {
        assertNull(PreviewVeil.render(null, 1, 1));
        assertNull(PreviewVeil.render(new int[3], 2, 2));
        assertNull(PreviewVeil.render(new int[0], 0, 0));
    }
}
