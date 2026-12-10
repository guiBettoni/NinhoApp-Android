package com.example.ui.fragments;

import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.MainActivity;
import com.example.databinding.FragmentPediatraBinding;
import com.example.domain.ReportService;
import com.example.domain.ReportService.DaySummaryStats;
import com.example.domain.TimeUtils;
import com.example.model.BabyCareConstants;
import com.example.model.BabyEvent;
import com.example.model.FamilyProfile;
import com.example.model.FamilySettings;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.ToastTone;
import com.example.ui.views.UiHelpers;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class PediatraFragment extends Fragment {
    private FragmentPediatraBinding binding;
    private NinhoViewModel viewModel;

    private String selectedDateKey;
    private boolean previewVisible = false;
    private String latestReportText = "";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable resetCopyLabelRunnable;

    @Nullable
    private List<BabyEvent> lastEventsRef = null;
    @Nullable
    private FamilySettings lastSettingsRef = null;
    @Nullable
    private FamilyProfile lastProfileRef = null;
    @Nullable
    private String lastRenderedDateKey = null;
    @Nullable
    private String lastTodayKey = null;
    @Nullable
    private String lastBackupStatus = null;
    private boolean forceRebind = true;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentPediatraBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);
        UiHelpers.applyAdaptiveMaxWidth(binding.pediatraContentColumn);

        selectedDateKey = TimeUtils.getTodayKey(System.currentTimeMillis());
        forceRebind = true;

        binding.btnPediatraPickDate.setOnClickListener(v -> openDatePicker());
        binding.btnPediatraToday.setOnClickListener(v -> {
            selectedDateKey = TimeUtils.getTodayKey(System.currentTimeMillis());
            forceRebind = true;
            bindUiState(viewModel.getUiState().getValue());
        });

        binding.btnCopyReport.setOnClickListener(v -> copyReportToClipboard());
        binding.btnTogglePreview.setOnClickListener(v -> {
            previewVisible = !previewVisible;
            binding.cardReportPreview.setVisibility(previewVisible ? View.VISIBLE : View.GONE);
            binding.btnTogglePreview.setText(previewVisible ? "Ocultar prévia" : "Ver prévia do texto");
        });

        binding.btnExportBackup.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).launchBackupExport();
            }
        });
        binding.btnImportBackup.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).launchBackupImport();
            }
        });

        binding.btnResetData.setOnClickListener(v -> binding.resetConfirmRow.setVisibility(View.VISIBLE));
        binding.btnResetCancel.setOnClickListener(v -> binding.resetConfirmRow.setVisibility(View.GONE));
        binding.btnResetConfirm.setOnClickListener(v -> {
            binding.resetConfirmRow.setVisibility(View.GONE);
            viewModel.resetAllData();
        });

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindUiState);
    }

    private void bindUiState(NinhoUiState state) {
        if (state == null || binding == null) return;

        // Render SAF backup status preserved in ViewModel across rotation
        if (state.backupStatusMessage != null && !state.backupStatusMessage.isEmpty()) {
            if (!state.backupStatusMessage.equals(lastBackupStatus)) {
                lastBackupStatus = state.backupStatusMessage;
                binding.tvBackupStatus.setVisibility(View.VISIBLE);
                binding.tvBackupStatus.setText(state.backupStatusMessage);
            }
        } else if (lastBackupStatus != null) {
            lastBackupStatus = null;
            binding.tvBackupStatus.setVisibility(View.GONE);
        }

        String todayKey = TimeUtils.getTodayKey(state.nowMs);
        boolean unchanged = !forceRebind
                && state.events == lastEventsRef
                && state.settings == lastSettingsRef
                && state.profile == lastProfileRef
                && selectedDateKey.equals(lastRenderedDateKey)
                && todayKey.equals(lastTodayKey);
        if (unchanged) return;

        forceRebind = false;
        lastEventsRef = state.events;
        lastSettingsRef = state.settings;
        lastProfileRef = state.profile;
        lastRenderedDateKey = selectedDateKey;
        lastTodayKey = todayKey;

        String dateLabel = TimeUtils.formatDateBR(selectedDateKey);
        binding.tvPediatraDate.setText(selectedDateKey.equals(todayKey) ? "Hoje · " + dateLabel : dateLabel);
        binding.btnPediatraToday.setVisibility(selectedDateKey.equals(todayKey) ? View.GONE : View.VISIBLE);

        DaySummaryStats summary = ReportService.computeDaySummary(state.events, selectedDateKey);

        binding.tvKpiBottleMl.setText(summary.bottleOfferedMl + " mL");
        binding.tvKpiBottleSub.setText("LM " + summary.breastMilkBottleMl + " · Fórm " + summary.formulaMl);

        binding.tvKpiPumpedMl.setText(summary.pumpedMl + " mL");
        binding.tvKpiPumpedSub.setText(summary.pumpings.size()
                + (summary.pumpings.size() == 1 ? " ordenha" : " ordenhas"));

        binding.tvKpiFeedings.setText(String.valueOf(summary.totalFeedings));
        String avgLabel = summary.avgIntervalMinutes != null
                ? TimeUtils.formatDurationHuman(summary.avgIntervalMinutes * 60_000L)
                : "—";
        binding.tvKpiFeedingsSub.setText("Média: " + avgLabel);

        String sleepHuman = summary.totalSleepMinutes > 0
                ? TimeUtils.formatDurationHuman(summary.totalSleepMinutes * 60_000L)
                : "0 min";
        binding.tvKpiSleep.setText(sleepHuman);
        binding.tvKpiDiapersSub.setText("Xixi " + summary.xixiCount + " · Cocô " + summary.cocoCount);

        String babyName = state.profile != null && !state.profile.getBabyName().trim().isEmpty()
                ? state.profile.getBabyName()
                : BabyCareConstants.APP_BABY_DEFAULT_NAME;

        latestReportText = ReportService.buildPediatricianReportText(summary, state.settings, babyName);
        binding.tvReportPreview.setText(latestReportText);
    }

    private void copyReportToClipboard() {
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Resumo Ninho", latestReportText));
        }
        viewModel.showToast("Resumo copiado para compartilhar", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS);
        binding.btnCopyReport.setText("Copiado para WhatsApp");
        if (resetCopyLabelRunnable != null) handler.removeCallbacks(resetCopyLabelRunnable);
        resetCopyLabelRunnable = () -> {
            if (binding != null) binding.btnCopyReport.setText("Copiar resumo para o médico");
        };
        handler.postDelayed(resetCopyLabelRunnable, 2_500L);
    }

    private void openDatePicker() {
        Calendar cal = Calendar.getInstance();
        try {
            String[] parts = selectedDateKey.split("-");
            cal.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
        } catch (Exception ignored) {
        }
        new DatePickerDialog(
                requireContext(),
                (dp, year, month, dayOfMonth) -> {
                    selectedDateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    forceRebind = true;
                    bindUiState(viewModel.getUiState().getValue());
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    @Override
    public void onDestroyView() {
        if (resetCopyLabelRunnable != null) handler.removeCallbacks(resetCopyLabelRunnable);
        lastEventsRef = null;
        lastSettingsRef = null;
        lastProfileRef = null;
        lastRenderedDateKey = null;
        lastTodayKey = null;
        lastBackupStatus = null;
        binding = null;
        super.onDestroyView();
    }
}
