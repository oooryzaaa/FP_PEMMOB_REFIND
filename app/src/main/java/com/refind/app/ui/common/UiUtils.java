package com.refind.app.ui.common;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;

import com.refind.app.R;
import com.refind.app.data.model.Report;

public final class UiUtils {

    private UiUtils() {
    }

    /** Report type badge (DESIGN.md 2): Hilang = error colors, Temuan = active colors. */
    public static void applyReportBadge(TextView view, String type) {
        if (Report.TYPE_FOUND.equals(type)) {
            applyChip(view, R.string.badge_found, R.drawable.bg_chip_active,
                    R.color.status_active_text, R.drawable.ic_check);
        } else {
            applyChip(view, R.string.badge_lost, R.drawable.bg_chip_error,
                    R.color.status_error_text, R.drawable.ic_search);
        }
    }

    /** Report status chip (DESIGN.md 2 + 5.6) for the Firestore status value. */
    public static void applyStatusChip(TextView view, String status) {
        if (Report.STATUS_MATCHED.equals(status)) {
            applyChip(view, R.string.status_matched, R.drawable.bg_chip_matched,
                    R.color.status_matched_text, R.drawable.ic_sparkle);
        } else if (Report.STATUS_CLAIMED.equals(status)) {
            applyChip(view, R.string.status_claimed, R.drawable.bg_chip_claimed,
                    R.color.status_claimed_text, R.drawable.ic_fingerprint);
        } else if (Report.STATUS_RETURNED.equals(status)) {
            applyChip(view, R.string.status_returned, R.drawable.bg_chip_returned,
                    R.color.status_returned_text, R.drawable.ic_check);
        } else if (Report.STATUS_CLOSED.equals(status)) {
            applyChip(view, R.string.status_closed, R.drawable.bg_chip_error,
                    R.color.status_error_text, R.drawable.ic_error);
        } else if (Report.STATUS_EXPIRED.equals(status)) {
            applyChip(view, R.string.status_expired, R.drawable.bg_chip_error,
                    R.color.status_error_text, R.drawable.ic_error);
        } else if (Report.STATUS_CANCELLED.equals(status)) {
            applyChip(view, R.string.status_cancelled, R.drawable.bg_chip_error,
                    R.color.status_error_text, R.drawable.ic_close);
        } else {
            applyChip(view, R.string.status_active, R.drawable.bg_chip_active,
                    R.color.status_active_text, R.drawable.ic_clock);
        }
    }

    private static void applyChip(TextView view, @StringRes int label, @DrawableRes int background,
                                  @ColorRes int textColor, @DrawableRes int icon) {
        int color = ContextCompat.getColor(view.getContext(), textColor);
        view.setText(label);
        view.setBackgroundResource(background);
        view.setTextColor(color);
        Drawable start = ContextCompat.getDrawable(view.getContext(), icon);
        if (start != null) {
            int size = view.getResources().getDimensionPixelSize(R.dimen.chip_icon_size);
            start = start.mutate();
            start.setBounds(0, 0, size, size);
        }
        view.setCompoundDrawablesRelative(start, null, null, null);
        TextViewCompat.setCompoundDrawableTintList(view, ColorStateList.valueOf(color));
    }

    public static String reportMeta(Report report) {
        String category = report.getCategory() == null ? "Barang" : report.getCategory();
        String color = report.getColor() == null || report.getColor().isEmpty() ? "" : " · " + report.getColor();
        return category + color;
    }
}
