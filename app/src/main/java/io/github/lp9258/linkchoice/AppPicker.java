package io.github.lp9258.linkchoice;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

final class AppPicker {
    private static final class Entry {
        final ApplicationInfo app;
        final String label, search;

        Entry(ApplicationInfo app, PackageManager pm) {
            this.app = app;
            label = app.loadLabel(pm).toString();
            search = (label + "\n" + app.packageName).toLowerCase(Locale.ROOT);
        }
    }

    static void watch(EditText field, Consumer<String> listener) {
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                listener.accept(s.toString());
            }
            public void afterTextChanged(Editable s) { }
        });
    }

    static void show(MainActivity activity, String selected, Consumer<String> choose) {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(activity, 18), dp(activity, 8), dp(activity, 18), 0);
        panel.setFocusableInTouchMode(true);
        EditText search = new EditText(activity);
        search.setSingleLine();
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setHint(RuleBook.t("搜索应用名称或包名","Search by app name or package"));
        search.setContentDescription(RuleBook.t("搜索应用名称或包名","Search by app name or package"));
        activity.styleSearch(search);
        panel.addView(search, -1, -2);
        TextView empty = new TextView(activity);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, dp(activity, 16), 0, dp(activity, 16));
        empty.setText(RuleBook.t("正在读取应用…","Loading apps…"));
        panel.addView(empty, -1, -2);
        ListView list = new ListView(activity);
        list.setDividerHeight(0);
        panel.addView(list, new LinearLayout.LayoutParams(-1, -2, 1));
        list.setEmptyView(empty);
        Rows rows = new Rows(activity, selected);
        list.setAdapter(rows);
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(RuleBook.t("选择目标应用","Choose target app"))
                .setView(panel).setNegativeButton(RuleBook.t("取消","Cancel"), null).create();
        list.setOnItemClickListener((parent, view, position, id) -> {
            String pkg = rows.getItem(position).app.packageName;
            dialog.dismiss();
            choose.accept(pkg);
        });
        watch(search, query -> {
            rows.filter(query);
            list.setSelection(0);
        });
        dialog.show();
        activity.styleDialog(dialog);
        Thread load = new Thread(() -> {
            PackageManager pm = activity.getPackageManager();
            List<Entry> entries = new ArrayList<>();
            Set<String> added = new HashSet<>();
            for (ResolveInfo info : pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                if (Thread.currentThread().isInterrupted()) return;
                ApplicationInfo app = info.activityInfo.applicationInfo;
                if (!activity.getPackageName().equals(app.packageName) && added.add(app.packageName))
                    entries.add(new Entry(app, pm));
            }
            Collator collator = Collator.getInstance();
            entries.sort((left, right) -> collator.compare(left.label, right.label));
            activity.runOnUiThread(() -> {
                if (!dialog.isShowing() || activity.isDestroyed()) return;
                empty.setText(entries.isEmpty() ? RuleBook.t("没有可列出的应用，可返回手动填包名","No apps found. Enter a package manually.") : RuleBook.t("没有匹配的应用","No matching apps"));
                rows.all = entries;
                rows.filter(search.getText().toString());
            });
        }, "LinkChoice app picker");
        dialog.setOnDismissListener(ignored -> load.interrupt());
        load.start();
    }

    private static final class Row extends LinearLayout {
        final ImageView icon;
        final TextView label, pkg;
        Row(Context ctx) {
            super(ctx);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(ctx, 60));
            setPadding(dp(ctx, 4), dp(ctx, 5), dp(ctx, 4), dp(ctx, 5));
            icon = new ImageView(ctx);
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(icon, dp(ctx, 38), dp(ctx, 38));
            LinearLayout labels = new LinearLayout(ctx);
            labels.setOrientation(VERTICAL);
            labels.setPadding(dp(ctx, 12), 0, 0, 0);
            label = new TextView(ctx);
            label.setTextSize(16);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            pkg = new TextView(ctx);
            pkg.setTextSize(13);
            for (TextView text : new TextView[]{label, pkg}) {
                text.setSingleLine();
                text.setEllipsize(TextUtils.TruncateAt.END);
                labels.addView(text);
            }
            addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }

    private static final class Rows extends BaseAdapter {
        private final Context ctx;
        private final String selected;
        private final LruCache<String, Drawable.ConstantState> icons = new LruCache<>(48);
        private final List<Entry> visible = new ArrayList<>();
        List<Entry> all = new ArrayList<>();

        Rows(Context ctx, String selected) { this.ctx = ctx; this.selected = selected; }
        void filter(String query) {
            String token = query.trim().toLowerCase(Locale.ROOT);
            visible.clear();
            for (Entry entry : all) if (entry.search.contains(token)) visible.add(entry);
            notifyDataSetChanged();
        }
        @Override public int getCount() { return visible.size(); }
        @Override public Entry getItem(int index) { return visible.get(index); }
        @Override public long getItemId(int index) { return index; }
        @Override public View getView(int index, View recycled, ViewGroup parent) {
            Row row = recycled instanceof Row ? (Row) recycled : new Row(ctx);
            Entry entry = getItem(index);
            row.label.setText(entry.label);
            row.pkg.setText(entry.app.packageName);
            row.setSelected(entry.app.packageName.equals(selected));
            Drawable.ConstantState cached = icons.get(entry.app.packageName);
            Drawable icon = cached == null ? entry.app.loadIcon(ctx.getPackageManager()) : cached.newDrawable(ctx.getResources());
            if (cached == null && icon.getConstantState() != null) icons.put(entry.app.packageName, icon.getConstantState());
            row.icon.setImageDrawable(icon);
            return row;
        }
    }

    private static int dp(Context ctx, int value) {
        return Math.round(ctx.getResources().getDisplayMetrics().density * value);
    }
}
