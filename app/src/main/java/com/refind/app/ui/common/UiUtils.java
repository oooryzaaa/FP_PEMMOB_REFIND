package com.refind.app.ui.common;

import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.refind.app.R;
import com.refind.app.data.model.Report;

public final class UiUtils {

    private UiUtils() {
    }

    public static void applyReportBadge(TextView view, String type) {
        if (Report.TYPE_FOUND.equals(type)) {
            view.setText(R.string.badge_found);
            view.setBackgroundResource(R.drawable.bg_badge_found);
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.badge_found_text));
        } else {
            view.setText(R.string.badge_lost);
            view.setBackgroundResource(R.drawable.bg_badge_lost);
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.badge_lost_text));
        }
    }

    public static String reportMeta(Report report) {
        String category = report.getCategory() == null ? "Barang" : report.getCategory();
        String color = report.getColor() == null || report.getColor().isEmpty() ? "" : " · " + report.getColor();
        return category + color;
    }
}
