package com.example.ui.sheets;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.R;
import com.example.databinding.SheetFeedingBinding;
import com.example.domain.TimePreset;
import com.example.domain.TimeUtils;
import com.example.domain.Validators;
import com.example.model.BabyCareConstants;
import com.example.model.FeedingType;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.views.UiHelpers;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.Calendar;

public class FeedingBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "FeedingBottomSheet";

    private SheetFeedingBinding binding;
    private NinhoViewModel viewModel;

    private boolean isBottleMode = false;
    private FeedingType breastSide = FeedingType.PEITO_ESQUERDO;
    private FeedingType bottleType = FeedingType.LEITE_MATERNO_MAMADEIRA;
    private TimePreset selectedPreset = TimePreset.NOW;
    private long exactEpochMs = System.currentTimeMillis();
    private boolean initializedFromState = false;

    public static FeedingBottomSheet newInstance() {
        return new FeedingBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = SheetFeedingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);

        binding.btnFeedingClose.setOnClickListener(v -> dismiss());

        binding.cardModePeito.setOnClickListener(v -> {
            isBottleMode = false;
            renderModeAndChips();
        });
        binding.cardModeMamadeira.setOnClickListener(v -> {
            isBottleMode = true;
            renderModeAndChips();
        });

        binding.btnFeedingExactTime.setOnClickListener(v -> openTimePicker());

        binding.btnFeedingSave.setOnClickListener(v -> saveManualFeeding());
        binding.btnFeedingStartTimer.setOnClickListener(v -> {
            FeedingType type = isBottleMode ? bottleType : breastSide;
            viewModel.startLiveFeeding(type);
            dismiss();
        });

        binding.btnLiveSave.setOnClickListener(v -> {
            Integer vol = parsePositiveOrNull(binding.etLiveBottleMl.getText() != null
                    ? binding.etLiveBottleMl.getText().toString() : "");
            viewModel.stopLiveFeeding(true, Validators.sanitizePositiveInt(vol, 1, 1000));
            dismiss();
        });
        binding.btnLiveDiscard.setOnClickListener(v -> {
            viewModel.stopLiveFeeding(false, null);
            dismiss();
        });

        binding.etFeedingVolumeMl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (binding != null) renderVolumePresets();
            }
        });

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindUiState);
        renderModeAndChips();
        renderTimePresets();
    }

    @Override
    public void onStart() {
        super.onStart();
        UiHelpers.expandBottomSheet(getDialog());
    }

    private void bindUiState(NinhoUiState state) {
        if (state == null || binding == null) return;
        if (!initializedFromState) {
            initializedFromState = true;
            if (state.suggestedBreast == FeedingType.PEITO_DIREITO
                    || state.suggestedBreast == FeedingType.PEITO_ESQUERDO) {
                breastSide = state.suggestedBreast;
                renderModeAndChips();
            }
        }

        Long liveStart = state.settings.getActiveFeedingStart();
        FeedingType liveType = state.settings.getActiveFeedingType();
        if (liveStart != null) {
            binding.cardLiveFeedingBanner.setVisibility(View.VISIBLE);
            binding.tvFeedingManualDivider.setVisibility(View.VISIBLE);
            String label = liveType != null ? liveType.getWireName() : "Mamada";
            binding.tvLiveFeedingLabel.setText("EM ANDAMENTO · " + label.toUpperCase(java.util.Locale.getDefault()));
            long elapsed = Math.max(0L, state.nowMs - liveStart);
            binding.tvLiveFeedingTimer.setText(TimeUtils.formatCountdownHMS(elapsed));
            boolean isLiveBottle = liveType != null && liveType.isBottle();
            binding.tilLiveBottleMl.setVisibility(isLiveBottle ? View.VISIBLE : View.GONE);
            binding.btnFeedingStartTimer.setVisibility(View.GONE);
        } else {
            binding.cardLiveFeedingBanner.setVisibility(View.GONE);
            binding.tvFeedingManualDivider.setVisibility(View.GONE);
            binding.btnFeedingStartTimer.setVisibility(View.VISIBLE);
        }
    }

    private void renderModeAndChips() {
        int activeBg = ContextCompat.getColor(requireContext(), R.color.nursery_blush_badge_bg);
        int activeBorder = ContextCompat.getColor(requireContext(), R.color.nursery_blush);
        int idleBg = ContextCompat.getColor(requireContext(), R.color.nursery_surface);
        int idleBorder = ContextCompat.getColor(requireContext(), R.color.nursery_surface_border);
        int dp2 = UiHelpers.dp(requireContext(), 2);
        int dp1 = UiHelpers.dp(requireContext(), 1);

        binding.cardModePeito.setCardBackgroundColor(isBottleMode ? idleBg : activeBg);
        binding.cardModePeito.setStrokeColor(isBottleMode ? idleBorder : activeBorder);
        binding.cardModePeito.setStrokeWidth(isBottleMode ? dp1 : dp2);

        binding.cardModeMamadeira.setCardBackgroundColor(isBottleMode ? activeBg : idleBg);
        binding.cardModeMamadeira.setStrokeColor(isBottleMode ? activeBorder : idleBorder);
        binding.cardModeMamadeira.setStrokeWidth(isBottleMode ? dp2 : dp1);

        binding.feedingBreastSection.setVisibility(isBottleMode ? View.GONE : View.VISIBLE);
        binding.feedingBottleSection.setVisibility(isBottleMode ? View.VISIBLE : View.GONE);

        // Breast chips
        binding.feedingBreastChips.removeAllViews();
        FeedingType[] sides = {
                FeedingType.PEITO_ESQUERDO,
                FeedingType.PEITO_DIREITO,
                FeedingType.AMBOS_OS_PEITOS
        };
        for (FeedingType side : sides) {
            binding.feedingBreastChips.addView(UiHelpers.createEqualPillChip(
                    requireContext(),
                    side.getShortLabel(),
                    breastSide == side,
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        breastSide = side;
                        renderModeAndChips();
                    }
            ));
        }

        // Bottle type chips
        binding.feedingBottleTypeChips.removeAllViews();
        FeedingType[] bottles = {
                FeedingType.LEITE_MATERNO_MAMADEIRA,
                FeedingType.FORMULA
        };
        for (FeedingType bt : bottles) {
            String lbl = bt == FeedingType.FORMULA ? "Fórmula" : "Leite materno";
            binding.feedingBottleTypeChips.addView(UiHelpers.createEqualPillChip(
                    requireContext(),
                    lbl,
                    bottleType == bt,
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        bottleType = bt;
                        renderModeAndChips();
                    }
            ));
        }

        renderVolumePresets();
    }

    private void renderVolumePresets() {
        binding.feedingVolumePresets.removeAllViews();
        Integer currentVol = parsePositiveOrNull(binding.etFeedingVolumeMl.getText() != null
                ? binding.etFeedingVolumeMl.getText().toString() : "");
        for (Integer ml : BabyCareConstants.BOTTLE_VOLUME_PRESETS_ML) {
            binding.feedingVolumePresets.addView(UiHelpers.createPillChip(
                    requireContext(),
                    ml + " mL",
                    currentVol != null && currentVol.equals(ml),
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        binding.etFeedingVolumeMl.setText(String.valueOf(ml));
                        binding.etFeedingVolumeMl.setSelection(binding.etFeedingVolumeMl.length());
                    }
            ));
        }
    }

    private void renderTimePresets() {
        binding.feedingTimePresets.removeAllViews();
        for (TimePreset preset : TimePreset.values()) {
            binding.feedingTimePresets.addView(UiHelpers.createPillChip(
                    requireContext(),
                    preset.getLabel(),
                    selectedPreset == preset,
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        selectedPreset = preset;
                        if (preset == TimePreset.EXACT) {
                            openTimePicker();
                        }
                        renderTimePresets();
                    }
            ));
        }
        if (selectedPreset == TimePreset.EXACT) {
            binding.btnFeedingExactTime.setVisibility(View.VISIBLE);
            binding.btnFeedingExactTime.setText("Horário: " + TimeUtils.formatTimeHM(exactEpochMs));
        } else {
            binding.btnFeedingExactTime.setVisibility(View.GONE);
        }
    }

    private void openTimePicker() {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(exactEpochMs);
        new TimePickerDialog(
                requireContext(),
                (tp, hourOfDay, minute) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    picked.set(Calendar.MINUTE, minute);
                    picked.set(Calendar.SECOND, 0);
                    picked.set(Calendar.MILLISECOND, 0);
                    if (picked.getTimeInMillis() > System.currentTimeMillis() + 60_000L) {
                        picked.add(Calendar.DAY_OF_MONTH, -1);
                    }
                    exactEpochMs = picked.getTimeInMillis();
                    renderTimePresets();
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true
        ).show();
    }

    private void saveManualFeeding() {
        FeedingType type = isBottleMode ? bottleType : breastSide;
        long ts = TimeUtils.resolvePresetTimestamp(selectedPreset, exactEpochMs, System.currentTimeMillis());

        Integer duration = parsePositiveOrNull(binding.etFeedingDuration.getText() != null
                ? binding.etFeedingDuration.getText().toString() : "");
        duration = Validators.sanitizePositiveInt(duration, 1, 1440);

        Integer volume = null;
        if (isBottleMode) {
            volume = parsePositiveOrNull(binding.etFeedingVolumeMl.getText() != null
                    ? binding.etFeedingVolumeMl.getText().toString() : "");
            volume = Validators.sanitizePositiveInt(volume, 1, 1000);
        }

        viewModel.addFeeding(ts, type, duration, volume);
        dismiss();
    }

    @Nullable
    private static Integer parsePositiveOrNull(String raw) {
        if (TextUtils.isEmpty(raw)) return null;
        try {
            int val = Integer.parseInt(raw.trim());
            return val > 0 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
