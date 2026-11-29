#!/usr/bin/env python3
"""Exercise the production OneMate shader as GLSL in Mesa EGL.

Run from the repository root with numpy, Pillow and moderngl installed.
Set GLASS_BASELINE_REF to also compare both navigation passes against a Git ref.
The CPU Gaussian supplies the same input to all draws. Android's recording,
RenderEffect Gaussian and display pacing are tested separately on the phone.
"""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

import moderngl
import numpy as np
from PIL import Image, ImageDraw

from agsl_check import extract, to_glsl

LENS = "app/src/main/java/com/waenhancer/theme/KyantLens.java"
WIDTH, HEIGHT, MARGIN = 440, 240, 56
SIZE = WIDTH, HEIGHT


class PerimeterTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.ctx = moderngl.create_standalone_context(backend="egl")
        cls.program = cls.compile(extract(LENS, "SHADER"))
        cls.out = cls.ctx.simple_framebuffer(SIZE, components=4, dtype="f4")

    @classmethod
    def compile(cls, shader):
        frag = to_glsl(shader).replace("#version 310 es\nprecision highp float;", "#version 330")
        frag = frag.replace("texture(contentTex, c)", "texture(contentTex, c / vec2(textureSize(contentTex, 0)))")
        return cls.ctx.program(
            vertex_shader="""#version 330
                void main() {
                    gl_Position = vec4(vec2((gl_VertexID << 1) & 2, gl_VertexID & 2) * 2.0 - 1.0, 0, 1);
                }""",
            fragment_shader=frag,
        )

    def draw(self, image, size=(328, 112), radius=28, program=None, **overrides):
        program = self.program if program is None else program
        origin = (MARGIN, MARGIN)
        band = min(24 * 2.75, min(size) * .40, radius)
        uniforms = dict(
            uSize=size, uOrigin=origin, uRadius=radius, uRefractH=band,
            uRefractA=.55 * band, uDepth=0, uChroma=0, uTint=(0, 0, 0, .18),
            uStrokeW=3.44, uBloom=5.5, uHighlight=.32, uStrokeA=0,
            uContourGain=1.8, uAppChrome=1, uLight1=(-.5, -.5, .71), uLight1I=.8,
            uLight2=(.5, .5, .71), uLight2I=.4, uShadowR=0, uShadowA=0,
            uFullCover=0, uHue=(1, 1, 1, 0),
        )
        vao = self.ctx.vertex_array(program, [])
        tex = self.ctx.texture(SIZE, 4, image.astype("f4").tobytes(), dtype="f4")
        tex.repeat_x = tex.repeat_y = False
        tex.use()
        for key, value in (uniforms | overrides).items():
            if key in program:
                program[key].value = value
        self.out.use()
        vao.render(vertices=3)
        result = np.frombuffer(self.out.read(components=4, dtype="f4"), dtype="f4").reshape(HEIGHT, WIDTH, 4)
        vao.release()
        tex.release()
        return result

    @staticmethod
    def blurred_scene(shift=0, radius=13.5, text=True):
        source = Image.new("RGB", SIZE, "#202020")
        draw = ImageDraw.Draw(source)
        draw.rectangle((100 + shift, 35, 155 + shift, 83), fill="#fff4a0")
        draw.rectangle((225, 112, 275, 205), fill="#39457f")
        draw.line([(75, 80), (370, 144)], fill="#dce5f2", width=8)
        for y in range(90, 155, 18):
            draw.line([(65, y), (139, y)], fill="#768cac", width=4)
        for x in range(65, 144, 18):
            draw.line([(x, 90), (x, 150)], fill="#768cac", width=4)
        if text:
            for y in range(125, 190, 12):
                draw.text((154, y), "SYNTHETIC COMPOSER TEST 123456", fill="white")
        rgba = np.asarray(source.convert("RGBA"), dtype="f4") / 255
        if radius == 0:
            return rgba
        reach = round(3 * radius)
        kernel = np.exp(-0.5 * (np.arange(-reach, reach + 1) / radius) ** 2)
        kernel /= kernel.sum()
        for axis in (0, 1):
            rgba = np.apply_along_axis(
                lambda line: np.convolve(np.pad(line, reach, mode="edge"), kernel, mode="valid"),
                axis, rgba)
        return rgba

    def test_refraction_moves_pixels_and_preserves_core_and_silhouette(self):
        y, x = np.mgrid[:HEIGHT, :WIDTH]
        ramp = np.stack([x / WIDTH, y / HEIGHT, x * 0, x * 0 + 1], axis=-1)
        for size, radius in [((328, 112), 28), ((292, 78), 39), ((96, 48), 20), ((52, 52), 26)]:
            with self.subTest(size=size):
                material = dict(uContourGain=0, uHighlight=0, uTint=(0, 0, 0, 0))
                out = self.draw(ramp, size, radius, **material)
                flat = self.draw(ramp, size, radius, uRefractA=0, **material)
                mid_x, mid_y = MARGIN + size[0] // 2, MARGIN + size[1] // 2
                band = min(66, min(size) * .4, radius)
                shift = (out[MARGIN:MARGIN + int(band), mid_x, 1] - flat[MARGIN:MARGIN + int(band), mid_x, 1]) * HEIGHT
                self.assertGreater(shift[0], .49 * band)
                self.assertTrue(np.all(np.diff(shift + np.arange(len(shift))) > .16))
                np.testing.assert_allclose(out[mid_y, mid_x], flat[mid_y, mid_x], atol=1e-6)
                np.testing.assert_allclose(out[..., 3], flat[..., 3], atol=1e-6)
                # The diagonal through the rounded corner follows its radial normal.
                k = round(radius * (1 - 2 ** -.5)) + 2
                delta = out[MARGIN + k, MARGIN + k, :2] - flat[MARGIN + k, MARGIN + k, :2]
                np.testing.assert_allclose(delta * [WIDTH, HEIGHT], [delta[1] * HEIGHT] * 2, atol=.001)
                self.assertGreater(delta[0] * WIDTH, 2)

    def test_text_is_already_blurred_before_warp_even_at_lower_perimeter(self):
        blank = self.blurred_scene(text=False)
        text = self.blurred_scene()
        out = self.draw(text, uContourGain=0, uHighlight=0)
        ref = self.draw(blank, uContourGain=0, uHighlight=0)
        difference = (out - ref)[140:168, 170:320, :3]
        # Low-frequency glow from the letters may survive. Character-scale contrast may not.
        sharp = self.draw(self.blurred_scene(radius=0), uContourGain=0, uHighlight=0)
        sharp_blank = self.draw(self.blurred_scene(radius=0, text=False), uContourGain=0, uHighlight=0)
        sharp_difference = (sharp - sharp_blank)[140:168, 170:320, :3]
        for axis in (0, 1):
            self.assertLess(np.max(np.abs(np.diff(difference, n=2, axis=axis))), .003)
            self.assertGreater(np.max(np.abs(np.diff(sharp_difference, n=2, axis=axis))), .1)
        np.testing.assert_array_equal(out[140:168, 170:320, 3], 1)

    def test_light_tracks_the_outline_object_and_keeps_local_hue(self):
        def reflection(shift):
            scene = self.blurred_scene(shift)
            return (self.draw(scene) - self.draw(scene, uContourGain=0, uHighlight=0))[MARGIN, :, :3]

        start, end = reflection(0), reflection(130)
        self.assertGreater(np.mean(start[113:143, 0]), np.mean(end[113:143, 0]) + .03)
        self.assertGreater(np.mean(end[243:273, 0]), np.mean(start[243:273, 0]) + .03)
        self.assertLess(abs(np.mean(start[332:360, 0] - end[332:360, 0])), .009)
        previous = reflection(0)
        for x in range(1, 20):
            current = reflection(x)
            self.assertLess(np.max(np.abs(current - previous)), .025)
            previous = current

    def test_only_incident_colour_changes_rim_hue(self):
        gray = np.full((HEIGHT, WIDTH, 4), [.24, .24, .24, 1.], dtype="f4")
        warm = gray.copy()
        warm[:MARGIN + 3, 120:160, :3] = [1., .9, .43]
        weights = [.2126, .7152, .0722]
        gray[:MARGIN + 3, 120:160, :3] = np.dot([1., .9, .43], weights)
        warm_rim, gray_rim = (self.draw(data)[MARGIN, 140] for data in (warm, gray))
        self.assertGreater(warm_rim[0] - warm_rim[2], .005)
        self.assertLess(warm_rim[0] - warm_rim[2], .1)
        np.testing.assert_allclose(gray_rim[:3], gray_rim[0], atol=1e-6)

    def test_coverage_recovers_only_from_the_same_blurred_input(self):
        partial = np.zeros((HEIGHT, WIDTH, 4), dtype="f4")
        partial[: MARGIN + 8] = [.15, .30, .45, .60]
        out = self.draw(partial, uTint=(0, 0, 0, 0), uHighlight=0)
        np.testing.assert_allclose(out[MARGIN + 2, WIDTH // 2], [.15, .30, .45, .60], atol=.0001)
        np.testing.assert_allclose(out[MARGIN + 22, WIDTH // 2], 0, atol=.0001)

    def baseline_shader(self):
        baseline = os.environ.get("GLASS_BASELINE_REF")
        if not baseline:
            self.skipTest("set GLASS_BASELINE_REF for A/B shader comparison")
        data = subprocess.check_output(["git", "show", f"{baseline}:{LENS}"])
        with tempfile.TemporaryDirectory() as tmp:
            file = Path(tmp) / "KyantLens.java"
            file.write_bytes(data)
            return self.compile(extract(file, "SHADER"))

    def test_navigation_surfaces_are_pixel_identical(self):
        old = self.baseline_shader()
        for shift in [0, 50, 130]:
            for profile in [dict(uRefractH=48, uRefractA=42.9, uContourGain=1.6),
                            dict(uRefractH=26, uRefractA=36, uChroma=.5, uDepth=1, uStrokeA=.12,
                                 uTint=(0, 0, 0, .03), uShadowR=8, uShadowA=.15)]:
                scene = self.blurred_scene(shift, radius=4.5)
                settings = dict(uAppChrome=0, **profile)
                np.testing.assert_array_equal(self.draw(scene, program=old, **settings), self.draw(scene, **settings))
        old.release()

    def test_app_profiles_keep_the_body_and_correct_the_perimeter(self):
        old = self.baseline_shader()
        for name, size, radius, sigma, old_shift in [
                ("header", (328, 90), 34, 37.1, 62.7),
                ("composer", (328, 112), 56, 37.1, 62.7),
                ("search", (292, 78), 39, 37.1, 62.7),
                ("menu/card", (264, 148), 28, 37.1, 62.7),
                ("FAB", (112, 112), 56, 37.1, 62.7),
                ("scroll button", (84, 84), 42, 12.4, 42.9),
                ("message bubble", (230, 76), 33, 37.1, 22.0)]:
            with self.subTest(surface=name):
                scene = self.blurred_scene(radius=sigma)
                before = self.draw(scene, size, radius, program=old,
                                   uRefractH=min(66, size[1] / 2), uRefractA=old_shift,
                                   uAppChrome=0 if name == "scroll button" else 1)
                after = self.draw(scene, size, radius)
                mid_x, mid_y = MARGIN + size[0] // 2, MARGIN + size[1] // 2
                np.testing.assert_allclose(before[mid_y, mid_x], after[mid_y, mid_x], atol=1e-4)
                np.testing.assert_allclose(before[..., 3], after[..., 3], atol=1e-6)
                self.assertGreater(np.max(np.abs(before[MARGIN, :, :3] - after[MARGIN, :, :3])), .005)
        old.release()


if __name__ == "__main__":
    unittest.main()
