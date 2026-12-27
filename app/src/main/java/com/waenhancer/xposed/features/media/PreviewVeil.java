package com.waenhancer.xposed.features.media;

/**
 * Turns a photo into an out-of-focus version of itself, like frosted glass: its colours and
 * composition stay recognisable, its content does not. The blur is one wide Gaussian relative to
 * the photo's longer side, so what is hidden does not depend on the resolution.
 */
final class PreviewVeil {
    /** Blur radius (standard deviation) as a share of the longer side. */
    static final float SIGMA = 0.075f;
    /** Longer side of the result. The blur leaves nothing finer, so scaling it up stays smooth. */
    static final int OUTPUT = 96;
    /** Longer side of the averaged source, well below the blur radius. */
    private static final int SAMPLE = 32;
    /** Averaging greys the colours; this brings them back to what the photo looks like. */
    private static final float SATURATION = 1.25f;
    /** Slight darkening: reads as covered, and keeps the white footer legible. */
    static final float SHADE = 0.8f;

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
        float longer = Math.max(width, height);
        int columns = scaled(width, longer, Math.min(SAMPLE, longer));
        int rows = scaled(height, longer, Math.min(SAMPLE, longer));
        int outWidth = scaled(width, longer, OUTPUT), outHeight = scaled(height, longer, OUTPUT);
        float[] grid = averages(source, width, height, columns, rows);
        float[] across = weights(outWidth, columns, SIGMA * longer / width);
        float[] down = weights(outHeight, rows, SIGMA * longer / height);

        float[] lines = new float[rows * outWidth * 3];
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < outWidth; x++) {
                for (int i = 0; i < columns; i++) {
                    float weight = across[x * columns + i];
                    for (int c = 0; c < 3; c++) {
                        lines[(y * outWidth + x) * 3 + c] += weight * grid[(y * columns + i) * 3 + c];
                    }
                }
            }
        }
        int[] out = new int[outWidth * outHeight];
        float[] pixel = new float[3];
        for (int y = 0; y < outHeight; y++) {
            for (int x = 0; x < outWidth; x++) {
                java.util.Arrays.fill(pixel, 0f);
                for (int i = 0; i < rows; i++) {
                    float weight = down[y * rows + i];
                    for (int c = 0; c < 3; c++) pixel[c] += weight * lines[(i * outWidth + x) * 3 + c];
                }
                out[y * outWidth + x] = encode(pixel, dither(x, y));
            }
        }
        return new PreviewVeil(out, outWidth, outHeight);
    }

    private static int scaled(int side, float longer, float target) {
        return Math.max(1, Math.round(side / longer * target));
    }

    /** Normalised Gaussian weights of every source cell for every output position. */
    private static float[] weights(int outputs, int cells, float sigma) {
        float[] result = new float[outputs * cells];
        for (int o = 0; o < outputs; o++) {
            float total = 0f;
            for (int i = 0; i < cells; i++) {
                float distance = ((o + 0.5f) / outputs - (i + 0.5f) / cells) / sigma;
                total += result[o * cells + i] = (float) Math.exp(-0.5f * distance * distance);
            }
            for (int i = 0; i < cells; i++) result[o * cells + i] /= total;
        }
        return result;
    }

    /** Mean of each cell in linear light, so bright and dark areas mix as they would out of focus. */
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

    /** Below one colour step: breaks up the bands a slow 8-bit gradient would show. */
    private static float dither(int x, int y) {
        float value = 52.9829189f * ((0.06711056f * x + 0.00583715f * y) % 1f);
        return value % 1f - 0.5f;
    }

    private static int encode(float[] linear, float dither) {
        float r = gamma(linear[0]), g = gamma(linear[1]), b = gamma(linear[2]);
        float luma = 0.299f * r + 0.587f * g + 0.114f * b;
        return 0xFF << 24 | level(r, luma, dither) << 16 | level(g, luma, dither) << 8 | level(b, luma, dither);
    }

    private static float gamma(float linear) {
        return (float) Math.pow(linear, 1 / 2.2d) * 255f;
    }

    private static int level(float value, float luma, float dither) {
        return Math.max(0, Math.min(255, Math.round((luma + (value - luma) * SATURATION) * SHADE + dither * 0.9f)));
    }
}
