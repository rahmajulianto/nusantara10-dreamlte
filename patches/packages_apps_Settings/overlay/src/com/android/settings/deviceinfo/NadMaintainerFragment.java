package com.android.settings.deviceinfo;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SELinux;
import android.os.SystemProperties;
import android.system.Os;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.TextView;
import android.widget.Toast;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.du.Changelog;

public class NadMaintainerFragment extends SettingsPreferenceFragment {

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.DEVICEINFO;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        final View root = inflater.inflate(R.layout.nad_maintainer_screen, container, false);
        final Context ctx = getContext();
        if (ctx == null) {
            return root;
        }

        final Activity activity = getActivity();
        if (activity != null) {
            activity.setTitle(R.string.nad_about_maintainer_title);
        }

        final View heroCard = root.findViewById(R.id.nad_maint_hero_card);
        if (heroCard != null) {
            final float radiusPx = TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, 26f, ctx.getResources().getDisplayMetrics());
            heroCard.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
                }
            });
            heroCard.setClipToOutline(true);
        }

        final String handle = getPropOr("ro.nad.maintainer",
                ctx.getString(R.string.nad_maintainer_handle_default));
        final String model = TextUtils.isEmpty(Build.MODEL) ? "SM-G950F" : Build.MODEL;
        final String kernelRel = getKernelRelease();
        final String selinux = SELinux.isSELinuxEnforced() ? "Enforcing" : "Permissive";
        final String buildType = capitalize(TextUtils.isEmpty(Build.TYPE) ? "user" : Build.TYPE);
        final String buildTags = TextUtils.isEmpty(Build.TAGS) ? "release-keys" : Build.TAGS;

        final TextView handleView = root.findViewById(R.id.nad_maint_handle);
        if (handleView != null) {
            handleView.setText(handle);
        }

        final TextView subtitleView = root.findViewById(R.id.nad_maint_subtitle);
        if (subtitleView != null) {
            subtitleView.setText("Device Maintainer \u2022 Solo Raya \u2022 " + model);
        }

        final TextView deviceVal = root.findViewById(R.id.nad_maint_device_val);
        if (deviceVal != null) {
            deviceVal.setText(model);
        }

        final TextView romVal = root.findViewById(R.id.nad_maint_rom_val);
        if (romVal != null) {
            romVal.setText("Nusantara 10 LTS");
        }

        final String kernelSummary = kernelRel + " \u2022 BakaSU \u2022 SUSFS v2.4.0 \u2022 9-in-1";
        final TextView kernelVal = root.findViewById(R.id.nad_maint_kernel_val);
        if (kernelVal != null) {
            kernelVal.setText(kernelSummary);
        }

        final String profileSummary = "Pure Vanilla \u2022 " + buildType + " \u2022 "
                + selinux + " \u2022 " + buildTags;
        final TextView profileVal = root.findViewById(R.id.nad_maint_profile_val);
        if (profileVal != null) {
            profileVal.setText(profileSummary);
        }

        final View.OnClickListener openTelegram = v -> {
            final String url = ctx.getString(R.string.nad_maintainer_telegram_url);
            try {
                final Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (ActivityNotFoundException e) {
                copyText(ctx, "Telegram", url, R.string.nad_maintainer_copied_telegram);
            }
        };

        final View ctaTelegram = root.findViewById(R.id.nad_maint_cta_telegram);
        if (ctaTelegram != null) {
            ctaTelegram.setOnClickListener(openTelegram);
        }
        final View rowTelegram = root.findViewById(R.id.nad_maint_row_telegram);
        if (rowTelegram != null) {
            rowTelegram.setOnClickListener(openTelegram);
        }

        final View rowKernel = root.findViewById(R.id.nad_maint_row_kernel);
        if (rowKernel != null) {
            rowKernel.setOnClickListener(v -> copyText(
                    ctx, "Kernel & Stack", kernelSummary, R.string.nad_maintainer_copied_kernel));
        }

        final View rowProfile = root.findViewById(R.id.nad_maint_row_profile);
        if (rowProfile != null) {
            rowProfile.setOnClickListener(v -> copyText(
                    ctx, "Build Fingerprint", Build.FINGERPRINT, R.string.nad_maintainer_copied_profile));
        }

        final View rowChangelog = root.findViewById(R.id.nad_maint_row_changelog);
        if (rowChangelog != null) {
            rowChangelog.setOnClickListener(v -> new SubSettingLauncher(ctx)
                    .setDestination(Changelog.class.getName())
                    .setTitleRes(R.string.changelog_title)
                    .setSourceMetricsCategory(getMetricsCategory())
                    .launch());
        }

        return root;
    }

    private static String getPropOr(String key, String fallback) {
        try {
            final String val = SystemProperties.get(key, "");
            return TextUtils.isEmpty(val) ? fallback : val;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static String getKernelRelease() {
        try {
            final String rel = Os.uname().release;
            return TextUtils.isEmpty(rel) ? "4.4.111" : rel;
        } catch (Throwable ignored) {
            return "4.4.111";
        }
    }

    private static String capitalize(String s) {
        if (TextUtils.isEmpty(s)) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static void copyText(Context ctx, String label, String text, int toastRes) {
        final ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
        }
        Toast.makeText(ctx, toastRes, Toast.LENGTH_SHORT).show();
    }
}
