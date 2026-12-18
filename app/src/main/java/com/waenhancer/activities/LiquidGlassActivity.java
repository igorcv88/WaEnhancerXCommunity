package com.waenhancer.activities;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.waenhancer.BuildConfig;
import com.waenhancer.config.LiquidGlassOptics;
import com.waenhancer.config.LiquidGlassSettings;
import com.waenhancer.theme.GlassOptics;
import com.waenhancer.theme.LensModel;

/**
 * Where the Liquid Glass theme is switched on, surface by surface.
 *
 * <p>Existing controls keep their settings. App-wide adapters are separately opt-in and marked
 * experimental until their discovery, rendering and performance have been checked on a device.</p>
 *
 * <p>Built in code rather than as a preference screen, following
 * {@link BottomBarCustomizationActivity}: these rows are not all plain booleans. The floating bar's
 * row is a view onto its style picker rather than a preference of its own, and that is a behaviour
 * a {@code MaterialSwitchPreference} cannot express.</p>
 */
public class LiquidGlassActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private LinearLayout controls;
    private com.waenhancer.theme.GlassOpticsLabView opticsLab;
    private MaterialButton diagnosticMode;
    private String pendingOpticsFile;
    private static final int EXPORT_OPTICS_PNG = 903;
    /** Optics rows, enabled and disabled as their dependencies change. */
    private final java.util.Map<String, MaterialSwitch> opticsSwitches = new java.util.HashMap<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        if (!prefs.contains(LiquidGlassSettings.Surface.CONVERSATION_HEADER.key)) {
            prefs.edit().putBoolean(LiquidGlassSettings.Surface.CONVERSATION_HEADER.key,
                    LiquidGlassSettings.isEnabled(prefs, LiquidGlassSettings.Surface.TOOLBARS)).apply();
        }
        if (savedInstanceState != null) pendingOpticsFile = savedInstanceState.getString("optics_export");
        setContentView(buildContent());
    }

    private ScrollView buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("Liquid Glass");
        toolbar.setNavigationIcon(android.R.drawable.ic_media_previous);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(dp(20), dp(4), dp(20), dp(40));

        addCaption("Choose where to apply Liquid Glass. New surfaces are experimental and off by "
                + "default. The effect is more visible over a detailed wallpaper. Your existing "
                + "navigation bar and scroll button settings are kept.");

        addSection("Material");
        addSwitchRow("OneMate material",
                "The glass from OneMate (Kyant0 Liquid Glass): original backdrop colours, 10dp blur on the floating bar and 30dp on app surfaces, "
                        + "a lens only at the edges, an 18% neutral wash and soft directional edge reflections. On "
                        + "the bottom bar the selected tab becomes a bubble that rises when pressed "
                        + "and can be dragged between tabs. The opacity slider moves the tint around "
                        + "18% (Liquid's recommended opacity gives exactly 18%). Turn off to use the "
                        + "classic renderer and the optical corrections below.",
                LiquidGlassOptics.isOneMate(prefs),
                checked -> {
                    prefs.edit().putString(LiquidGlassOptics.RENDERER, checked
                            ? LiquidGlassOptics.RENDERER_ONEMATE
                            : LiquidGlassOptics.RENDERER_CLASSIC).apply();
                });
        addRimIntensityRow();
        addMaterialLayersSection();

        addSection("Home");
        addBarRow();
        addSurfaceRow("Main header",
                "The WhatsApp home header and toolbars on other pages. Independent of the contact header inside chats.",
                LiquidGlassSettings.Surface.TOOLBARS.key);

        addSection("Conversation");
        addSwitchRow("Contact header in conversations",
                "Keeps the existing floating contact-name capsule, with messages passing behind it while scrolling.",
                LiquidGlassSettings.isEnabled(prefs, LiquidGlassSettings.Surface.CONVERSATION_HEADER),
                checked -> prefs.edit().putBoolean(
                        LiquidGlassSettings.Surface.CONVERSATION_HEADER.key, checked).apply());
        addSurfaceRow("Scroll-to-bottom button",
                "The round button that floats over the messages. Bubbles and wallpaper move behind "
                        + "it as you scroll, which is what the material is made of.",
                LiquidGlassSettings.SCROLL_BUTTON);
        addBubbleScopeRow();
        addBubbleColourAmountRow();

        addSection("Across WhatsApp");
        for (LiquidGlassSettings.Surface surface : LiquidGlassSettings.Surface.values()) {
            if (surface == LiquidGlassSettings.Surface.TOOLBARS
                    || surface == LiquidGlassSettings.Surface.CONVERSATION_HEADER
                    || surface == LiquidGlassSettings.Surface.BUBBLES) continue;
            addSurfaceRow(surface.title, surfaceSummary(surface), surface.key);
        }

        addCaption("New surface switches take effect when you return to WhatsApp. If a surface "
                + "is missing in your WhatsApp version, it is left unchanged. On Android 13+ every surface "
                + "is live glass that refracts what is behind it; in a chat, messages scroll behind the "
                + "header and the message input. Battery Saver does not disable live optics. "
                + "If a live recording is unavailable, the glass layer stays transparent until it recovers; "
                + "there is no static tinted replacement.");

        addOpticsSection();

        root.addView(controls, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private String surfaceSummary(LiquidGlassSettings.Surface surface) {
        return switch (surface) {
            case TOOLBARS -> "Main WhatsApp header and selection toolbars.";
            case CONVERSATION_HEADER -> "Contact header, with messages scrolling behind the glass.";
            case SEARCH -> "Search capsules and conversation filter controls.";
            case FAB -> "New chat, new broadcast and other named floating buttons.";
            case COMPOSER -> "The message input as live glass, with messages scrolling behind it. The keyboard stays native.";
            case QUOTES -> "Reply previews, quoted message frames and voice-note drafts.";
            case BUBBLES -> "Keeps native shape and padding; the tint follows the custom left/right bubble colours.";
            case CARDS -> "Named information and action cards. Lists keep their native scrolling and row layout.";
            case PANELS -> "Native popup menus, dialogs and sheets. Buttons and dismissal gestures stay native.";
        };
    }

    private void addRimIntensityRow() {
        TextView label = new TextView(this);
        label.setTextSize(14);
        Slider slider = new Slider(this);
        slider.setValueFrom(0f);
        slider.setValueTo(200f);
        slider.setStepSize(5f);
        float start = LiquidGlassSettings.rimIntensity(prefs) * 100f;
        slider.setValue(Math.round(start / 5f) * 5f);
        label.setText("Live edge light: " + Math.round(slider.getValue()) + "%");
        slider.addOnChangeListener((bar, value, fromUser) ->
                label.setText("Live edge light: " + Math.round(value) + "%"));
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@androidx.annotation.NonNull Slider bar) { }
            @Override public void onStopTrackingTouch(@androidx.annotation.NonNull Slider bar) {
                prefs.edit().putFloat(LiquidGlassSettings.RIM_INTENSITY, bar.getValue() / 100f).apply();
                notifyChanged();
            }
        });
        controls.addView(label);
        controls.addView(slider);
        addCaption("OneMate surfaces, including the floating bar, composer, headers, replies and "
                + "message bubbles. The rim responds locally to bright content moving behind it; "
                + "0% removes the edge light without disabling blur or refraction.");
    }

    /**
     * The floating bar's row, which is its style picker rather than a switch of its own.
     *
     * <p>The bar had a glass style before the theme existed, and it is the same piece of state. A
     * separate boolean here would let this page claim the bar is glass while the bar editor says
     * Frost, so the row reads and writes the style directly. Turning it off restores whichever
     * style was in use before, rather than picking a default and discarding the user's choice.</p>
     */
    private void addBarRow() {
        addSwitchRow("Floating bottom bar",
                "Linked to Floating Bottom Bar settings, Glass style. Turning this on selects the "
                        + "Liquid style there; turning it off puts back the previous one.",
                LiquidGlassSettings.isBarLiquid(prefs),
                checked -> LiquidGlassSettings.setBarLiquid(prefs, checked));
    }

    private void addBubbleColourAmountRow() {
        TextView label = new TextView(this);
        label.setTextSize(14);
        Slider slider = new Slider(this);
        slider.setValueFrom(0f);
        slider.setValueTo(100f);
        slider.setStepSize(5f);
        float start = LiquidGlassSettings.bubbleColourAmount(prefs) * 100f;
        slider.setValue(Math.max(0f, Math.min(100f, Math.round(start / 5f) * 5f)));
        label.setText("Bubble colour amount: " + Math.round(slider.getValue()) + "%");
        slider.addOnChangeListener((bar, value, fromUser) ->
                label.setText("Bubble colour amount: " + Math.round(value) + "%"));
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@androidx.annotation.NonNull Slider bar) { }
            @Override public void onStopTrackingTouch(@androidx.annotation.NonNull Slider bar) {
                prefs.edit().putFloat(LiquidGlassSettings.BUBBLE_COLOUR_AMOUNT, bar.getValue() / 100f).apply();
                notifyChanged();
            }
        });
        controls.addView(label);
        controls.addView(slider);
        addCaption("Only with Change Bubble Colors set. Tints the glass like coloured glass: what "
                + "shows through is filtered by your bubble colour. Opacity stays that of the rest "
                + "of the glass; 0% shows the plain glass. Neutral greys and black filter nothing.");
    }

    private void addBubbleScopeRow() {
        MaterialButton scope = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        Runnable refresh = () -> scope.setText("Message bubble glass: "
                + LiquidGlassSettings.bubbleScope(prefs).title);
        refresh.run();
        scope.setOnClickListener(v -> {
            LiquidGlassSettings.BubbleScope[] options = LiquidGlassSettings.BubbleScope.values();
            String[] labels = new String[options.length];
            for (int i = 0; i < options.length; i++) labels[i] = options[i].title;
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Liquid Glass on message bubbles")
                    .setSingleChoiceItems(labels, LiquidGlassSettings.bubbleScope(prefs).ordinal(),
                            (dialog, which) -> {
                                LiquidGlassSettings.setBubbleScope(prefs, options[which]);
                                refresh.run();
                                notifyChanged();
                                dialog.dismiss();
                            })
                    .setNegativeButton(android.R.string.cancel, null).show();
        });
        controls.addView(scope);
        addCaption("Off, my messages, received messages or both. Uses the message input's glass "
                + "material and the colours under Customization > Change Bubble Colors when set. "
                + "Text colour follows the resulting bubble tint. Default colours keep the neutral glass material.");
    }

    /**
     * The experimental optical corrections, for a side-by-side comparison on a device. The master
     * switch off is the original renderer; each group can then be switched off on its own.
     * Dependencies are shown by disabling rows; {@link GlassOptics#resolve} enforces them anyway.
     */
    private void addOpticsSection() {
        addSection("Optical corrections (experimental)");
        addCaption("Classic renderer only: these have no effect while OneMate material is on. "
                + "Compare the corrected renderer with the original one. Changes apply when you "
                + "return to WhatsApp; no restart is needed. Off by default: nothing changes until "
                + "you turn this on, and your style, opacity and surface settings are not changed.");

        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton all = new MaterialButton(this);
        all.setText("All improvements");
        all.setOnClickListener(v -> {
            LiquidGlassOptics.applyAllImprovements(prefs);
            refreshOpticsRows();
            notifyChanged();
        });
        MaterialButton original = new MaterialButton(this,
                null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        original.setText("Original");
        original.setOnClickListener(v -> {
            LiquidGlassOptics.applyOriginal(prefs);
            refreshOpticsRows();
            notifyChanged();
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half.setMarginEnd(dp(8));
        presets.addView(all, half);
        presets.addView(original, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        controls.addView(presets);

        addOpticsRow(LiquidGlassOptics.MASTER, false, "Corrected renderer",
                "Master switch. Off is the original renderer. On always includes stable refraction: "
                        + "a bounded warp with no fold at the rounded ends, corners or selected tab, "
                        + "1:1 capture and exact placement.");
        addOpticsRow(LiquidGlassOptics.FILTERING, true, "1. Optical blur",
                "Platform blur and selectable rim reconstruction. The requested blur radius is "
                        + "calibrated by the PNG lab; it is not a measured Gaussian sigma.");
        addOpticsRow(LiquidGlassOptics.ADAPTIVE, true, "2. Adaptive contrast",
                "Darkens or lightens the glass only where the content behind would make icons and "
                        + "text hard to read, and tints toward the backdrop. Needs Optical blur.");
        addOpticsRow(LiquidGlassOptics.COLOR, true, "3. Colour and highlights",
                "Linear-light colour, saturation 1.10 instead of 1.55, at most 1.5px colour fringe, "
                        + "quieter rim light.");
        addOpticsRow(LiquidGlassOptics.TEMPORAL, true, "4. Capture timing and budget",
                "Captures only when the screen redraws, keeps the selected tab across colour changes, "
                        + "and counts every live surface in one budget.");
        addOpticsRow(LiquidGlassOptics.CLEAR, false, "Clear profile (iOS-inspired)",
                "More transparent glass on the app surfaces, with contrast protection doing the work "
                        + "of the tint. Needs Adaptive contrast. The bottom bar keeps its own style.");

        MaterialButton profile = new MaterialButton(this);
        profile.setText("Optical profile: " + prefs.getString(LiquidGlassOptics.PROFILE, "baseline"));
        profile.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Optical A/B profile")
                .setItems(new String[]{"Baseline: original V2", "Balanced: rim transfer only",
                        "Strong: rim transfer only", "Reconstruction: filtered detail, footprint and volume"},
                        (dialog, which) -> {
                            GlassOptics.Profile next = GlassOptics.Profile.values()[which];
                            prefs.edit().putString(LiquidGlassOptics.PROFILE, next.key()).apply();
                            profile.setText("Optical profile: " + next.key());
                            refreshOpticsLab(); notifyChanged();
                        }).show());
        controls.addView(profile);
        MaterialButton candidate = new MaterialButton(this);
        candidate.setText("Apply reconstruction candidate (Clear off)");
        candidate.setOnClickListener(v -> {
            LiquidGlassOptics.applyReconstruction(prefs);
            profile.setText("Optical profile: reconstruct");
            refreshOpticsRows(); refreshOpticsLab(); notifyChanged();
        });
        controls.addView(candidate);
        addCaption("Profiles apply to app surfaces when Optical blur is on. Baseline reproduces V2. "
                + "Reconstruction is a candidate for device calibration. The floating bar retains "
                + "its established finish. Keep Search off when reproducing the reported scenes.");

        addSection("Developer diagnostics");
        addCaption("Shader views for checking the corrected renderer. Only active with the "
                + "Corrected renderer on.");
        MaterialButton debug = new MaterialButton(this,
                null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        diagnosticMode = debug;
        GlassOptics.Debug[] views = GlassOptics.Debug.values();
        debug.setText("View: " + debugLabel(GlassOptics.Debug.from(
                prefs.getString(LiquidGlassOptics.DEBUG, null))));
        debug.setOnClickListener(v -> {
            GlassOptics.Debug current = GlassOptics.Debug.from(prefs.getString(LiquidGlassOptics.DEBUG, null));
            GlassOptics.Debug next = views[(current.ordinal() + 1) % views.length];
            prefs.edit().putString(LiquidGlassOptics.DEBUG, next.key()).apply();
            debug.setText("View: " + debugLabel(next));
            refreshOpticsLab();
            notifyChanged();
        });
        controls.addView(debug);

        addCaption("Synthetic GPU lab: native-pixel 1/2/4/8 bars, diagonal, step edge and colour fields. "
                + "The lab always uses the corrected renderer. Choose RAW, SHARP or SOFT to export "
                + "an isolated graphical stage; final modes include material finishing.");
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            opticsLab = new com.waenhancer.theme.GlassOpticsLabView(this);
            controls.addView(opticsLab, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(96)));
            refreshOpticsLab();
            MaterialButton export = new MaterialButton(this);
            export.setText("Export synthetic GPU PNG");
            export.setOnClickListener(v -> opticsLab.copyGpuPng(this, (bitmap, error) -> {
                if (isFinishing() || isDestroyed()) { if (bitmap != null) bitmap.recycle(); return; }
                if (error != null) {
                    android.widget.Toast.makeText(this, error, android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                export.setEnabled(false);
                new Thread(() -> {
                    java.io.File cached = null;
                    try {
                        cached = java.io.File.createTempFile("glass-optics-", ".png", getCacheDir());
                        try (java.io.OutputStream out = new java.io.FileOutputStream(cached)) {
                            if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))
                                throw new java.io.IOException("PNG write failed");
                        }
                        java.io.File ready = cached;
                        runOnUiThread(() -> {
                            export.setEnabled(true);
                            if (isFinishing() || isDestroyed()) { ready.delete(); return; }
                            if (pendingOpticsFile != null) new java.io.File(pendingOpticsFile).delete();
                            pendingOpticsFile = ready.getAbsolutePath();
                            android.content.Intent save = new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
                            save.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                            save.setType("image/png");
                            save.putExtra(android.content.Intent.EXTRA_TITLE, "glass_"
                                    + prefs.getString(LiquidGlassOptics.PROFILE,"baseline") + "_"
                                    + prefs.getString(LiquidGlassOptics.DEBUG,"none") + ".png");
                            startActivityForResult(save, EXPORT_OPTICS_PNG);
                        });
                    } catch (java.io.IOException | RuntimeException e) {
                        if (cached != null) cached.delete();
                        runOnUiThread(() -> {
                            export.setEnabled(true);
                            android.widget.Toast.makeText(this,"PNG capture could not be saved",android.widget.Toast.LENGTH_LONG).show();
                        });
                    } finally { bitmap.recycle(); }
                }, "glass-png-capture").start();
            }));
            controls.addView(export);
            MaterialButton metadata = new MaterialButton(this);
            metadata.setText("Copy lab parameters");
            metadata.setOnClickListener(v -> {
                android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                        getSystemService(CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Glass lab", opticsLab.metadata()));
            });
            controls.addView(metadata);
        }

        TextView amount = new TextView(this);
        amount.setTextSize(13);
        Slider displacement = new Slider(this);
        displacement.setValueFrom(LensModel.MIN_DISPLACEMENT);
        displacement.setValueTo(LensModel.MAX_EFFECTIVE);
        displacement.setStepSize(0.01f);
        float stored = prefs.getFloat(LiquidGlassOptics.DISPLACEMENT, LensModel.DEFAULT_DISPLACEMENT);
        float value = Math.round(Math.max(LensModel.MIN_DISPLACEMENT,
                Math.min(LensModel.MAX_EFFECTIVE, stored)) * 100f) / 100f;
        displacement.setValue(value);
        amount.setText(displacementLabel(value));
        displacement.addOnChangeListener((slider, v, fromUser) -> amount.setText(displacementLabel(v)));
        displacement.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@androidx.annotation.NonNull Slider slider) { }
            @Override public void onStopTrackingTouch(@androidx.annotation.NonNull Slider slider) {
                prefs.edit().putFloat(LiquidGlassOptics.DISPLACEMENT, slider.getValue()).apply();
                refreshOpticsLab();
                notifyChanged();
            }
        });
        amount.setPadding(0, dp(10), 0, 0);
        controls.addView(amount);
        controls.addView(displacement);
        refreshOpticsRows();
    }

    private static String displacementLabel(float value) {
        return String.format(java.util.Locale.ROOT,
                "Refraction amount: %.2f of the rim width (default %.2f, hard cap %.2f)",
                value, LensModel.DEFAULT_DISPLACEMENT, LensModel.MAX_EFFECTIVE);
    }

    private static String debugLabel(GlassOptics.Debug debug) {
        return switch (debug) {
            case NONE -> "material (off)";
            case RAW_INPUT -> "raw backdrop";
            case DISPLACEMENT -> "displacement field";
            case JACOBIAN -> "warp stability (green ok, yellow weak, red fold)";
            case GRID -> "synthetic grid";
            case PROTECTION -> "contrast protection (red) / blur share (green)";
            case LEGACY_WARP -> "original warp (diagnostic only: folds and duplicates at the edges)";
            case SHARP_ONLY -> "refracted raw input (no material)";
            case SOFT_ONLY -> "refracted platform blur (no material)";
            case BETA_HEATMAP -> "soft share (red) / residual detail (green)";
            case FOOTPRINT -> "sigma min (red), sigma max / 2 (green), displacement / cap (blue)";
            case COVERAGE -> "shape coverage";
            case FINAL_NO_LIGHT -> "final material without lighting";
            case TIME_GENERATION -> "capture generation / age / rebuilds (app panes)";
        };
    }

    private void refreshOpticsLab() {
        if (opticsLab == null) return;
        GlassOptics lab = GlassOptics.resolve(true,
                prefs.getBoolean(LiquidGlassOptics.FILTERING,true),
                prefs.getBoolean(LiquidGlassOptics.ADAPTIVE,true),
                prefs.getBoolean(LiquidGlassOptics.COLOR,true),
                prefs.getBoolean(LiquidGlassOptics.TEMPORAL,true),
                prefs.getBoolean(LiquidGlassOptics.CLEAR,false),
                GlassOptics.Debug.from(prefs.getString(LiquidGlassOptics.DEBUG,null)),
                prefs.getFloat(LiquidGlassOptics.DISPLACEMENT,LensModel.DEFAULT_DISPLACEMENT))
                .withProfile(GlassOptics.Profile.from(prefs.getString(LiquidGlassOptics.PROFILE,null)));
        opticsLab.configure(lab);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode != EXPORT_OPTICS_PNG) return;
        String path = pendingOpticsFile;
        pendingOpticsFile = null;
        if (path == null || !new java.io.File(path).isFile()) {
            android.widget.Toast.makeText(this,"Export frame expired; capture a new PNG",android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        java.io.File cached = new java.io.File(path);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) { cached.delete(); return; }
        android.net.Uri destination = data.getData();
        new Thread(() -> {
            String message;
            try (java.io.InputStream in = new java.io.FileInputStream(cached);
                 java.io.OutputStream out = getContentResolver().openOutputStream(destination)) {
                if (out == null) throw new java.io.IOException("PNG write failed");
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer,0,count);
                message = "Synthetic GPU PNG saved";
            } catch (java.io.IOException | RuntimeException e) { message = "PNG export failed"; }
            finally { cached.delete(); }
            String result = message;
            runOnUiThread(() -> android.widget.Toast.makeText(this,result,android.widget.Toast.LENGTH_LONG).show());
        },"glass-png-export").start();
    }

    @Override protected void onSaveInstanceState(android.os.Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("optics_export", pendingOpticsFile);
    }

    @Override protected void onDestroy() {
        if (isFinishing() && pendingOpticsFile != null) new java.io.File(pendingOpticsFile).delete();
        super.onDestroy();
    }

    private void addOpticsRow(String key, boolean defaultValue, String title, String summary) {
        MaterialSwitch control = addSwitchRow(title, summary, prefs.getBoolean(key, defaultValue),
                checked -> {
                    prefs.edit().putBoolean(key, checked).apply();
                    refreshOpticsRows();
                });
        opticsSwitches.put(key, control);
    }

    /** Mirrors {@link GlassOptics#resolve}'s dependencies in the rows' enabled state. */
    private void refreshOpticsRows() {
        refreshOpticsLab();
        if (diagnosticMode != null) diagnosticMode.setText("View: " + debugLabel(
                GlassOptics.Debug.from(prefs.getString(LiquidGlassOptics.DEBUG,null))));
        boolean master = prefs.getBoolean(LiquidGlassOptics.MASTER, false);
        boolean filtering = prefs.getBoolean(LiquidGlassOptics.FILTERING, true);
        boolean adaptive = prefs.getBoolean(LiquidGlassOptics.ADAPTIVE, true);
        for (java.util.Map.Entry<String, MaterialSwitch> entry : opticsSwitches.entrySet()) {
            String key = entry.getKey();
            MaterialSwitch control = entry.getValue();
            boolean defaultValue = !LiquidGlassOptics.MASTER.equals(key) && !LiquidGlassOptics.CLEAR.equals(key);
            boolean checked = prefs.getBoolean(key, defaultValue);
            if (control.isChecked() != checked) control.setChecked(checked);
            boolean enabled = LiquidGlassOptics.MASTER.equals(key) || master;
            if (LiquidGlassOptics.ADAPTIVE.equals(key)) enabled &= filtering;
            if (LiquidGlassOptics.CLEAR.equals(key)) enabled &= filtering && adaptive;
            control.setEnabled(enabled);
        }
    }

    // ── Material layers (OneMate) ─────────────────────────────────────────────────

    private MaterialButton restoreProfile;
    private MaterialSwitch segmentedSwitch;

    /**
     * Global and per-surface OneMate material. A surface's value is Custom when it has its own
     * override, otherwise Inherited from the global layer, then from the calibrated baseline.
     * Nothing is written until a slider is released, so the current look is the default.
     */
    private void addMaterialLayersSection() {
        addSection("Material per surface");
        addCaption("OneMate only. Each surface inherits the global material unless it has its own "
                + "value. Blur does not apply to message bubbles: they share one wallpaper texture "
                + "blurred once for the whole chat. Top wash applies to the chat header only.");

        MaterialButton clear = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        clear.setText("Apply Clear / iOS-inspired header and composer");
        clear.setOnClickListener(v -> {
            com.waenhancer.config.LiquidGlassMaterials.applyClearProfile(prefs);
            refreshMaterialControls();
            notifyChanged();
        });
        controls.addView(clear);
        restoreProfile = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        restoreProfile.setText("Restore material before the profile");
        restoreProfile.setOnClickListener(v -> {
            com.waenhancer.config.LiquidGlassMaterials.restorePrevious(prefs);
            refreshMaterialControls();
            notifyChanged();
        });
        controls.addView(restoreProfile);
        addCaption("Clear: 20dp blur, 5% tint, no top wash, a 10dp edge band at 40%, 15% core "
                + "refraction, a thinner and quieter rim and no dispersion, plus the segmented "
                + "layout. Only the chat header and composer change; restore puts back exactly the "
                + "values you had before, for a side-by-side comparison.");

        segmentedSwitch = addSwitchRow("Segmented chat header and composer (experimental)",
                "Back as a circle, the contact as a capsule and the actions as their own capsule; "
                        + "in the composer, attach and camera as circles beside the text capsule. "
                        + "Business headers, search, recording and replies keep the single capsule.",
                com.waenhancer.config.LiquidGlassMaterials.segmented(prefs),
                checked -> prefs.edit().putBoolean(
                        com.waenhancer.config.LiquidGlassMaterials.SEGMENTED, checked).apply());

        MaterialButton global = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        global.setText("Global material");
        global.setOnClickListener(v -> showMaterialEditor(null));
        controls.addView(global);
        for (com.waenhancer.theme.GlassRole role : com.waenhancer.theme.GlassRole.values()) {
            MaterialButton button = new MaterialButton(this, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            button.setText(role.title);
            button.setOnClickListener(v -> showMaterialEditor(role));
            controls.addView(button);
        }
        refreshMaterialControls();
    }

    private void refreshMaterialControls() {
        if (restoreProfile != null)
            restoreProfile.setEnabled(com.waenhancer.config.LiquidGlassMaterials.hasPrevious(prefs));
        if (segmentedSwitch != null) {
            boolean on = com.waenhancer.config.LiquidGlassMaterials.segmented(prefs);
            if (segmentedSwitch.isChecked() != on) {
                // Reflect the profile's change without writing it again.
                segmentedSwitch.setOnCheckedChangeListener(null);
                segmentedSwitch.setChecked(on);
                segmentedSwitch.setOnCheckedChangeListener((button, isChecked) -> {
                    prefs.edit().putBoolean(com.waenhancer.config.LiquidGlassMaterials.SEGMENTED, isChecked).apply();
                    notifyChanged();
                });
            }
        }
    }

    /** Sliders for one layer: null is the global layer. */
    private void showMaterialEditor(@Nullable com.waenhancer.theme.GlassRole role) {
        String layer = role == null ? com.waenhancer.config.LiquidGlassMaterials.GLOBAL : role.key;
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(8), dp(20), dp(8));
        java.util.List<Runnable> refreshers = new java.util.ArrayList<>();
        for (com.waenhancer.theme.GlassMaterial.Param param : com.waenhancer.theme.GlassMaterial.Param.values()) {
            if (role != null && !role.supports(param)) continue;
            if (role == null && param == com.waenhancer.theme.GlassMaterial.Param.TOP_WASH) {
                // Header-only: shown under the chat header, not as a global value.
                continue;
            }
            addMaterialRow(list, role, layer, param, refreshers);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        new android.app.AlertDialog.Builder(this)
                .setTitle(role == null ? "Global material" : role.title)
                .setView(scroll)
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(role == null ? "Reset global" : "Reset surface", (dialog, which) -> {
                    SharedPreferences.Editor editor = prefs.edit();
                    com.waenhancer.config.LiquidGlassMaterials.clearLayer(editor, layer);
                    editor.apply();
                    notifyChanged();
                })
                .show();
    }

    private void addMaterialRow(LinearLayout list, @Nullable com.waenhancer.theme.GlassRole role, String layer,
                                com.waenhancer.theme.GlassMaterial.Param param, java.util.List<Runnable> refreshers) {
        boolean percent = param.unit == com.waenhancer.theme.GlassMaterial.Param.Unit.PERCENT;
        float scale = percent ? 100f : 1f;
        float step = percent ? 1f : (param.max <= 4f ? 0.25f : 1f);
        TextView label = new TextView(this);
        label.setTextSize(14);
        label.setPadding(0, dp(10), 0, 0);
        Slider slider = new Slider(this);
        slider.setValueFrom(param.min * scale);
        slider.setValueTo(param.max * scale);
        slider.setStepSize(step);
        MaterialButton reset = new MaterialButton(this, null,
                android.R.attr.borderlessButtonStyle);
        reset.setText("Use inherited value");
        Runnable refresh = () -> {
            com.waenhancer.theme.GlassMaterialSet set = com.waenhancer.config.LiquidGlassMaterials.read(prefs);
            boolean custom = role == null ? set.global().has(param) : set.own(role).has(param);
            float value = role == null ? set.global().get(param) : set.effective(role).get(param);
            com.waenhancer.theme.GlassRole reference = role == null ? com.waenhancer.theme.GlassRole.TOOLBARS : role;
            if (!Float.isFinite(value)) value = reference.baseline(param);
            if (!Float.isFinite(value) && param == com.waenhancer.theme.GlassMaterial.Param.TINT) {
                value = com.waenhancer.theme.KyantLens.legacySurfaceAlpha(
                        com.waenhancer.config.LiquidGlassSettings.opacityPercent(prefs),
                        com.waenhancer.config.LiquidGlassSettings.MATERIAL.recommendedOpacityPercent());
            }
            String shown = Float.isFinite(value) ? param.format(value) : "follows the opacity slider";
            label.setText(param.label + ": " + shown + (custom ? " · Custom" : " · Inherited"));
            float position = Float.isFinite(value) ? value * scale : param.min * scale;
            position = Math.round(position / step) * step;
            slider.setValue(Math.max(slider.getValueFrom(), Math.min(slider.getValueTo(), position)));
            reset.setEnabled(custom);
        };
        slider.addOnChangeListener((bar, value, fromUser) -> {
            if (fromUser) label.setText(param.label + ": " + param.format(value / scale) + " · Custom");
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@androidx.annotation.NonNull Slider bar) { }
            @Override public void onStopTrackingTouch(@androidx.annotation.NonNull Slider bar) {
                SharedPreferences.Editor editor = prefs.edit();
                com.waenhancer.config.LiquidGlassMaterials.put(editor, layer, param, bar.getValue() / scale);
                editor.apply();
                refresh.run();
                notifyChanged();
            }
        });
        reset.setOnClickListener(v -> {
            prefs.edit().remove(com.waenhancer.config.LiquidGlassMaterials.key(layer, param)).apply();
            refresh.run();
            notifyChanged();
        });
        refresh.run();
        refreshers.add(refresh);
        list.addView(label);
        list.addView(slider);
        list.addView(reset);
    }

    private void addSurfaceRow(String title, String summary, String key) {
        addSwitchRow(title, summary, prefs.getBoolean(key, false),
                checked -> prefs.edit().putBoolean(key, checked).apply());
    }

    private MaterialSwitch addSwitchRow(String title, String summary, boolean checked,
                              java.util.function.Consumer<Boolean> onChanged) {
        MaterialSwitch control = new MaterialSwitch(this);
        control.setText(title);
        control.setChecked(checked);
        control.setPadding(0, dp(10), 0, dp(2));
        control.setOnCheckedChangeListener((button, isChecked) -> {
            onChanged.accept(isChecked);
            notifyChanged();
        });
        controls.addView(control, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView caption = new TextView(this);
        caption.setText(summary);
        caption.setTextSize(12);
        caption.setAlpha(0.7f);
        caption.setPadding(0, 0, 0, dp(6));
        controls.addView(caption);
        return control;
    }

    private void addSection(String title) {
        TextView view = new TextView(this);
        view.setText(title);
        view.setTextSize(18);
        view.setPadding(0, dp(22), 0, dp(4));
        controls.addView(view);
    }

    private void addCaption(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(12);
        view.setAlpha(0.7f);
        view.setPadding(0, dp(10), 0, dp(2));
        controls.addView(view);
    }

    /**
     * Tells the hooked process a preference moved.
     *
     * <p>The same notification the bar editor sends. Without it the change sits in the module's
     * store until WhatsApp is restarted, which reads as the switch having done nothing.</p>
     */
    private void notifyChanged() {
        getContentResolver().notifyChange(
                android.net.Uri.parse("content://" + BuildConfig.APPLICATION_ID
                        + ".hookprovider/preferences"), null);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
