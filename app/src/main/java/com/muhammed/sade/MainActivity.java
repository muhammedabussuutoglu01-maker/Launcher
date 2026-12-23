package com.muhammed.sade;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.Collator;
import java.util.*;

public class MainActivity extends Activity {
    static class App { String name, id; Drawable icon; ComponentName cn; }

    private final List<App> apps = new ArrayList<>();
    private SharedPreferences prefs;
    private GridLayout home, dock;
    private LinearLayout drawer;
    private GridView grid;
    private EditText search;
    private BaseAdapter adapter;
    private final List<App> shown = new ArrayList<>();
    private float downX, downY;
    private boolean swiped;
    private int page0 = 0;
    private TextView dots;
    private static final int PAGES = 3;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("sade", MODE_PRIVATE);
        FrameLayout root = new FrameLayout(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) { return swipe(e); }
            @Override public boolean onTouchEvent(MotionEvent e) { swipe(e); return true; }
        };

        LinearLayout page = column();
        page.setPadding(dp(16), dp(32), dp(16), dp(12));
        TextClock time = new TextClock(this);
        time.setFormat24Hour("HH:mm"); time.setFormat12Hour("h:mm");
        style(time, 64);
        TextClock date = new TextClock(this);
        date.setFormat24Hour("d MMMM EEEE"); date.setFormat12Hour("d MMMM EEEE");
        style(date, 16);
        page.addView(time); page.addView(date);

        home = new GridLayout(this); home.setColumnCount(4);
        home.setPadding(0, dp(24), 0, 0);
        page.addView(home, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView hint = new TextView(this);
        hint.setText("Uygulamalar için yukarı kaydır");
        style(hint, 13); hint.setPadding(0, dp(8), 0, dp(8));
        hint.setOnClickListener(v -> openDrawer(true));
        dots = new TextView(this); style(dots, 14);
        page.addView(dots);
        page.addView(hint);

        dock = new GridLayout(this); dock.setColumnCount(4);
        dock.setBackground(glass(0x55FFFFFF, 32));
        dock.setPadding(0, dp(10), 0, dp(10));
        page.addView(dock, new LinearLayout.LayoutParams(-1, -2));
        root.addView(page);

        drawer = column();
        drawer.setBackground(glass(0xE6202228, 36));
        drawer.setPadding(dp(16), dp(24), dp(16), 0);
        drawer.setClickable(true);
        TextView title = new TextView(this);
        title.setText("Uygulamalar"); style(title, 34);
        title.setPadding(0, dp(48), 0, dp(32));
        drawer.addView(title, new LinearLayout.LayoutParams(-1, -2));
        search = new EditText(this);
        search.setHint("Ara"); search.setSingleLine(true);
        search.setTextColor(Color.WHITE); search.setHintTextColor(0x99FFFFFF);
        search.setBackground(glass(0x33FFFFFF, 26));
        search.setPadding(dp(20), dp(12), dp(20), dp(12));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) { filter(); }
            public void afterTextChanged(Editable s) {}
        });
        drawer.addView(search, new LinearLayout.LayoutParams(-1, -2));

        grid = new GridView(this);
        grid.setNumColumns(4); grid.setVerticalSpacing(dp(12));
        grid.setPadding(0, dp(20), 0, dp(20)); grid.setClipToPadding(false);
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup p) { return cell(shown.get(i), true); }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> launch(shown.get(i)));
        grid.setOnItemLongClickListener((p, v, i, id) -> { drawerMenu(shown.get(i)); return true; });
        drawer.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        drawer.setVisibility(View.GONE);
        root.addView(drawer);
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); load(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); openDrawer(false); }
    @Override public void onBackPressed() { openDrawer(false); }

    private void load() {
        apps.clear();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(i, 0)) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            App a = new App();
            a.name = r.loadLabel(getPackageManager()).toString();
            a.cn = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            a.id = a.cn.flattenToString();
            a.icon = r.loadIcon(getPackageManager());
            apps.add(a);
        }
        Collator c = Collator.getInstance(new Locale("tr", "TR"));
        apps.sort((x, y) -> c.compare(x.name, y.name));
        filter(); refresh();
    }

    private void filter() {
        Locale tr = new Locale("tr", "TR");
        String q = search.getText().toString().toLowerCase(tr);
        shown.clear();
        for (App a : apps) if (a.name.toLowerCase(tr).contains(q)) shown.add(a);
        adapter.notifyDataSetChanged();
    }

    private List<String> saved(String key) {
        List<String> l = new ArrayList<>(Arrays.asList(prefs.getString(key, "").split(";")));
        l.remove("");
        return l;
    }
    private void save(String key, List<String> l) {
        prefs.edit().putString(key, String.join(";", l)).apply();
        refresh();
    }

    private String homeKey() { return page0 == 0 ? "home" : "home" + page0; }
    private void refresh() {
        fill(home, homeKey()); fill(dock, "dock");
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < PAGES; i++) d.append(i == page0 ? "● " : "○ ");
        dots.setText(d.toString().trim());
    }
    private App find(String id) {
        for (App a : apps) if (a.id.equals(id)) return a;
        return null;
    }

    private void fill(GridLayout g, String key) {
        g.removeAllViews();
        int width = (getResources().getDisplayMetrics().widthPixels - dp(32)) / 4;
        for (String id : saved(key)) {
            View v;
            if (id.startsWith("F|")) {
                v = folderCell(id);
                v.setOnClickListener(x -> openFolder(key, id));
                v.setOnLongClickListener(x -> { folderMenu(key, id); return true; });
            } else {
                App a = find(id);
                if (a == null) continue;
                v = cell(a, key.startsWith("home"));
                v.setOnClickListener(x -> launch(a));
                v.setOnLongClickListener(x -> { itemMenu(key, a); return true; });
            }
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = width; p.bottomMargin = key.startsWith("home") ? dp(16) : 0;
            g.addView(v, p);
        }
    }

    private void itemMenu(String key, App a) {
        boolean isHome = key.startsWith("home");
        String[] items = isHome ? new String[]{"Kaldır", "Klasöre koy"} : new String[]{"Kaldır"};
        new AlertDialog.Builder(this).setTitle(a.name).setItems(items, (d, w) -> {
            if (w == 1) { chooseFolder(key, a); return; }
            List<String> l = saved(key); l.remove(a.id); save(key, l);
        }).show();
    }

    private void chooseFolder(String key, App a) {
        List<String> folders = new ArrayList<>(), names = new ArrayList<>();
        for (String e : saved(key)) if (e.startsWith("F|")) { folders.add(e); names.add(e.split("\\|", -1)[1]); }
        names.add("Yeni klasör");
        new AlertDialog.Builder(this).setItems(names.toArray(new String[0]), (d, w) -> {
            if (w == folders.size()) {
                askName("Klasör", n -> {
                    List<String> l = saved(key);
                    int i = l.indexOf(a.id);
                    if (i >= 0) { l.set(i, "F|" + n + "|" + a.id); save(key, l); }
                });
            } else {
                List<String> l = saved(key);
                String old = folders.get(w);
                l.set(l.indexOf(old), old + "," + a.id);
                l.remove(a.id);
                save(key, l);
            }
        }).show();
    }

    private interface Named { void done(String name); }
    private void askName(String initial, Named result) {
        EditText in = new EditText(this);
        in.setSingleLine(true); in.setText(initial); in.selectAll();
        new AlertDialog.Builder(this).setTitle("Klasör adı").setView(in)
            .setPositiveButton("Tamam", (d, w) -> {
                String n = in.getText().toString().replaceAll("[;|]", " ").trim();
                result.done(n.isEmpty() ? "Klasör" : n);
            }).setNegativeButton("İptal", null).show();
    }

    private View folderCell(String entry) {
        String[] f = entry.split("\\|", -1);
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        GridLayout mini = new GridLayout(this);
        mini.setColumnCount(2);
        mini.setBackground(glass(0x66FFFFFF, 19));
        mini.setPadding(dp(6), dp(6), dp(6), dp(6));
        int n = 0;
        for (String id : f[2].split(",")) {
            App a = find(id);
            if (a == null || n++ >= 4) continue;
            ImageView img = new ImageView(this);
            img.setImageDrawable(a.icon);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = dp(20); p.height = dp(20);
            p.setMargins(dp(1), dp(1), dp(1), dp(1));
            mini.addView(img, p);
        }
        box.addView(mini, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView t = new TextView(this);
        t.setText(f[1]); style(t, 12); t.setSingleLine(true);
        t.setPadding(dp(4), dp(6), dp(4), 0);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private void openFolder(String key, String entry) {
        String[] f = entry.split("\\|", -1);
        AlertDialog dialog = new AlertDialog.Builder(this).create();
        GridLayout g = new GridLayout(this);
        g.setColumnCount(3);
        for (String id : f[2].split(",")) {
            App a = find(id);
            if (a == null) continue;
            View v = cell(a, true);
            v.setOnClickListener(x -> { dialog.dismiss(); launch(a); });
            v.setOnLongClickListener(x -> {
                dialog.dismiss();
                List<String> ids = new ArrayList<>(Arrays.asList(f[2].split(",")));
                ids.remove(a.id);
                List<String> l = saved(key);
                int i = l.indexOf(entry);
                if (ids.isEmpty()) l.remove(i);
                else l.set(i, "F|" + f[1] + "|" + String.join(",", ids));
                save(key, l);
                Toast.makeText(this, "Klasörden çıkarıldı", Toast.LENGTH_SHORT).show();
                return true;
            });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = dp(92); p.bottomMargin = dp(16);
            g.addView(v, p);
        }
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(12), dp(20), dp(12), dp(8));
        TextView t = new TextView(this);
        t.setText(f[1]); style(t, 22); t.setPadding(0, 0, 0, dp(20));
        box.addView(t); box.addView(g, new LinearLayout.LayoutParams(-2, -2));
        scroll.addView(box);
        dialog.setView(scroll);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(glass(0xCC303440, 36));
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            w.getAttributes().setBlurBehindRadius(dp(30));
        }
        dialog.show();
    }

    private void folderMenu(String key, String entry) {
        String[] f = entry.split("\\|", -1);
        new AlertDialog.Builder(this).setTitle(f[1])
            .setItems(new String[]{"Adını değiştir", "Klasörü kaldır"}, (d, w) -> {
                List<String> l = saved(key);
                int i = l.indexOf(entry);
                if (w == 1) { l.remove(i); save(key, l); return; }
                askName(f[1], n -> { l.set(i, "F|" + n + "|" + f[2]); save(key, l); });
            }).show();
    }

    private void drawerMenu(App a) {
        String[] items = {"Ana ekrana ekle", "Alt çubuğa ekle", "Uygulama bilgisi", "Kaldır"};
        new AlertDialog.Builder(this).setTitle(a.name).setItems(items, (d, w) -> {
            Uri u = Uri.parse("package:" + a.cn.getPackageName());
            if (w == 0) add(homeKey(), a, 16);
            else if (w == 1) add("dock", a, 4);
            else if (w == 2) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, u));
            else startActivity(new Intent(Intent.ACTION_DELETE, u));
        }).show();
    }

    private void add(String key, App a, int max) {
        List<String> l = saved(key);
        l.removeIf(id -> !id.startsWith("F|") && find(id) == null);
        if (l.contains(a.id)) return;
        if (l.size() >= max) { Toast.makeText(this, "Yer kalmadı", Toast.LENGTH_SHORT).show(); return; }
        l.add(a.id); save(key, l);
        Toast.makeText(this, "Eklendi", Toast.LENGTH_SHORT).show();
    }

    private View cell(App a, boolean label) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView img = new ImageView(this);
        img.setImageDrawable(a.icon);
        img.setScaleType(ImageView.ScaleType.FIT_XY);
        img.setClipToOutline(true);
        img.setOutlineProvider(new ViewOutlineProvider() {
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * 0.34f);
            }
        });
        box.addView(img, new LinearLayout.LayoutParams(dp(56), dp(56)));
        if (label) {
            TextView t = new TextView(this);
            t.setText(a.name); style(t, 12);
            t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(dp(4), dp(6), dp(4), 0);
            box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        return box;
    }

    private boolean swipe(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            downX = e.getX(); downY = e.getY(); swiped = false; return false;
        }
        if (e.getAction() != MotionEvent.ACTION_MOVE || swiped) return false;
        float dx = e.getX() - downX, dy = e.getY() - downY;
        boolean open = drawer.getVisibility() == View.VISIBLE;
        if (Math.abs(dx) > dp(60) && Math.abs(dx) > Math.abs(dy)) {
            if (open) return false;
            swiped = true;
            int next = Math.max(0, Math.min(PAGES - 1, page0 + (dx < 0 ? 1 : -1)));
            if (next != page0) {
                page0 = next; refresh();
                home.setTranslationX(dx < 0 ? dp(200) : -dp(200));
                home.animate().translationX(0).setDuration(200).start();
            }
            return true;
        }
        if (Math.abs(dy) < dp(60) || Math.abs(dy) < Math.abs(dx)) return false;
        if (!open) {
            swiped = true;
            if (dy < 0) openDrawer(true); else notifications();
            return true;
        }
        if (dy > 0 && !grid.canScrollVertically(-1)) { swiped = true; openDrawer(false); return true; }
        return false;
    }

    private void openDrawer(boolean open) {
        if (open == (drawer.getVisibility() == View.VISIBLE)) return;
        if (open) {
            drawer.setVisibility(View.VISIBLE);
            drawer.setTranslationY(dp(300)); drawer.setAlpha(0);
            drawer.animate().translationY(0).alpha(1).setDuration(220).start();
        } else {
            search.setText("");
            getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(search.getWindowToken(), 0);
            drawer.setVisibility(View.GONE);
            grid.setSelection(0);
        }
    }

    private void launch(App a) {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(a.cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            openDrawer(false);
        } catch (Exception e) { Toast.makeText(this, "Açılamadı", Toast.LENGTH_SHORT).show(); }
    }

    private void notifications() {
        try {
            Object s = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(s);
        } catch (Exception ignored) {}
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private void style(TextView t, int sp) {
        t.setTextSize(sp); t.setTextColor(Color.WHITE); t.setGravity(Gravity.CENTER);
        t.setShadowLayer(6, 0, 1, 0x88000000);
    }
    private GradientDrawable glass(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        g.setStroke(dp(1), 0x33FFFFFF);
        return g;
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
