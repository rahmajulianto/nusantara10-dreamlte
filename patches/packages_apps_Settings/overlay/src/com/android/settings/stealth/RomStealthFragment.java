package com.android.settings.stealth;

import android.app.Dialog;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.RomStealth;
import android.os.SELinux;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.SwitchPreference;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class RomStealthFragment extends SettingsPreferenceFragment {
    private static final String KEY_HIDE_DEV = "stealth_hide_dev";
    private static final String KEY_HIDE_APPLIST = "stealth_hide_applist";
    private static final String KEY_HIDDEN_PKGS = "stealth_hidden_pkgs";
    private static final String KEY_HIDE_A11Y = "stealth_hide_a11y";
    private static final String KEY_AUTO_ADB = "stealth_auto_adb";
    private static final String KEY_KERNEL_STATUS = "stealth_kernel_status";
    private static final String KEY_TOOLS_STATUS = "stealth_tools_status";

    private static final class AppEntry {
        final String label;
        final String labelLower;
        final String packageName;
        final String packageLower;
        final Drawable icon;

        AppEntry(String label, String packageName, Drawable icon) {
            this.label = label;
            this.labelLower = label.toLowerCase(Locale.ROOT);
            this.packageName = packageName;
            this.packageLower = packageName.toLowerCase(Locale.ROOT);
            this.icon = icon;
        }
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        addPreferencesFromResource(R.xml.rom_stealth_settings);

        bindPicker(KEY_HIDE_DEV, RomStealth.KEY_HIDE_DEV_APPS,
                getString(R.string.rom_stealth_hide_dev_title),
                getString(R.string.rom_stealth_hide_dev_summary), false);
        bindPicker(KEY_HIDE_APPLIST, RomStealth.KEY_HIDE_APP_LIST_APPS,
                getString(R.string.rom_stealth_hide_applist_title),
                getString(R.string.rom_stealth_hide_applist_summary), false);
        bindPicker(KEY_HIDDEN_PKGS, RomStealth.KEY_HIDDEN_PACKAGES,
                getString(R.string.rom_stealth_hidden_pkgs_title),
                getString(R.string.rom_stealth_hidden_pkgs_summary), true);
        bindPicker(KEY_HIDE_A11Y, RomStealth.KEY_HIDE_A11Y_APPS,
                getString(R.string.rom_stealth_hide_a11y_title),
                getString(R.string.rom_stealth_hide_a11y_summary), false);
        bindAutoAdbSwitch();

        refreshSummaries();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSummaries();
    }

    private void bindAutoAdbSwitch() {
        SwitchPreference sw = (SwitchPreference) findPreference(KEY_AUTO_ADB);
        final Context ctx = getPrefContext();
        if (sw == null || ctx == null) return;
        boolean enabled = Settings.Secure.getInt(
                ctx.getContentResolver(), RomStealth.KEY_AUTO_ADB, 1) == 1;
        sw.setChecked(enabled);
        sw.setOnPreferenceChangeListener((preference, newValue) -> {
            boolean on = Boolean.TRUE.equals(newValue);
            Settings.Secure.putInt(ctx.getContentResolver(), RomStealth.KEY_AUTO_ADB, on ? 1 : 0);
            if (on) {
                Settings.Global.putInt(ctx.getContentResolver(), Settings.Global.ADB_ENABLED, 1);
            }
            return true;
        });
    }

    private void bindPicker(final String prefKey, final String secureKey,
            final String dialogTitle, final String dialogSubtitle,
            final boolean includeSystemNonCore) {
        Preference pref = findPreference(prefKey);
        if (pref == null) return;
        pref.setOnPreferenceClickListener(preference -> {
            showAppPickerDialog(secureKey, dialogTitle, dialogSubtitle, includeSystemNonCore);
            return true;
        });
    }

    private void showAppPickerDialog(final String secureKey, final String title,
            final String subtitle, final boolean includeSystemNonCore) {
        final Context ctx = getPrefContext();
        if (ctx == null) return;

        final Set<String> selected = new HashSet<>(RomStealth.parseSet(
                Settings.Secure.getString(ctx.getContentResolver(), secureKey)));

        final Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final View root = LayoutInflater.from(ctx).inflate(
                R.layout.nad_stealth_app_picker_dialog, null);
        dialog.setContentView(root);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);

        final DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        final int sheetHeight = (dm != null && dm.heightPixels > 0)
                ? (int) (dm.heightPixels * 0.78f)
                : ViewGroup.LayoutParams.WRAP_CONTENT;

        final Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, sheetHeight);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.gravity = Gravity.BOTTOM;
            lp.dimAmount = 0.55f;
            window.setAttributes(lp);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }

        final TextView titleView = root.findViewById(R.id.stealth_dialog_title);
        final TextView subtitleView = root.findViewById(R.id.stealth_dialog_subtitle);
        final TextView countChip = root.findViewById(R.id.stealth_dialog_count_chip);
        final EditText searchInput = root.findViewById(R.id.stealth_dialog_search);
        final ImageView searchClear = root.findViewById(R.id.stealth_dialog_search_clear);
        final TextView listMeta = root.findViewById(R.id.stealth_dialog_list_meta);
        final TextView clearAllBtn = root.findViewById(R.id.stealth_dialog_clear_all);
        final ListView listView = root.findViewById(R.id.stealth_dialog_list);
        final View loadingView = root.findViewById(R.id.stealth_dialog_loading);
        final View emptyView = root.findViewById(R.id.stealth_dialog_empty);
        final TextView emptyText = root.findViewById(R.id.stealth_dialog_empty_text);
        final TextView cancelBtn = root.findViewById(R.id.stealth_dialog_cancel);
        final TextView saveBtn = root.findViewById(R.id.stealth_dialog_save);

        titleView.setText(title);
        subtitleView.setText(subtitle);

        final List<AppEntry> allEntries = new ArrayList<>();
        final List<AppEntry> filteredEntries = new ArrayList<>();
        final LayoutInflater inflater = LayoutInflater.from(ctx);

        final Runnable updateSelectionChrome = () -> {
            int n = selected.size();
            countChip.setText(n + " selected");
            saveBtn.setText(n > 0 ? ("Save (" + n + ")") : "Save");
            clearAllBtn.setEnabled(n > 0);
            clearAllBtn.setAlpha(n > 0 ? 1.0f : 0.38f);
        };
        updateSelectionChrome.run();

        final BaseAdapter adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return filteredEntries.size();
            }

            @Override
            public AppEntry getItem(int position) {
                return filteredEntries.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView;
                ViewHolder holder;
                if (row == null) {
                    row = inflater.inflate(R.layout.nad_stealth_app_row, parent, false);
                    holder = new ViewHolder(row);
                    row.setTag(holder);
                } else {
                    holder = (ViewHolder) row.getTag();
                }

                AppEntry entry = filteredEntries.get(position);
                boolean isSelected = selected.contains(entry.packageName);
                holder.icon.setImageDrawable(entry.icon);
                holder.label.setText(entry.label);
                holder.pkg.setText(entry.packageName);
                holder.check.setChecked(isSelected);
                holder.root.setBackgroundResource(isSelected
                        ? R.drawable.nad_stealth_row_selected_bg
                        : R.drawable.nad_stealth_row_bg);
                return row;
            }
        };
        listView.setAdapter(adapter);

        final Runnable applyFilter = () -> {
            String rawQuery = searchInput.getText() != null
                    ? searchInput.getText().toString().trim() : "";
            String q = rawQuery.toLowerCase(Locale.ROOT);
            searchClear.setVisibility(rawQuery.isEmpty() ? View.GONE : View.VISIBLE);

            filteredEntries.clear();
            for (AppEntry e : allEntries) {
                if (q.isEmpty() || e.labelLower.contains(q) || e.packageLower.contains(q)) {
                    filteredEntries.add(e);
                }
            }
            adapter.notifyDataSetChanged();

            if (loadingView.getVisibility() == View.VISIBLE) {
                return;
            }
            if (filteredEntries.isEmpty()) {
                listView.setVisibility(View.GONE);
                emptyView.setVisibility(View.VISIBLE);
                if (allEntries.isEmpty()) {
                    emptyText.setText("No eligible apps installed on this device.");
                    listMeta.setText("0 apps");
                } else {
                    emptyText.setText("No apps matching '" + rawQuery + "'.");
                    listMeta.setText("0 of " + allEntries.size() + " apps");
                }
            } else {
                emptyView.setVisibility(View.GONE);
                listView.setVisibility(View.VISIBLE);
                if (q.isEmpty()) {
                    listMeta.setText(filteredEntries.size() + " apps");
                } else {
                    listMeta.setText(filteredEntries.size() + " of " + allEntries.size() + " matching");
                }
            }
        };

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= filteredEntries.size()) return;
            AppEntry entry = filteredEntries.get(position);
            if (selected.contains(entry.packageName)) {
                selected.remove(entry.packageName);
            } else {
                selected.add(entry.packageName);
            }
            updateSelectionChrome.run();
            adapter.notifyDataSetChanged();
        });

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter.run();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        searchClear.setOnClickListener(v -> searchInput.setText(""));

        clearAllBtn.setOnClickListener(v -> {
            if (selected.isEmpty()) return;
            selected.clear();
            updateSelectionChrome.run();
            adapter.notifyDataSetChanged();
        });

        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        saveBtn.setOnClickListener(v -> {
            Settings.Secure.putString(ctx.getContentResolver(),
                    secureKey, RomStealth.serializeSet(selected));
            refreshSummaries();
            dialog.dismiss();
        });

        final AtomicBoolean dismissed = new AtomicBoolean(false);
        dialog.setOnDismissListener(d -> dismissed.set(true));
        dialog.show();

        final PackageManager pm = ctx.getPackageManager();
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            List<ApplicationInfo> installed = pm.getInstalledApplications(0);
            List<AppEntry> loaded = new ArrayList<>();
            for (ApplicationInfo ai : installed) {
                if (dismissed.get()) return;
                if (ai.packageName == null) continue;
                if ("android".equals(ai.packageName) || "com.android.settings".equals(ai.packageName)) {
                    continue;
                }
                boolean isSystem = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (!isSystem || selected.contains(ai.packageName)
                        || (includeSystemNonCore && ai.uid >= 10000)) {
                    CharSequence labelCs = pm.getApplicationLabel(ai);
                    String label = labelCs != null ? labelCs.toString() : ai.packageName;
                    Drawable icon;
                    try {
                        icon = pm.getApplicationIcon(ai);
                    } catch (Exception e) {
                        icon = pm.getDefaultActivityIcon();
                    }
                    loaded.add(new AppEntry(label, ai.packageName, icon));
                }
            }
            Collections.sort(loaded, (a, b) -> {
                boolean aSel = selected.contains(a.packageName);
                boolean bSel = selected.contains(b.packageName);
                if (aSel != bSel) return aSel ? -1 : 1;
                int cmp = a.label.compareToIgnoreCase(b.label);
                return cmp != 0 ? cmp : a.packageName.compareToIgnoreCase(b.packageName);
            });

            mainHandler.post(() -> {
                if (dismissed.get() || !dialog.isShowing()) return;
                allEntries.clear();
                allEntries.addAll(loaded);
                loadingView.setVisibility(View.GONE);
                applyFilter.run();
            });
        }, "RomStealthAppLoader").start();
    }

    private static final class ViewHolder {
        final View root;
        final ImageView icon;
        final TextView label;
        final TextView pkg;
        final CheckBox check;

        ViewHolder(View v) {
            root = v.findViewById(R.id.stealth_app_row_root);
            icon = v.findViewById(R.id.stealth_app_icon);
            label = v.findViewById(R.id.stealth_app_label);
            pkg = v.findViewById(R.id.stealth_app_pkg);
            check = v.findViewById(R.id.stealth_app_check);
        }
    }

    private void refreshSummaries() {
        final Context ctx = getPrefContext();
        if (ctx == null) return;

        updateCountSummary(KEY_HIDE_DEV, RomStealth.KEY_HIDE_DEV_APPS,
                getString(R.string.rom_stealth_hide_dev_summary));
        updateCountSummary(KEY_HIDE_APPLIST, RomStealth.KEY_HIDE_APP_LIST_APPS,
                getString(R.string.rom_stealth_hide_applist_summary));
        updateCountSummary(KEY_HIDDEN_PKGS, RomStealth.KEY_HIDDEN_PACKAGES,
                getString(R.string.rom_stealth_hidden_pkgs_summary));
        updateCountSummary(KEY_HIDE_A11Y, RomStealth.KEY_HIDE_A11Y_APPS,
                getString(R.string.rom_stealth_hide_a11y_summary));

        Preference kPref = findPreference(KEY_KERNEL_STATUS);
        if (kPref != null) {
            String se = SELinux.isSELinuxEnforced() ? "Enforcing" : "Permissive";
            kPref.setSummary("SELinux " + se + " | SUSFS + Bionic Prop Stealth | Native Attestation (TrickyStore-ready)");
        }

        Preference tPref = findPreference(KEY_TOOLS_STATUS);
        if (tPref != null) {
            boolean hasKinj = new File("/dev/kinjector").exists();
            boolean hasBin = new File("/system/bin/kinjector").exists();
            boolean hasFrida = new File("/system/bin/ufrida-server").exists();
            tPref.setSummary((hasKinj ? "/dev/kinjector active" : "/dev/kinjector absent")
                    + (hasBin ? " | kinjector CLI" : "")
                    + (hasFrida ? " | ufrida-server" : ""));
        }
    }

    private void updateCountSummary(String prefKey, String secureKey, String emptySummary) {
        Preference pref = findPreference(prefKey);
        final Context ctx = getPrefContext();
        if (pref == null || ctx == null) return;
        Set<String> set = RomStealth.parseSet(
                Settings.Secure.getString(ctx.getContentResolver(), secureKey));
        if (set.isEmpty()) {
            pref.setSummary(emptySummary);
        } else {
            pref.setSummary(set.size() + " app(s) selected");
        }
    }
}
