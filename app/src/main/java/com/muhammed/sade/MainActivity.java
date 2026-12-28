package com.muhammed.sade;

import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.text.Collator;
import java.util.*;

public class MainActivity extends Activity {
    static class App { String name, id; Drawable icon; ComponentName cn; }
    private static final int PAGES = 3;

    private final List<App> apps = new ArrayList<>();
    private SharedPreferences prefs;
    private FrameLayout root;
    private LinearLayout page, drawer, dock;
    private Pager homePager, drawerPager;
    private Wallpaper wall;
    private TextView dots, drawerDots, weatherTemp, weatherInfo;
    private EditText search;
    private View overlay;
    private float downX, downY, progress;
    private boolean dragging, open;
    private int homePage;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("sade3", MODE_PRIVATE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root = new FrameLayout(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) { return drag(e); }
            @Override public boolean onTouchEvent(MotionEvent e) { drag(e); return true; }
        };
        wall = new Wallpaper(this);
        root.addView(wall);

        page = column();
        homePager = new Pager(this);
        page.addView(homePager, new LinearLayout.LayoutParams(-1, 0, 1));
        dots = text("", 12); page.addView(dots);
        dock = new LinearLayout(this);
        dock.setPadding(dp(8), dp(14), dp(8), dp(14));
        LinearLayout.LayoutParams dp1 = new LinearLayout.LayoutParams(-1, -2);
        dp1.setMargins(dp(12), dp(10), dp(12), dp(10));
        page.addView(dock, dp1);
        homePager.listener = pos -> {
            homePage = Math.round(pos);
            dots.setText(dotText(homePage, PAGES));
            wall.setShift(pos);
        };
        root.addView(page);

        drawer = column();
        drawer.setBackgroundColor(0xD9101A30);
        search = new EditText(this);
        search.setHint("Ara"); search.setSingleLine(true);
        search.setTextColor(Color.WHITE); search.setHintTextColor(0x99FFFFFF);
        search.setBackground(round(0x40FFFFFF, 28));
        search.setPadding(dp(24), dp(14), dp(24), dp(14));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) { buildDrawer(); }
            public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(dp(16), dp(8), dp(16), dp(8));
        drawer.addView(search, sp);
        drawerPager = new Pager(this);
        drawer.addView(drawerPager, new LinearLayout.LayoutParams(-1, 0, 1));
        drawerDots = text("", 12); drawerDots.setPadding(0, dp(8), 0, dp(12));
        drawer.addView(drawerDots);
        drawerPager.listener = pos -> drawerDots.setText(dotText(Math.round(pos), drawerPager.getChildCount()));
        drawer.setVisibility(View.INVISIBLE);
        root.addView(drawer);

        root.setOnApplyWindowInsetsListener((v, in) -> {
            int t = in.getSystemWindowInsetTop(), bt = in.getSystemWindowInsetBottom();
            page.setPadding(0, t, 0, bt);
            drawer.setPadding(0, t, 0, bt);
            return in;
        });
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); load(); entrance(); weather(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); closeFolder(); settle(false); }
    @Override public void onBackPressed() { if (overlay != null) closeFolder(); else settle(false); }

    // ---- data ----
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
        if (!prefs.getBoolean("seeded", false)) seed();
        refresh(); buildDrawer();
    }

    private void seed() {
        seedOne("dock", new Intent(Intent.ACTION_DIAL));
        seedOne("dock", new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")));
        seedOne("dock", new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")));
        seedOne("dock", new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        seedOne("home0", new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=a")));
        seedOne("home0", new Intent(Intent.ACTION_VIEW).setType("image/*"));
        seedOne("home0", new Intent(Settings.ACTION_SETTINGS));
        seedOne("home0", new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR));
        prefs.edit().putBoolean("seeded", true).apply();
    }
    private void seedOne(String key, Intent i) {
        ResolveInfo r = getPackageManager().resolveActivity(i, 0);
        if (r == null) return;
        for (App a : apps) if (a.cn.getPackageName().equals(r.activityInfo.packageName)) {
            List<String> l = saved(key);
            if (!l.contains(a.id)) { l.add(a.id); prefs.edit().putString(key, String.join(";", l)).apply(); }
            return;
        }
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
    private App find(String id) {
        for (App a : apps) if (a.id.equals(id)) return a;
        return null;
    }

    // ---- screens ----
    private int cellWidth() { return (getResources().getDisplayMetrics().widthPixels - dp(24)) / 4; }

    private GridLayout gridView() {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(4);
        g.setPadding(dp(12), dp(12), dp(12), 0);
        return g;
    }
    private void put(GridLayout g, View v) {
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = cellWidth(); p.height = dp(108);
        g.addView(v, p);
    }

    private void refresh() {
        int current = homePage;
        homePager.clear();
        for (int n = 0; n < PAGES; n++) {
            String key = "home" + n;
            LinearLayout col = column();
            col.setGravity(n == 0 ? Gravity.BOTTOM : Gravity.TOP);
            if (n == 0) widgets(col);
            GridLayout g = gridView();
            for (String id : saved(key)) { View v = item(key, id, true); if (v != null) put(g, v); }
            col.addView(g);
            homePager.addPage(col);
        }
        homePager.show(current);
        dots.setText(dotText(current, PAGES));
        dock.removeAllViews();
        for (String id : saved("dock")) {
            View v = item("dock", id, false);
            if (v != null) dock.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        }
        showWeather();
    }

    private void buildDrawer() {
        Locale tr = new Locale("tr", "TR");
        String q = search.getText().toString().toLowerCase(tr);
        int h = getResources().getDisplayMetrics().heightPixels;
        int per = 4 * Math.max(3, (h - dp(200)) / dp(108));
        drawerPager.clear();
        GridLayout g = null;
        int n = 0;
        for (App a : apps) {
            if (!a.name.toLowerCase(tr).contains(q)) continue;
            if (n++ % per == 0) { g = gridView(); drawerPager.addPage(g); }
            View v = cell(a, true);
            v.setOnClickListener(x -> launch(a, x));
            v.setOnLongClickListener(x -> { drawerMenu(a); return true; });
            put(g, v);
        }
        drawerPager.show(0);
        drawerDots.setText(dotText(0, drawerPager.getChildCount()));
    }

    private void widgets(LinearLayout col) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(20), 0, dp(20), dp(16));
        LinearLayout card = column();
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(round(0x66FFFFFF, 30));
        weatherTemp = text("☀", 40); weatherTemp.setGravity(Gravity.LEFT);
        weatherInfo = text("Şehir seçmek için dokun", 13); weatherInfo.setGravity(Gravity.LEFT);
        card.addView(weatherTemp); card.addView(weatherInfo);
        press(card);
        card.setOnClickListener(v -> askText("Şehir", prefs.getString("city", ""), city -> {
            prefs.edit().putString("city", city).remove("temp").putLong("at", 0).apply();
            showWeather(); weather();
        }));
        row.addView(card, new LinearLayout.LayoutParams(0, dp(160), 1));

        LinearLayout brief = column();
        brief.setGravity(Gravity.CENTER);
        brief.setBackground(round(0xCCFFFFFF, 40));
        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm"); clock.setFormat12Hour("h:mm a");
        clock.setTextSize(28); clock.setTextColor(0xFF12306B); clock.setGravity(Gravity.CENTER);
        TextClock date = new TextClock(this);
        date.setFormat24Hour("d MMMM EEEE"); date.setFormat12Hour("d MMMM EEEE");
        date.setTextSize(13); date.setTextColor(0xFF12306B); date.setGravity(Gravity.CENTER);
        brief.addView(clock); brief.addView(date);
        press(brief);
        brief.setOnClickListener(v -> {
            BatteryManager bm = getSystemService(BatteryManager.class);
            new AlertDialog.Builder(this).setTitle("Günün özeti")
                .setMessage("Pil: %" + bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
                .setPositiveButton("Tamam", null).show();
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(92), 1);
        bp.leftMargin = dp(14);
        row.addView(brief, bp);
        col.addView(row);

        TextView bar = text("🔍   Web'de ara", 16);
        bar.setGravity(Gravity.CENTER_VERTICAL); bar.setTextColor(0xFF23406F);
        bar.setShadowLayer(0, 0, 0, 0);
        bar.setPadding(dp(22), 0, dp(22), 0);
        bar.setBackground(round(0xD9FFFFFF, 30));
        press(bar);
        bar.setOnClickListener(v -> askText("Web'de ara", "", q -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))); }
            catch (Exception e) { toast("Tarayıcı bulunamadı"); }
        }));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(56));
        p.setMargins(dp(20), 0, dp(20), dp(8));
        col.addView(bar, p);
    }

    // ---- weather (open-meteo.com) ----
    private void showWeather() {
        String city = prefs.getString("city", ""), temp = prefs.getString("temp", "");
        if (weatherTemp == null || city.isEmpty()) return;
        weatherTemp.setText(temp.isEmpty() ? "…" : temp + "°");
        weatherInfo.setText(city);
    }
    private void weather() {
        String city = prefs.getString("city", "");
        if (city.isEmpty() || System.currentTimeMillis() - prefs.getLong("at", 0) < 1800000) return;
        new Thread(() -> {
            try {
                org.json.JSONObject g = get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=tr&name="
                        + Uri.encode(city)).getJSONArray("results").getJSONObject(0);
                double t = get("https://api.open-meteo.com/v1/forecast?current=temperature_2m&latitude="
                        + g.getDouble("latitude") + "&longitude=" + g.getDouble("longitude"))
                        .getJSONObject("current").getDouble("temperature_2m");
                prefs.edit().putString("temp", String.valueOf(Math.round(t)))
                        .putLong("at", System.currentTimeMillis()).apply();
                runOnUiThread(this::showWeather);
            } catch (Exception e) {
                runOnUiThread(() -> toast("Hava durumu alınamadı"));
            }
        }).start();
    }
    private org.json.JSONObject get(String url) throws Exception {
        java.net.URLConnection c = new java.net.URL(url).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(8000);
        try (java.util.Scanner s = new java.util.Scanner(c.getInputStream(), "UTF-8")) {
            return new org.json.JSONObject(s.useDelimiter("\\A").next());
        }
    }

    // ---- items, menus, folders ----
    private View item(String key, String id, boolean label) {
        View v;
        if (id.startsWith("F|")) {
            v = folderCell(id, label);
            v.setOnClickListener(x -> openFolder(key, id, x));
            v.setOnLongClickListener(x -> { folderMenu(key, id); return true; });
        } else {
            App a = find(id);
            if (a == null) return null;
            v = cell(a, label);
            v.setOnClickListener(x -> launch(a, x));
            v.setOnLongClickListener(x -> { itemMenu(key, a); return true; });
        }
        return v;
    }

    private void drawerMenu(App a) {
        String[] items = {"Ana ekrana ekle", "Alt çubuğa ekle", "Uygulama bilgisi", "Kaldır"};
        new AlertDialog.Builder(this).setTitle(a.name).setItems(items, (d, w) -> {
            Uri u = Uri.parse("package:" + a.cn.getPackageName());
            if (w == 0) add("home" + homePage, a, homePage == 0 ? 8 : 20);
            else if (w == 1) add("dock", a, 4);
            else if (w == 2) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, u));
            else startActivity(new Intent(Intent.ACTION_DELETE, u));
        }).show();
    }

    private void add(String key, App a, int max) {
        List<String> l = saved(key);
        l.removeIf(id -> !id.startsWith("F|") && find(id) == null);
        if (l.contains(a.id)) return;
        if (l.size() >= max) { toast("Yer kalmadı"); return; }
        l.add(a.id); save(key, l);
        toast("Eklendi");
    }
    private void itemMenu(String key, App a) {
        boolean isHome = true;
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
                askText("Klasör adı", "Klasör", n -> {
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

    private void folderMenu(String key, String entry) {
        String[] f = entry.split("\\|", -1);
        new AlertDialog.Builder(this).setTitle(f[1])
            .setItems(new String[]{"Adını değiştir", "Klasörü kaldır"}, (d, w) -> {
                List<String> l = saved(key);
                int i = l.indexOf(entry);
                if (w == 1) { l.remove(i); save(key, l); return; }
                askText("Klasör adı", f[1], n -> { l.set(i, "F|" + n + "|" + f[2]); save(key, l); });
            }).show();
    }

    private interface Named { void done(String s); }
    private void askText(String title, String initial, Named result) {
        EditText in = new EditText(this);
        in.setSingleLine(true); in.setText(initial); in.selectAll();
        new AlertDialog.Builder(this).setTitle(title).setView(in)
            .setPositiveButton("Tamam", (d, w) -> {
                String n = in.getText().toString().replaceAll("[;|]", " ").trim();
                if (!n.isEmpty()) result.done(n);
            }).setNegativeButton("İptal", null).show();
    }

    private View folderCell(String entry, boolean label) {
        String[] f = entry.split("\\|", -1);
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        GridLayout mini = new GridLayout(this);
        mini.setColumnCount(3);
        mini.setBackground(round(0x80FFFFFF, 20));
        mini.setPadding(dp(5), dp(5), dp(5), dp(5));
        int n = 0;
        for (String id : f[2].split(",")) {
            App a = find(id);
            if (a == null || n++ >= 9) continue;
            ImageView img = new ImageView(this);
            img.setImageDrawable(a.icon);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = dp(14); p.height = dp(14);
            p.setMargins(dp(1), dp(1), dp(1), dp(1));
            mini.addView(img, p);
        }
        box.addView(mini, new LinearLayout.LayoutParams(dp(60), dp(60)));
        if (label) box.addView(label(f[1]));
        press(box);
        return box;
    }

    private void openFolder(String key, String entry, View from) {
        String[] f = entry.split("\\|", -1);
        FrameLayout shade = new FrameLayout(this);
        shade.setBackgroundColor(0x88000A20);
        shade.setOnClickListener(v -> closeFolder());
        LinearLayout box = column();
        box.setBackground(round(0xE6EAF3FF, 40));
        box.setPadding(dp(12), dp(20), dp(12), dp(8));
        box.setClickable(true);
        TextView t = text(f[1], 22);
        t.setTextColor(0xFF12306B); t.setShadowLayer(0, 0, 0, 0);
        box.addView(t);
        GridLayout g = new GridLayout(this);
        g.setColumnCount(3);
        int i = 0;
        for (String id : f[2].split(",")) {
            App a = find(id);
            if (a == null) continue;
            View v = cell(a, true);
            TextView name = (TextView) ((ViewGroup) v).getChildAt(1);
            name.setTextColor(0xFF12306B); name.setShadowLayer(0, 0, 0, 0);
            v.setOnClickListener(x -> { launch(a, x); closeFolder(); });
            v.setOnLongClickListener(x -> {
                List<String> ids = new ArrayList<>(Arrays.asList(f[2].split(",")));
                ids.remove(a.id);
                List<String> l = saved(key);
                int at = l.indexOf(entry);
                if (ids.isEmpty()) l.remove(at);
                else l.set(at, "F|" + f[1] + "|" + String.join(",", ids));
                closeFolder(); save(key, l); toast("Klasörden çıkarıldı");
                return true;
            });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = dp(96); p.height = dp(108);
            g.addView(v, p);
            pop(v, 80 + 35 * i++);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(g);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, -2);
        gp.topMargin = dp(16);
        box.addView(scroll, gp);
        shade.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        root.addView(shade);
        overlay = shade;
        shade.setAlpha(0); shade.animate().alpha(1).setDuration(200).start();
        box.setScaleX(.3f); box.setScaleY(.3f);
        box.animate().scaleX(1).scaleY(1).setDuration(380)
            .setInterpolator(new OvershootInterpolator(1.1f)).start();
    }

    private void closeFolder() {
        if (overlay == null) return;
        View v = overlay; overlay = null;
        v.animate().alpha(0).scaleX(1.15f).scaleY(1.15f).setDuration(180)
            .withEndAction(() -> root.removeView(v)).start();
    }

    // ---- views and animation ----
    private TextView label(String s) {
        TextView t = text(s, 12);
        t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(dp(4), dp(6), dp(4), 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    private View cell(App a, boolean label) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView img = new ImageView(this);
        img.setImageDrawable(a.icon);
        img.setClipToOutline(true);
        img.setOutlineProvider(new ViewOutlineProvider() {
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * .36f);
            }
        });
        box.addView(img, new LinearLayout.LayoutParams(dp(60), dp(60)));
        if (label) box.addView(label(a.name));
        press(box);
        return box;
    }

    private void press(View v) {
        v.setOnTouchListener((x, e) -> {
            int act = e.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN)
                x.animate().scaleX(.86f).scaleY(.86f).setDuration(90).setStartDelay(0).start();
            else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL)
                x.animate().scaleX(1).scaleY(1).setDuration(350).setStartDelay(0)
                    .setInterpolator(new OvershootInterpolator(3)).start();
            return false;
        });
    }

    private void pop(View v, int delay) {
        v.setAlpha(0); v.setScaleX(.4f); v.setScaleY(.4f); v.setTranslationY(dp(40));
        v.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setStartDelay(delay)
            .setDuration(420).setInterpolator(new OvershootInterpolator(1.4f)).start();
    }

    private void entrance() {
        if (open) return;
        int p = homePager.page();
        if (p < homePager.getChildCount()) {
            ViewGroup col = (ViewGroup) homePager.getChildAt(p);
            for (int i = 0; i < col.getChildCount(); i++) pop(col.getChildAt(i), 60 * i);
        }
        for (int i = 0; i < dock.getChildCount(); i++) pop(dock.getChildAt(i), 180 + 50 * i);
    }

    private void launch(App a, View from) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(a.cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i, ActivityOptions.makeClipRevealAnimation(
                from, 0, 0, from.getWidth(), from.getHeight()).toBundle());
            if (open) root.postDelayed(() -> settle(false), 500);
        } catch (Exception e) { toast("Açılamadı"); }
    }

    // ---- drawer gesture ----
    private boolean drag(MotionEvent e) {
        if (overlay != null) return false;
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            downX = e.getRawX(); downY = e.getRawY(); dragging = false; return false;
        }
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        float range = root.getHeight() * .55f;
        if (act == MotionEvent.ACTION_MOVE) {
            if (!dragging && Math.abs(dy) > dp(16) && Math.abs(dy) > Math.abs(dx) * 1.3f) {
                if (!open && dy > 0) { if (dy > dp(60)) { notifications(); downY = Float.MAX_VALUE / 2; } return false; }
                if (open == (dy > 0)) dragging = true;
            }
            if (dragging) apply(Math.max(0, Math.min(1, (open ? 1 : 0) - dy / range)));
        } else if (dragging && (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL)) {
            dragging = false;
            settle(open ? progress > .8f : progress > .2f);
        }
        return dragging;
    }

    private void apply(float p) {
        progress = p;
        drawer.setVisibility(p > 0 ? View.VISIBLE : View.INVISIBLE);
        drawer.setTranslationY((1 - p) * root.getHeight() * .4f);
        drawer.setAlpha(p);
        page.setAlpha(1 - p);
        page.setScaleX(1 - .12f * p); page.setScaleY(1 - .12f * p);
    }

    private void settle(boolean toOpen) {
        open = toOpen;
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(progress, toOpen ? 1 : 0);
        a.setDuration(360);
        a.setInterpolator(new DecelerateInterpolator(2));
        a.addUpdateListener(x -> apply((float) x.getAnimatedValue()));
        a.start();
        if (!toOpen) {
            search.setText("");
            getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(search.getWindowToken(), 0);
        }
    }

    private void notifications() {
        try {
            Object s = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(s);
        } catch (Exception ignored) {}
    }

    private String dotText(int at, int count) {
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < count; i++) d.append(i == at ? "●  " : "○  ");
        return d.toString().trim();
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(Color.WHITE); t.setGravity(Gravity.CENTER);
        t.setShadowLayer(6, 0, 1, 0x88000000);
        return t;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
