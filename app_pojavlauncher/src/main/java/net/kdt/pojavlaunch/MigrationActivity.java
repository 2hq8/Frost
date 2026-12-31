package net.kdt.pojavlaunch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class MigrationActivity extends Activity {
    private static final int REQUEST_PICK = 4242;
    private static final String PREFS = "frost_migration";
    private static final String KEY_DONE = "done";
    private static final String[] DIRS = {"saves", "mods", "resourcepacks", "shaderpacks", "config", "screenshots"};
    private static final String[] FILES = {"options.txt", "servers.dat"};

    private TextView status;
    private Button importBtn;
    private Button skipBtn;
    private volatile boolean copying;
    private volatile int copiedCount;

    static List<String> detectSlow(Context ctx) {
        String[] keys = {"copper", "pojav", "mojo", "mjlaunch", "amethyst", "zalith"};
        List<String> found = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if (ai.packageName.startsWith("com.frost.launcher")) continue;
            String label = String.valueOf(pm.getApplicationLabel(ai));
            String hay = (ai.packageName + " " + label).toLowerCase();
            for (String k : keys) {
                if (hay.contains(k)) {
                    found.add(label);
                    break;
                }
            }
        }
        return found;
    }

    private static List<String> sDetected;

    static synchronized List<String> detect(Context ctx) {
        if (sDetected != null) return sDetected;
        String[] keys = {"copper", "pojav", "mojo", "mjlaunch", "amethyst", "zalith"};
        List<String> found = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if (ai.packageName.startsWith("com.frost.launcher")) continue;
            String pkg = ai.packageName.toLowerCase();
            for (String k : keys) {
                if (pkg.contains(k)) {
                    found.add(String.valueOf(pm.getApplicationLabel(ai)));
                    break;
                }
            }
        }
        sDetected = found;
        return found;
    }

    static boolean shouldOffer(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return !sp.getBoolean(KEY_DONE, false) && !detect(ctx).isEmpty();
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

    private Button glassButton(String text, Typeface tf, boolean filled, float d) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTypeface(tf);
        b.setTextSize(17);
        b.setStateListAnimator(null);
        GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                filled ? new int[]{0x66FFFFFF, 0x33FFFFFF} : new int[]{0x00000000, 0x00000000});
        shape.setCornerRadius(28 * d);
        if (filled) {
            shape.setStroke((int) Math.max(1, d), 0x99FFFFFF);
            b.setTextColor(0xFFFFFFFF);
        } else {
            b.setTextColor(0xB3FFFFFF);
        }
        GradientDrawable shapePressed = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                filled ? new int[]{0xAAFFFFFF, 0x77FFFFFF} : new int[]{0x26FFFFFF, 0x26FFFFFF});
        shapePressed.setCornerRadius(28 * d);
        if (filled) shapePressed.setStroke((int) Math.max(1, d), 0xDDFFFFFF);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, shapePressed);
        states.addState(new int[]{}, shape);
        b.setBackground(states);
        Press.apply(b);
        return b;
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

        TextView label = new TextView(this);
        label.setText("Frost has detected");
        label.setTypeface(regular);
        label.setTextSize(15);
        label.setTextColor(0xCCFFFFFF);
        label.setGravity(Gravity.CENTER);
        card.addView(label);

        TextView title = new TextView(this);
        title.setText(TextUtils.join(", ", detect(this)));
        title.setTypeface(bold);
        title.setTextSize(24);
        title.setTextColor(0xFFFFFFFF);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, (int) (6 * d), 0, (int) (14 * d));
        card.addView(title);

        TextView body = new TextView(this);
        body.setText("Bring your worlds, mods, resource packs, shaders and settings into Frost.\n\nOn the next screen, pick that launcher's folder and tap \"Use this folder\". Accounts are not copied, so you will sign in again.");
        body.setTypeface(regular);
        body.setTextSize(15);
        body.setTextColor(0xB3FFFFFF);
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, 0, 0, (int) (22 * d));
        card.addView(body);

        status = new TextView(this);
        status.setTypeface(regular);
        status.setTextSize(14);
        status.setTextColor(0xFFD6EEFF);
        status.setGravity(Gravity.CENTER);
        card.addView(status);

        importBtn = glassButton("Import my data", bold, true, d);
        importBtn.setOnClickListener(v -> startPick());
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (56 * d));
        ip.topMargin = (int) (8 * d);
        card.addView(importBtn, ip);

        skipBtn = glassButton("Skip", regular, false, d);
        skipBtn.setOnClickListener(v -> finishMigration());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (52 * d));
        sp.topMargin = (int) (6 * d);
        card.addView(skipBtn, sp);

        root.addView(card, new FrameLayout.LayoutParams(
                cardWidth, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setContentView(root);
    }

    @Override
    public void onBackPressed() {
        if (copying) return;
        super.onBackPressed();
    }

    private void finishMigration() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply();
        startActivity(new Intent(this, LauncherActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private void startPick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Uri initial = DocumentsContract.buildDocumentUri(
                        "com.maxjubayeryt.copper.gamefolder",
                        "/storage/emulated/0/Android/data/com.maxjubayeryt.copper/files");
                i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial);
            } catch (Exception ignored) {
            }
        }
        startActivityForResult(i, REQUEST_PICK);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK && resultCode == RESULT_OK && data != null && data.getData() != null) {
            startCopy(data.getData());
        }
    }

    private void startCopy(final Uri tree) {
        copying = true;
        copiedCount = 0;
        importBtn.setEnabled(false);
        skipBtn.setEnabled(false);
        status.setText("Copying... keep this screen open");
        new Thread(() -> {
            String error = null;
            try {
                String destPath = Tools.DIR_GAME_NEW;
                if (destPath == null) {
                    destPath = new File(getExternalFilesDir(null), ".minecraft").getAbsolutePath();
                }
                File dest = new File(destPath);
                String rootId = DocumentsContract.getTreeDocumentId(tree);
                String mcId = findChild(tree, rootId, ".minecraft");
                String srcId = mcId != null ? mcId : rootId;
                for (String dir : DIRS) {
                    String id = findChild(tree, srcId, dir);
                    if (id != null) copyDir(tree, id, new File(dest, dir));
                }
                for (String f : FILES) {
                    String id = findChild(tree, srcId, f);
                    if (id != null) copyFile(tree, id, new File(dest, f));
                }
            } catch (Exception e) {
                error = e.toString();
            }
            final String err = error;
            final int total = copiedCount;
            runOnUiThread(() -> {
                copying = false;
                if (err != null) {
                    status.setText("Stopped: " + err + "\nCopied " + total + " files so far.");
                    importBtn.setEnabled(true);
                    skipBtn.setEnabled(true);
                } else if (total == 0) {
                    status.setText("Nothing found. Try picking the .minecraft folder inside that launcher's folder.");
                    importBtn.setEnabled(true);
                    skipBtn.setEnabled(true);
                } else {
                    status.setText("Done! Copied " + total + " files." + (skippedCount > 0 ? " Skipped " + skippedCount + " (last: " + lastSkipped + ")." : ""));
                    importBtn.setVisibility(View.GONE);
                    skipBtn.setText("Continue");
                    skipBtn.setEnabled(true);
                }
            });
        }).start();
    }

    private String findChild(Uri tree, String parentId, String name) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        try (Cursor c = getContentResolver().query(children,
                new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                null, null, null)) {
            if (c == null) return null;
            while (c.moveToNext()) {
                if (name.equals(c.getString(1))) return c.getString(0);
            }
        }
        return null;
    }

    private void copyDir(Uri tree, String docId, File destDir) throws Exception {
        destDir.mkdirs();
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        List<String[]> items = new ArrayList<>();
        try (Cursor c = getContentResolver().query(children,
                new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE},
                null, null, null)) {
            if (c == null) return;
            while (c.moveToNext()) {
                items.add(new String[]{c.getString(0), c.getString(1), c.getString(2)});
            }
        }
        for (String[] it : items) {
            File target = new File(destDir, it[1]);
            if (DocumentsContract.Document.MIME_TYPE_DIR.equals(it[2])) {
                copyDir(tree, it[0], target);
            } else {
                copyFile(tree, it[0], target);
            }
        }
    }

    private volatile int skippedCount;
    private volatile String lastSkipped = "";

    private void copyFile(Uri tree, String docId, File target) {
        try {
            copyFileRaw(tree, docId, target);
        } catch (Exception e) {
            skippedCount++;
            lastSkipped = target.getName() + " (" + e.getClass().getSimpleName() + ")";
            if (target.exists()) target.delete();
        }
    }

    private void copyFileRaw(Uri tree, String docId, File target) throws Exception {
        if (target.exists()) return;
        File parent = target.getParentFile();
        if (parent != null) parent.mkdirs();
        Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
        try (InputStream in = getContentResolver().openInputStream(doc)) {
            if (in == null) return;
            try (OutputStream out = new FileOutputStream(target)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                }
            }
        }
        copiedCount++;
        if (copiedCount % 25 == 0) {
            final int now = copiedCount;
            runOnUiThread(() -> status.setText("Copied " + now + " files..."));
        }
    }
}
