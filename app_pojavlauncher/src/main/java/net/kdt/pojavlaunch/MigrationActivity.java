package net.kdt.pojavlaunch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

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

    private static final String[][] LAUNCHERS = {
        {"com.maxjubayeryt.copper", "Copper Launcher"},
        {"com.maxjubayeryt.copper.debug", "Copper Launcher (debug)"},
        {"net.kdt.pojavlaunch", "PojavLauncher"},
        {"net.kdt.pojavlaunch.debug", "PojavLauncher (debug)"},
        {"git.artdeell.mojo", "Mojo Launcher"},
        {"org.angelauramc.amethyst", "Amethyst"},
        {"com.movtery.zalithlauncher", "Zalith Launcher"},
    };
    private static final String[] DIRS = {"saves", "mods", "resourcepacks", "shaderpacks", "config", "screenshots"};
    private static final String[] FILES = {"options.txt", "servers.dat"};

    private TextView status;
    private Button importBtn;
    private Button skipBtn;
    private volatile boolean copying;
    private volatile int copiedCount;

    static List<String> detectOld(Context ctx) {
        List<String> found = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        for (String[] l : LAUNCHERS) {
            try {
                pm.getPackageInfo(l[0], 0);
                found.add(l[1]);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        return found;
    }

    static List<String> detect(Context ctx) {
        String[] keys = {"copper", "pojav", "mojo", "mjlaunch", "amethyst", "zalith"};
        List<String> found = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        for (android.content.pm.ApplicationInfo ai : pm.getInstalledApplications(0)) {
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

    static boolean shouldOffer(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return !sp.getBoolean(KEY_DONE, false) && !detect(ctx).isEmpty();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(0xFF0F2540);

        TextView title = new TextView(this);
        title.setText("Frost has detected " + TextUtils.join(", ", detect(this)));
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        TextView body = new TextView(this);
        body.setText("Bring your worlds, mods, resource packs, shaders and settings into Frost.\n\nOn the next screen, open the menu, pick that launcher's folder, then tap \"Use this folder\". Accounts are not copied, so you will sign in again.");
        body.setTextColor(0xFFCFE6FA);
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, pad, 0, pad);
        root.addView(body);

        status = new TextView(this);
        status.setTextColor(0xFFFFFFFF);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 0, 0, pad);
        root.addView(status);

        importBtn = new Button(this);
        importBtn.setText("Import my data");
        importBtn.setOnClickListener(v -> startPick());
        root.addView(importBtn);

        skipBtn = new Button(this);
        skipBtn.setText("Skip");
        skipBtn.setOnClickListener(v -> finishMigration());
        root.addView(skipBtn);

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
                for (String d : DIRS) {
                    String id = findChild(tree, srcId, d);
                    if (id != null) copyDir(tree, id, new File(dest, d));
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
                    status.setText("Done! Copied " + total + " files.");
                    importBtn.setVisibility(android.view.View.GONE);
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

    private void copyFile(Uri tree, String docId, File target) throws Exception {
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
