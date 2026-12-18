package com.android.settings.dashboard;

import android.app.settings.SettingsEnums;
import android.content.Context;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.deviceinfo.aboutphone.MyDeviceInfoFragment;
import com.android.settings.system.SystemDashboardFragment;
import com.dirtyunicorns.tweaks.DirtyTweaks;

public class NadTopMenuPreference extends Preference {
    public NadTopMenuPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.nad_top_menu);
        setSelectable(false);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Context ctx = getContext();
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);

        View wings = holder.findViewById(R.id.nad_wings_card);
        if (wings != null) {
            wings.setOnClickListener(v -> new SubSettingLauncher(ctx)
                    .setDestination(DirtyTweaks.class.getName())
                    .setTitleRes(R.string.dirtytweaks_title)
                    .setSourceMetricsCategory(SettingsEnums.SETTINGS_HOMEPAGE)
                    .launch());
        }

        View about = holder.findViewById(R.id.nad_about_card);
        if (about != null) {
            about.setOnClickListener(v -> new SubSettingLauncher(ctx)
                    .setDestination(MyDeviceInfoFragment.class.getName())
                    .setTitleRes(R.string.about_settings)
                    .setSourceMetricsCategory(SettingsEnums.SETTINGS_HOMEPAGE)
                    .launch());
        }

        View sys = holder.findViewById(R.id.nad_system_card);
        if (sys != null) {
            sys.setOnClickListener(v -> new SubSettingLauncher(ctx)
                    .setDestination(SystemDashboardFragment.class.getName())
                    .setTitleRes(R.string.header_category_system)
                    .setSourceMetricsCategory(SettingsEnums.SETTINGS_HOMEPAGE)
                    .launch());
        }

        TextView model = (TextView) holder.findViewById(R.id.nad_about_model);
        if (model != null && Build.MODEL != null && !Build.MODEL.isEmpty()) {
            model.setText(Build.MODEL);
        }
    }
}
