package com.android.settings.deviceinfo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Point;
import android.os.Build;
import android.os.Environment;
import android.os.SELinux;
import android.os.StatFs;
import android.os.SystemProperties;
import android.system.Os;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.core.SubSettingLauncher;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Full Java backport of Nusantara 12.1 NadFirmwareView interactive cards & bottom-sheet dialogs
 * adapted cleanly for Android 10 (API 29) with strict null-safety and no API 31+ dependencies.
 */
public class NadAboutHeaderPreference extends Preference {

    private static final String POWER_PROFILE_CLASS = "com.android.internal.os.PowerProfile";

    public NadAboutHeaderPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.nad_about_header);
        setSelectable(false);
    }

    private static String getPropOr(String key, String fallback) {
        try {
            String val = SystemProperties.get(key, "");
            return TextUtils.isEmpty(val) ? fallback : val;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static Map<String, String> getCpuInfoMap() {
        Map<String, String> map = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(new File("/proc/cpuinfo")))) {
            String line;
            while ((line = br.readLine()) != null) {
                int idx = line.indexOf(':');
                if (idx > 0 && idx + 1 < line.length()) {
                    String k = line.substring(0, idx).trim();
                    String v = line.substring(idx + 1).trim();
                    if (!k.isEmpty() && !v.isEmpty() && !map.containsKey(k)) {
                        map.put(k, v);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    private static String getScreenRes(Context context) {
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return "1440 x 2960";
            Display display = wm.getDefaultDisplay();
            Point realSize = new Point();
            display.getRealSize(realSize);
            return realSize.x + " x " + realSize.y;
        } catch (Throwable ignored) {
            return "1440 x 2960";
        }
    }

    private static String getDisplayInches(Context context) {
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return "5.80";
            Display display = wm.getDefaultDisplay();
            Point realSize = new Point();
            display.getRealSize(realSize);
            DisplayMetrics dm = new DisplayMetrics();
            display.getRealMetrics(dm);
            if (dm.xdpi <= 0 || dm.ydpi <= 0) return "5.80";
            double x = Math.pow(realSize.x / dm.xdpi, 2);
            double y = Math.pow(realSize.y / dm.ydpi, 2);
            return String.format(Locale.US, "%.2f", Math.sqrt(x + y));
        } catch (Throwable ignored) {
            return "5.80";
        }
    }

    private static String getTotalRAM() {
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/meminfo"), 4096)) {
            String line = br.readLine();
            if (line != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 2) {
                    double kb = Double.parseDouble(parts[1]);
                    int gb = (int) Math.ceil(kb / (1024.0 * 1024.0));
                    if (gb > 0) return gb + "GB";
                }
            }
        } catch (Throwable ignored) {
        }
        return "4GB";
    }

    private static String getTotalROM() {
        try {
            File path = Environment.getDataDirectory();
            StatFs stat = new StatFs(path.getPath());
            double totalGb = ((double) stat.getBlockCountLong() * stat.getBlockSizeLong()) / 1073741824.0;
            int rounded = (int) Math.round(totalGb);
            if (rounded <= 16) return "16GB";
            if (rounded <= 32) return "32GB";
            if (rounded <= 64) return "64GB";
            if (rounded <= 128) return "128GB";
            if (rounded <= 256) return "256GB";
            if (rounded <= 512) return "512GB";
            return "512GB+";
        } catch (Throwable ignored) {
            return "64GB";
        }
    }

    private static String getBatteryCapacity(Context context) {
        try {
            Class<?> cls = Class.forName(POWER_PROFILE_CLASS);
            Object profile = cls.getConstructor(Context.class).newInstance(context);
            Object val = cls.getMethod("getAveragePower", String.class).invoke(profile, "battery.capacity");
            if (val instanceof Double) {
                int mah = (int) Math.round((Double) val);
                if (mah > 0) return mah + " mAh";
            }
        } catch (Throwable ignored) {
        }
        return "3000 mAh";
    }

    private static Dialog createBottomSheetDialog(Context context, int layoutRes) {
        Dialog dialog = new Dialog(context, R.style.NadCustomDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setCancelable(true);
        dialog.setContentView(layoutRes);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setGravity(Gravity.BOTTOM);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.6f);
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    private void showVersionDialog(Context context) {
        try {
            Dialog dialog = createBottomSheetDialog(context, R.layout.nad_version_dialog);
            TextView tvVer = dialog.findViewById(R.id.dialog_nad_version);
            TextView tvDate = dialog.findViewById(R.id.dialog_build_date);
            TextView tvCode = dialog.findViewById(R.id.dialog_nad_codename);
            ImageView logo = dialog.findViewById(R.id.goNad);

            String nadVer = getPropOr("ro.nad.build.version", "EOL");
            String nadType = getPropOr("ro.nad.build.type", "LTS");
            String nadCode = getPropOr("ro.nad.build_codename", "FINAL");
            String buildDate = getPropOr("ro.nad.build.date", getPropOr("ro.build.date", "Unknown"));

            if (tvVer != null) tvVer.setText("v" + nadVer + " • " + nadType + " (Android " + Build.VERSION.RELEASE + ")");
            if (tvDate != null) tvDate.setText(buildDate);
            if (tvCode != null) tvCode.setText(nadCode);

            if (logo != null) {
                logo.setOnClickListener(v -> {
                    ValueAnimator anim = ValueAnimator.ofObject(
                            new ArgbEvaluator(),
                            Color.LTGRAY, Color.BLUE, Color.CYAN, Color.GREEN, Color.MAGENTA, Color.RED);
                    anim.setDuration(3000);
                    anim.addUpdateListener(a -> logo.setColorFilter((Integer) a.getAnimatedValue()));
                    anim.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            logo.clearColorFilter();
                        }
                    });
                    anim.start();
                });
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private void showHardwareDialog(Context context) {
        try {
            Dialog dialog = createBottomSheetDialog(context, R.layout.nad_cpu_layout);
            Map<String, String> cpuMap = getCpuInfoMap();
            String hw = cpuMap.get("Hardware");
            if (TextUtils.isEmpty(hw)) hw = "Samsung Exynos 8895";
            String proc = cpuMap.get("Processor");
            if (TextUtils.isEmpty(proc)) {
                String abi = (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0)
                        ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";
                proc = "ARMv8 Octa-core (" + abi + ")";
            }

            TextView tvDev = dialog.findViewById(R.id.device_codename);
            TextView tvCpu = dialog.findViewById(R.id.cpu_info);
            TextView tvProc = dialog.findViewById(R.id.proc_info);
            TextView tvScreen = dialog.findViewById(R.id.screen_info);
            TextView tvMem = dialog.findViewById(R.id.memory_info);
            TextView tvBatt = dialog.findViewById(R.id.batt_info);

            if (tvDev != null) tvDev.setText(Build.MODEL + " (" + Build.DEVICE + ")");
            if (tvCpu != null) tvCpu.setText(hw);
            if (tvProc != null) tvProc.setText(proc);
            if (tvScreen != null) tvScreen.setText(getScreenRes(context) + " px / " + getDisplayInches(context) + "\"");
            if (tvMem != null) tvMem.setText(getTotalRAM() + " RAM / " + getTotalROM() + " ROM");
            if (tvBatt != null) tvBatt.setText(getBatteryCapacity(context));

            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private void showBuildDialog(Context context) {
        try {
            Dialog dialog = createBottomSheetDialog(context, R.layout.nad_build_dialog);
            TextView tvBuild = dialog.findViewById(R.id.dialog_build_id);
            TextView tvKernel = dialog.findViewById(R.id.dialog_kernel_release);
            TextView tvSe = dialog.findViewById(R.id.dialog_selinux_status);

            if (tvBuild != null) tvBuild.setText(Build.ID + " (" + Build.VERSION.INCREMENTAL + ")");
            if (tvKernel != null) {
                try {
                    tvKernel.setText(Os.uname().release);
                } catch (Throwable ignored) {
                    tvKernel.setText("4.4.111");
                }
            }
            if (tvSe != null) {
                tvSe.setText(SELinux.isSELinuxEnforced() ? "Enforcing" : "Permissive");
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context ctx = getContext();
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);

        TextView ver = (TextView) holder.findViewById(R.id.nad_grid_version);
        if (ver != null) {
            String v = getPropOr("ro.nad.build.version", "EOL");
            String c = getPropOr("ro.nad.build_codename", "FINAL");
            ver.setText("v" + v + " • " + c);
            ver.setSelected(true);
        }

        TextView dev = (TextView) holder.findViewById(R.id.nad_grid_device);
        if (dev != null) {
            dev.setText(getPropOr("ro.nad.maintainer", "@admsoloraya"));
            dev.setSelected(true);
        }

        TextView kernel = (TextView) holder.findViewById(R.id.nad_grid_kernel);
        if (kernel != null) {
            Map<String, String> cpuMap = getCpuInfoMap();
            String hw = cpuMap.get("Hardware");
            if (TextUtils.isEmpty(hw)) {
                kernel.setText("Exynos 8895");
            } else {
                kernel.setText(hw);
            }
            kernel.setSelected(true);
        }

        TextView se = (TextView) holder.findViewById(R.id.nad_grid_selinux);
        if (se != null) {
            se.setText((SELinux.isSELinuxEnforced() ? "Enforcing" : "Permissive") + " • " + Build.ID);
            se.setSelected(true);
        }

        View banner = holder.findViewById(R.id.nad_logo_banner);
        if (banner != null) banner.setOnClickListener(v -> showVersionDialog(ctx));

        View cardVer = holder.findViewById(R.id.nad_card_version);
        if (cardVer != null) cardVer.setOnClickListener(v -> showVersionDialog(ctx));

        View cardDev = holder.findViewById(R.id.nad_card_device);
        if (cardDev != null) cardDev.setOnClickListener(v -> new SubSettingLauncher(ctx)
                .setDestination(NadMaintainerFragment.class.getName())
                .setTitleRes(R.string.nad_about_maintainer_title)
                .setSourceMetricsCategory(MetricsProto.MetricsEvent.DEVICEINFO)
                .launch());

        View cardKernel = holder.findViewById(R.id.nad_card_kernel);
        if (cardKernel != null) cardKernel.setOnClickListener(v -> showHardwareDialog(ctx));

        View cardSe = holder.findViewById(R.id.nad_card_selinux);
        if (cardSe != null) cardSe.setOnClickListener(v -> showBuildDialog(ctx));
    }
}
