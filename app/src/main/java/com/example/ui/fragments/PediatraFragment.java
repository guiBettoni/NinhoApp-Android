package com.example.ui.fragments;

import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.ImageView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.card.MaterialCardView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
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
    private BabyEvent updatingOccurrence;
    private String updatePhoto;
    private Uri pendingCameraUri;
    private final ActivityResultLauncher<Uri> cameraCapture = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), saved -> {
                if (Boolean.TRUE.equals(saved) && pendingCameraUri != null) {
                    try (java.io.InputStream stream = requireContext().getContentResolver().openInputStream(pendingCameraUri)) {
                        Bitmap bitmap = BitmapFactory.decodeStream(stream);
                        if (bitmap != null) updatePhoto = encodePhoto(bitmap);
                    } catch (Exception ignored) { }
                }
            });
    private final ActivityResultLauncher<String> photoPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                try {
                    Bitmap bitmap = android.provider.MediaStore.Images.Media.getBitmap(requireContext().getContentResolver(), uri);
                    updatePhoto = encodePhoto(bitmap);
                } catch (Exception ignored) { }
            });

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
        renderOccurrenceTopics(state.events);
    }

    private String encodePhoto(Bitmap original) {
        float scale = Math.min(1f, 720f / Math.max(1, Math.max(original.getWidth(), original.getHeight())));
        Bitmap resized = Bitmap.createScaledBitmap(original, Math.max(1, Math.round(original.getWidth() * scale)),
                Math.max(1, Math.round(original.getHeight() * scale)), true);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        resized.compress(Bitmap.CompressFormat.JPEG, 55, out);
        return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    private void launchCameraCapture() {
        try {
            File file = File.createTempFile("ninho_occurrence_", ".jpg", requireContext().getCacheDir());
            pendingCameraUri = androidx.core.content.FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".fileprovider", file);
            cameraCapture.launch(pendingCameraUri);
        } catch (Exception ignored) { }
    }

    private void renderOccurrenceTopics(List<BabyEvent> events) {
        LinearLayout container = binding.occurrenceTopicsContainer;
        container.removeAllViews();
        for (BabyEvent event : events) {
            if (event.isDeleted() || event.getCategory() != com.example.model.EventCategory.OCCURRENCE
                    || !event.isShowToPediatrician()) continue;
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
            cardParams.bottomMargin = UiHelpers.dp(requireContext(), 10);
            card.setLayoutParams(cardParams);
            card.setRadius(UiHelpers.dp(requireContext(), 20));
            card.setCardElevation(0);
            card.setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), com.example.R.color.nursery_card));
            card.setStrokeWidth(UiHelpers.dp(requireContext(), 1));
            card.setStrokeColor(androidx.core.content.ContextCompat.getColor(requireContext(), com.example.R.color.nursery_card_border));
            LinearLayout body = new LinearLayout(requireContext());
            body.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelpers.dp(requireContext(), 16);
            body.setPadding(pad, pad, pad, pad);
            TextView label = new TextView(requireContext());
            label.setText((event.getOccurrenceTag() == null ? "Ocorrência" : event.getOccurrenceTag()) + " · " + TimeUtils.formatDateBR(TimeUtils.getDateKey(event.getTimestamp())));
            label.setTextSize(11);
            label.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), com.example.R.color.nursery_text_secondary));
            body.addView(label);
            TextView title = new TextView(requireContext());
            title.setText(event.getOccurrenceTitle() == null ? "Ocorrência" : event.getOccurrenceTitle());
            title.setTextSize(18);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            body.addView(title);
            try {
                JSONArray updates = event.getOccurrenceUpdatesJson() == null ? new JSONArray() : new JSONArray(event.getOccurrenceUpdatesJson());
                for (int i = 0; i < updates.length(); i++) {
                    JSONObject update = updates.optJSONObject(i);
                    if (update == null) continue;
                    TextView updateText = new TextView(requireContext());
                    long timestamp = update.optLong("timestamp", event.getTimestamp());
                    updateText.setText(TimeUtils.formatDateBR(TimeUtils.getDateKey(timestamp)) + " às " + TimeUtils.formatTimeHM(timestamp) + " · " + update.optString("note", ""));
                    updateText.setTextSize(13);
                    updateText.setPadding(0, UiHelpers.dp(requireContext(), 8), 0, UiHelpers.dp(requireContext(), 4));
                    body.addView(updateText);
                    String photo = update.optString("photo", "");
                    if (photo.startsWith("data:image/") && photo.contains(",")) {
                        byte[] bytes = Base64.decode(photo.substring(photo.indexOf(',') + 1), Base64.DEFAULT);
                        ImageView image = new ImageView(requireContext());
                        image.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(UiHelpers.dp(requireContext(), 84), UiHelpers.dp(requireContext(), 84));
                        body.addView(image, imageParams);
                    }
                }
            } catch (Exception ignored) { }
            Button addUpdate = new Button(requireContext());
            addUpdate.setText("+ Atualização");
            addUpdate.setOnClickListener(v -> showOccurrenceUpdateDialog(event));
            body.addView(addUpdate);
            card.addView(body);
            container.addView(card);
        }
        container.setVisibility(container.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private void showOccurrenceUpdateDialog(BabyEvent event) {
        updatingOccurrence = event;
        updatePhoto = null;
        EditText note = new EditText(requireContext());
        note.setHint("Como evoluiu?");
        note.setMinLines(2);
        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelpers.dp(requireContext(), 20);
        content.setPadding(pad, 0, pad, 0);
        content.addView(note);
        Button photo = new Button(requireContext());
        photo.setText("Adicionar foto");
        photo.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setItems(new String[]{"Tirar foto", "Escolher da galeria"}, (d, which) -> {
                    updatePhoto = null;
                    if (which == 0) launchCameraCapture(); else photoPicker.launch("image/*");
                }).show());
        content.addView(photo);
        new AlertDialog.Builder(requireContext()).setTitle("Atualizar ocorrência")
                .setMessage("A atualização será adicionada ao tópico existente.")
                .setView(content).setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (dialog, which) -> viewModel.appendOccurrenceUpdate(
                        event, note.getText().toString().trim(), updatePhoto)).show();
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
