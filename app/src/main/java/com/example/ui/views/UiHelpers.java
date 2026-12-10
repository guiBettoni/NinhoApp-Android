package com.example.ui.views;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.domain.MedicationService.MedicationDailySchedule;
import com.example.domain.TimeUtils;
import com.example.model.BabyEvent;
import com.example.model.MedicationConfig;
import com.example.model.MedicationFrequency;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

public final class UiHelpers {
    private UiHelpers() {}

    public interface MedicationCardCallbacks {
        void onGiveDose(MedicationConfig med, int doseNumber);
        void onEditMedication(MedicationConfig med);
    }

    public static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static void applyRoundedBg(View view, @ColorRes int colorRes, float cornerDp) {
        Context ctx = view.getContext();
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(cornerDp * ctx.getResources().getDisplayMetrics().density);
        gd.setColor(ContextCompat.getColor(ctx, colorRes));
        view.setBackground(gd);
    }

    public static void expandBottomSheet(@Nullable android.app.Dialog dialog) {
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetDialog bsd = (BottomSheetDialog) dialog;
            View sheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        }
    }

    public static void showBottomSheetSafely(
            @Nullable androidx.fragment.app.FragmentManager fm,
            @NonNull com.google.android.material.bottomsheet.BottomSheetDialogFragment sheet,
            @NonNull String tag
    ) {
        if (fm == null || fm.isDestroyed() || fm.isStateSaved()) return;
        if (fm.findFragmentByTag(tag) != null) return;
        sheet.show(fm, tag);
    }

    /**
     * Constrains content column width to max 600dp dynamically across rotation, foldables, and multi-window resizes.
     */
    public static void applyAdaptiveMaxWidth(View column) {
        if (column == null) return;
        View parent = (View) column.getParent();
        if (parent == null) return;

        Runnable adjust = () -> {
            int maxPx = dp(column.getContext(), 600);
            int avail = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            if (avail <= 0) return;
            ViewGroup.LayoutParams lp = column.getLayoutParams();
            int target = Math.min(avail, maxPx);
            if (lp.width != target) {
                lp.width = target;
                column.setLayoutParams(lp);
            }
        };

        parent.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if ((right - left) != (oldRight - oldLeft)) {
                adjust.run();
            }
        });
        column.post(adjust);
    }

    public static MaterialCardView createPillChip(
            Context ctx,
            String label,
            boolean selected,
            @ColorRes int selectedBgColorRes,
            @ColorRes int selectedBorderColorRes,
            View.OnClickListener onClick
    ) {
        MaterialCardView card = new MaterialCardView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(ctx, 48)
        );
        lp.rightMargin = dp(ctx, 8);
        card.setLayoutParams(lp);
        card.setRadius(dp(ctx, 22));
        card.setCardElevation(0f);
        card.setClickable(true);
        card.setFocusable(true);
        card.setMinimumWidth(dp(ctx, 48));
        card.setRippleColor(ColorStateList.valueOf(ContextCompat.getColor(ctx, selectedBgColorRes)));

        if (selected) {
            card.setCardBackgroundColor(ContextCompat.getColor(ctx, selectedBgColorRes));
            card.setStrokeColor(ContextCompat.getColor(ctx, selectedBorderColorRes));
            card.setStrokeWidth(dp(ctx, 2));
        } else {
            card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.nursery_surface));
            card.setStrokeColor(ContextCompat.getColor(ctx, R.color.nursery_surface_border));
            card.setStrokeWidth(dp(ctx, 1));
        }

        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(ctx, 14), 0, dp(ctx, 14), 0);
        tv.setTextColor(ContextCompat.getColor(ctx,
                selected ? R.color.nursery_text_primary : R.color.nursery_text_secondary));
        tv.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        card.addView(tv, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        card.setOnClickListener(onClick);
        return card;
    }

    public static MaterialCardView createEqualPillChip(
            Context ctx,
            String label,
            boolean selected,
            @ColorRes int selectedBgColorRes,
            @ColorRes int selectedBorderColorRes,
            View.OnClickListener onClick
    ) {
        MaterialCardView card = createPillChip(ctx, label, selected, selectedBgColorRes, selectedBorderColorRes, onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(ctx, 48), 1f);
        lp.rightMargin = dp(ctx, 6);
        card.setLayoutParams(lp);
        View child = card.getChildAt(0);
        if (child != null) {
            child.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }
        return card;
    }

    public static String computeMedScheduleSignature(List<MedicationDailySchedule> schedules) {
        StringBuilder sb = new StringBuilder();
        for (MedicationDailySchedule s : schedules) {
            sb.append(s.med.getId()).append('|')
                    .append(s.med.getName()).append('|')
                    .append(s.med.getDosage()).append('|')
                    .append(s.med.getFrequency().getWireName()).append('|')
                    .append(s.med.getIntervalHours()).append('|')
                    .append(s.isLockedForDay).append('|')
                    .append(s.nextDoseNumber).append('|');
            for (BabyEvent ev : s.dosesToday) {
                sb.append(ev.getId()).append(':').append(ev.getTimestamp()).append(':').append(ev.getUpdatedAt()).append(',');
            }
            sb.append(';');
        }
        return sb.toString();
    }

    public static View inflateAndBindMedicationCard(
            LayoutInflater inflater,
            ViewGroup parent,
            MedicationDailySchedule sched,
            long now,
            boolean showEditButton,
            @Nullable MedicationCardCallbacks callbacks
    ) {
        Context ctx = inflater.getContext();
        View card = inflater.inflate(R.layout.item_medication_card, parent, false);

        View dot = card.findViewById(R.id.view_med_dot);
        TextView tvName = card.findViewById(R.id.tv_med_name);
        TextView tvMeta = card.findViewById(R.id.tv_med_meta);
        TextView tvBadge = card.findViewById(R.id.tv_med_freq_badge);
        ImageButton btnEdit = card.findViewById(R.id.btn_med_edit);
        View scrollHistory = card.findViewById(R.id.scroll_med_doses_history);
        LinearLayout historyRow = card.findViewById(R.id.med_doses_history_row);
        LinearLayout actionRow = card.findViewById(R.id.med_action_buttons_row);

        MedicationConfig med = sched.med;
        dot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx,
                sched.isLockedForDay ? R.color.nursery_sage
                        : (sched.isOverdue ? R.color.nursery_overdue_accent_text : R.color.nursery_med_dot))));

        tvName.setText(med.getName());
        String intervalNote = (med.getFrequency() != MedicationFrequency.ONCE && med.getFrequency() != MedicationFrequency.SOS)
                ? " · a cada " + med.getIntervalHours() + "h"
                : "";
        tvMeta.setText(med.getDosage() + intervalNote);
        tvBadge.setText(med.getFrequency().getLabel());
        applyRoundedBg(tvBadge, R.color.nursery_peach_badge_bg, 12f);

        if (showEditButton) {
            btnEdit.setVisibility(View.VISIBLE);
            btnEdit.setOnClickListener(v -> {
                if (callbacks != null) callbacks.onEditMedication(med);
            });
        } else {
            btnEdit.setVisibility(View.GONE);
        }

        updateMedicationCardStatusBanner(card, sched, now);

        // Recorded doses chips (rounded pills)
        if (!sched.dosesToday.isEmpty() && med.getFrequency() != MedicationFrequency.ONCE) {
            scrollHistory.setVisibility(View.VISIBLE);
            historyRow.removeAllViews();
            for (int i = 0; i < sched.dosesToday.size(); i++) {
                BabyEvent ev = sched.dosesToday.get(i);
                int num = ev.getMedDoseNumber() != null ? ev.getMedDoseNumber() : (i + 1);
                TextView chip = new TextView(ctx);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                clp.rightMargin = dp(ctx, 6);
                chip.setLayoutParams(clp);
                applyRoundedBg(chip, R.color.nursery_sage_badge_bg, 12f);
                chip.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_sage_badge_text));
                chip.setTextSize(12f);
                chip.setTypeface(null, Typeface.BOLD);
                chip.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
                chip.setText("✓ Dose " + num + " · " + TimeUtils.formatTimeHM(ev.getTimestamp()));
                historyRow.addView(chip);
            }
        } else {
            scrollHistory.setVisibility(View.GONE);
        }

        // Action buttons row
        actionRow.removeAllViews();
        if (med.getFrequency() == MedicationFrequency.ONCE) {
            MaterialButton btn = new MaterialButton(ctx);
            btn.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 48)));
            btn.setCornerRadius(dp(ctx, 22));
            btn.setAllCaps(false);
            btn.setTextSize(13f);
            btn.setTypeface(null, Typeface.BOLD);
            if (sched.isLockedForDay) {
                btn.setEnabled(false);
                btn.setText("Já administrado hoje");
                btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nursery_surface)));
                btn.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_text_muted));
            } else {
                btn.setText("Registrar dose única");
                btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nursery_peach)));
                btn.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_on_accent));
                btn.setOnClickListener(v -> {
                    if (callbacks != null) callbacks.onGiveDose(med, 1);
                });
            }
            actionRow.addView(btn);
        } else if (med.getFrequency() == MedicationFrequency.SOS) {
            int nextSos = sched.dosesToday.size() + 1;
            MaterialButton btn = new MaterialButton(ctx);
            btn.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 48)));
            btn.setCornerRadius(dp(ctx, 22));
            btn.setAllCaps(false);
            btn.setTextSize(13f);
            btn.setTypeface(null, Typeface.BOLD);
            btn.setText("Dar dose agora (Dose " + nextSos + ")");
            btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nursery_peach)));
            btn.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_on_accent));
            btn.setOnClickListener(v -> {
                if (callbacks != null) callbacks.onGiveDose(med, nextSos);
            });
            actionRow.addView(btn);
        } else {
            int total = sched.totalExpected != null ? sched.totalExpected : 3;
            for (int d = 1; d <= total; d++) {
                final int doseNum = d;
                boolean alreadyGiven = false;
                for (BabyEvent ev : sched.dosesToday) {
                    if (ev.getMedDoseNumber() != null && ev.getMedDoseNumber() == doseNum) {
                        alreadyGiven = true;
                        break;
                    }
                }
                MaterialButton btn = new MaterialButton(ctx);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(ctx, 48), 1f);
                if (d < total) blp.rightMargin = dp(ctx, 6);
                btn.setLayoutParams(blp);
                btn.setCornerRadius(dp(ctx, 20));
                btn.setAllCaps(false);
                btn.setPadding(dp(ctx, 4), 0, dp(ctx, 4), 0);
                btn.setTextSize(12f);
                btn.setTypeface(null, Typeface.BOLD);
                if (alreadyGiven) {
                    btn.setEnabled(false);
                    btn.setText("✓ D" + doseNum);
                    btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nursery_sage_badge_bg)));
                    btn.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_sage_badge_text));
                } else {
                    btn.setText("Dose " + doseNum);
                    boolean isNext = sched.nextDoseNumber != null && sched.nextDoseNumber == doseNum;
                    btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx,
                            isNext ? R.color.nursery_peach : R.color.nursery_surface)));
                    btn.setTextColor(ContextCompat.getColor(ctx,
                            isNext ? R.color.nursery_on_accent : R.color.nursery_text_primary));
                    btn.setOnClickListener(v -> {
                        if (callbacks != null) callbacks.onGiveDose(med, doseNum);
                    });
                }
                actionRow.addView(btn);
            }
        }

        return card;
    }

    /**
     * In-place 1-second tick update on an already-inflated medication card (zero layout churn, preserves touch ripples).
     */
    public static void updateMedicationCardStatusBanner(View card, MedicationDailySchedule sched, long now) {
        Context ctx = card.getContext();
        View dot = card.findViewById(R.id.view_med_dot);
        TextView tvStatus = card.findViewById(R.id.tv_med_status_banner);
        MedicationConfig med = sched.med;

        dot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx,
                sched.isLockedForDay ? R.color.nursery_sage
                        : (sched.isOverdue ? R.color.nursery_overdue_accent_text : R.color.nursery_med_dot))));

        if (med.getFrequency() == MedicationFrequency.ONCE) {
            if (sched.isLockedForDay && !sched.dosesToday.isEmpty()) {
                BabyEvent first = sched.dosesToday.get(0);
                tvStatus.setVisibility(View.VISIBLE);
                applyRoundedBg(tvStatus, R.color.nursery_sage_badge_bg, 12f);
                tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_sage_badge_text));
                tvStatus.setText("Concluído hoje às " + TimeUtils.formatTimeHM(first.getTimestamp())
                        + " (" + first.getCreatedBy().getLabel() + ")");
            } else {
                tvStatus.setVisibility(View.GONE);
            }
        } else if (sched.nextTargetMs != null && sched.nextDoseNumber != null) {
            tvStatus.setVisibility(View.VISIBLE);
            if (sched.isOverdue) {
                long lateMs = Math.max(0L, now - sched.nextTargetMs);
                applyRoundedBg(tvStatus, R.color.nursery_overdue_bg, 12f);
                tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_overdue_text));
                tvStatus.setText("Dose " + sched.nextDoseNumber + " atrasada há "
                        + TimeUtils.formatCountdownHMS(lateMs));
            } else {
                long remMs = Math.max(0L, sched.nextTargetMs - now);
                applyRoundedBg(tvStatus, R.color.nursery_surface, 12f);
                tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_text_primary));
                tvStatus.setText("Próxima (Dose " + sched.nextDoseNumber + ") em "
                        + TimeUtils.formatCountdownHMS(remMs)
                        + " · às " + TimeUtils.formatTimeHM(sched.nextTargetMs));
            }
        } else if (sched.isLockedForDay && sched.totalExpected != null) {
            tvStatus.setVisibility(View.VISIBLE);
            applyRoundedBg(tvStatus, R.color.nursery_sage_badge_bg, 12f);
            tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.nursery_sage_badge_text));
            tvStatus.setText("Todas as " + sched.totalExpected + " doses de hoje concluídas");
        } else {
            tvStatus.setVisibility(View.GONE);
        }
    }
}
