package com.waenhancer.xposed.features.media;

/**
 * Turns a photo into a soft mosaic of its own colours: the composition stays recognisable as that
 * photo, its content does not. Every output pixel derives only from {@link #CELLS} averages along
 * the longer side, so no detail of the source survives in the result.
 */
final class PreviewVeil {
    /** Blocks along the longer side. At 14 and above faces and bodies start to be readable. */
    static final int CELLS = 10;
    /** Output pixels per block; the view scales this up, which softens the block edges. */
    static final int CELL_PX = 12;
    /** Share of the hard mosaic; the rest is a smooth gradient between block centres. */
    private static final float MOSAIC = 0.45f;

    final int[] pixels;
    final int width;
    final int height;

    private PreviewVeil(int[] pixels, int width, int height) {
        this.pixels = pixels;
        this.width = width;
        this.height = height;
    }

    /** @return the veiled image, or {@code null} for unusable input */
    static PreviewVeil render(int[] source, int width, int height) {
        if (source == null || width <= 0 || height <= 0 || source.length < (long) width * height) return null;
        float cell = Math.max(width, height) / (float) CELLS;
        int columns = Math.min(width, Math.max(1, Math.round(width / cell)));
        int rows = Math.min(height, Math.max(1, Math.round(height / cell)));
        float[] grid = averages(source, width, height, columns, rows);

        int outWidth = columns * CELL_PX, outHeight = rows * CELL_PX;
        int[] out = new int[outWidth * outHeight];
        for (int y = 0; y < outHeight; y++) {
            float gy = clamp((y + 0.5f) / CELL_PX - 0.5f, rows - 1);
            int y0 = (int) gy, y1 = Math.min(rows - 1, y0 + 1);
            for (int x = 0; x < outWidth; x++) {
                float gx = clamp((x + 0.5f) / CELL_PX - 0.5f, columns - 1);
                int x0 = (int) gx, x1 = Math.min(columns - 1, x0 + 1);
                float fx = gx - x0, fy = gy - y0;
                int own = (y / CELL_PX * columns + x / CELL_PX) * 3;
                int color = 0xFF;
                for (int c = 0; c < 3; c++) {
                    float top = mix(grid[(y0 * columns + x0) * 3 + c], grid[(y0 * columns + x1) * 3 + c], fx);
                    float bottom = mix(grid[(y1 * columns + x0) * 3 + c], grid[(y1 * columns + x1) * 3 + c], fx);
                    color = color << 8 | encode(mix(mix(top, bottom, fy), grid[own + c], MOSAIC));
                }
                out[y * outWidth + x] = color;
            }
        }
        return new PreviewVeil(out, outWidth, outHeight);
    }

    /** Mean of each block in linear light, so bright and dark areas mix as they would out of focus. */
    private static float[] averages(int[] source, int width, int height, int columns, int rows) {
        float[] linear = new float[256];
        for (int i = 0; i < 256; i++) linear[i] = (float) Math.pow(i / 255d, 2.2d);
        float[] sum = new float[columns * rows * 3];
        int[] count = new int[columns * rows];
        for (int y = 0; y < height; y++) {
            int row = (int) ((long) y * rows / height) * columns;
            for (int x = 0; x < width; x++) {
                int index = row + (int) ((long) x * columns / width);
                int color = source[y * width + x];
                sum[index * 3] += linear[color >> 16 & 0xFF];
                sum[index * 3 + 1] += linear[color >> 8 & 0xFF];
                sum[index * 3 + 2] += linear[color & 0xFF];
                count[index]++;
            }
        }
        for (int i = 0; i < sum.length; i++) sum[i] /= Math.max(1, count[i / 3]);
        return sum;
    }

    private static float clamp(float value, int max) {
        return Math.max(0f, Math.min(max, value));
    }

    private static float mix(float a, float b, float share) {
        return a + (b - a) * share;
    }

    private static int encode(float linear) {
        return Math.max(0, Math.min(255, (int) Math.round(Math.pow(linear, 1 / 2.2d) * 255d)));
    }
}
