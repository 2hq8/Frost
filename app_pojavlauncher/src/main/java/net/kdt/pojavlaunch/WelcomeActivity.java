package net.kdt.pojavlaunch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

public class WelcomeActivity extends Activity {
    private static final String PREFS = "frost_welcome";
    private static final String KEY_SEEN = "seen";

    static boolean shouldShow(Context ctx) {
        return !ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SEEN, false);
    }

    private Typeface loadFont(String name, int style) {
        try {
            int id = getResources().getIdentifier(name, "font", getPackageName());
            if (id != 0) {
                Typeface t = ResourcesCompat.getFont(this, id);
                if (t != null) return t;
            }
        } catch (Exception ignored) {
        }
        return Typeface.create("sans-serif", style);
    }

    private GradientDrawable blob(int color, float cx, float cy, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(radiusPx);
        g.setColors(new int[]{color, color & 0x00FFFFFF});
        return g;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF050B18));
        float d = getResources().getDisplayMetrics().density;
        Typeface bold = loadFont("inter_bold", Typeface.BOLD);
        Typeface regular = loadFont("inter_regular", Typeface.NORMAL);

        GradientDrawable base = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0B1E3A, 0xFF050B18});
        LayerDrawable bg = new LayerDrawable(new Drawable[]{
                base,
                blob(0xAA38BDF8, 0.15f, 0.12f, 340 * d),
                blob(0x88818CF8, 0.90f, 0.85f, 380 * d)});

        FrameLayout root = new FrameLayout(this);
        root.setBackground(bg);

        int margin = (int) (24 * d);
        int cardWidth = Math.min(getResources().getDisplayMetrics().widthPixels - 2 * margin, (int) (440 * d));

        GradientDrawable cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x40FFFFFF, 0x14FFFFFF});
        cardBg.setCornerRadius(32 * d);
        cardBg.setStroke((int) Math.max(1, d), 0x66FFFFFF);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(cardBg);
        int cp = (int) (28 * d);
        card.setPadding(cp, cp, cp, cp);

        TextView snow = new TextView(this);
        snow.setText("\u2744");
        snow.setTextSize(56);
        snow.setTextColor(0xFFD6EEFF);
        snow.setGravity(Gravity.CENTER);
        card.addView(snow);

        TextView small = new TextView(this);
        small.setText("Welcome to");
        small.setTypeface(regular);
        small.setTextSize(17);
        small.setTextColor(0xCCFFFFFF);
        small.setGravity(Gravity.CENTER);
        small.setPadding(0, (int) (12 * d), 0, 0);
        card.addView(small);

        TextView title = new TextView(this);
        title.setText("Frost Launcher");
        title.setTypeface(bold);
        title.setTextSize(34);
        title.setTextColor(0xFFFFFFFF);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Minecraft: Java Edition on Android.\nBuilt for speed.");
        sub.setTypeface(regular);
        sub.setTextSize(15);
        sub.setTextColor(0xB3FFFFFF);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, (int) (10 * d), 0, (int) (28 * d));
        card.addView(sub);

        GradientDrawable pill = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66FFFFFF, 0x33FFFFFF});
        pill.setCornerRadius(28 * d);
        pill.setStroke((int) Math.max(1, d), 0x99FFFFFF);

        Button start = new Button(this);
        start.setText("Get started");
        start.setAllCaps(false);
        start.setTypeface(bold);
        start.setTextSize(17);
        start.setTextColor(0xFFFFFFFF);
        start.setStateListAnimator(null);
        GradientDrawable pillPressed = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xAAFFFFFF, 0x77FFFFFF});
        pillPressed.setCornerRadius(28 * d);
        pillPressed.setStroke((int) Math.max(1, d), 0xDDFFFFFF);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, pillPressed);
        states.addState(new int[]{}, pill);
        start.setBackground(states);
        start.setOnClickListener(v -> finishWelcome());
        Press.apply(start);
        card.addView(start, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (56 * d)));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                cardWidth, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, lp);

        setContentView(root);
        new Thread(() -> MigrationActivity.detect(getApplicationContext())).start();
    }

    private void finishWelcome() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SEEN, true).apply();
        Class<?> next = MigrationActivity.shouldOffer(this) ? MigrationActivity.class : LauncherActivity.class;
        startActivity(new Intent(this, next));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
