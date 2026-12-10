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
import androidx.lifecycle.ViewModelProvider;

import com.example.R;
import com.example.databinding.SheetPumpingBinding;
import com.example.domain.TimePreset;
import com.example.domain.TimeUtils;
import com.example.domain.Validators;
import com.example.model.BabyCareConstants;
import com.example.model.PumpSide;
import com.example.ui.NinhoViewModel;
import com.example.ui.views.UiHelpers;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.Calendar;

public class PumpingBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "PumpingBottomSheet";

    private SheetPumpingBinding binding;
    private NinhoViewModel viewModel;

    private PumpSide selectedSide = PumpSide.AMBOS;
    private TimePreset selectedPreset = TimePreset.NOW;
    private long exactEpochMs = System.currentTimeMillis();

    public static PumpingBottomSheet newInstance() {
        return new PumpingBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = SheetPumpingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);

        binding.btnPumpingClose.setOnClickListener(v -> dismiss());
        binding.btnPumpingExactTime.setOnClickListener(v -> openTimePicker());
        binding.btnPumpingSave.setOnClickListener(v -> savePumping());

        binding.etPumpingVolumeMl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (binding != null) renderVolumePresets();
            }
        });

        renderSideChips();
        renderVolumePresets();
        renderTimePresets();
    }

    @Override
    public void onStart() {
        super.onStart();
        UiHelpers.expandBottomSheet(getDialog());
    }

    private void renderSideChips() {
        binding.pumpingSideChips.removeAllViews();
        for (PumpSide side : PumpSide.values()) {
            binding.pumpingSideChips.addView(UiHelpers.createEqualPillChip(
                    requireContext(),
                    side.getWireName(),
                    selectedSide == side,
                    R.color.nursery_butter_badge_bg,
                    R.color.nursery_butter,
                    v -> {
                        selectedSide = side;
                        renderSideChips();
                    }
            ));
        }
    }

    private void renderVolumePresets() {
        binding.pumpingVolumePresets.removeAllViews();
        String txt = binding.etPumpingVolumeMl.getText() != null
                ? binding.etPumpingVolumeMl.getText().toString().trim() : "";
        Integer currentVol = null;
        try {
            if (!txt.isEmpty()) currentVol = Integer.parseInt(txt);
        } catch (NumberFormatException ignored) {
        }

        for (Integer ml : BabyCareConstants.PUMP_VOLUME_PRESETS_ML) {
            binding.pumpingVolumePresets.addView(UiHelpers.createPillChip(
                    requireContext(),
                    ml + " mL",
                    currentVol != null && currentVol.equals(ml),
                    R.color.nursery_butter_badge_bg,
                    R.color.nursery_butter,
                    v -> {
                        binding.etPumpingVolumeMl.setText(String.valueOf(ml));
                        binding.etPumpingVolumeMl.setSelection(binding.etPumpingVolumeMl.length());
                    }
            ));
        }
    }

    private void renderTimePresets() {
        binding.pumpingTimePresets.removeAllViews();
        for (TimePreset preset : TimePreset.values()) {
            binding.pumpingTimePresets.addView(UiHelpers.createPillChip(
                    requireContext(),
                    preset.getLabel(),
                    selectedPreset == preset,
                    R.color.nursery_butter_badge_bg,
                    R.color.nursery_butter,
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
            binding.btnPumpingExactTime.setVisibility(View.VISIBLE);
            binding.btnPumpingExactTime.setText("Horário: " + TimeUtils.formatTimeHM(exactEpochMs));
        } else {
            binding.btnPumpingExactTime.setVisibility(View.GONE);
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

    private void savePumping() {
        String raw = binding.etPumpingVolumeMl.getText() != null
                ? binding.etPumpingVolumeMl.getText().toString().trim() : "";
        Integer parsed = null;
        if (!TextUtils.isEmpty(raw)) {
            try {
                parsed = Validators.sanitizePositiveInt(Integer.parseInt(raw), 1, 1000);
            } catch (NumberFormatException ignored) {
            }
        }
        if (parsed == null) {
            binding.tvPumpingError.setText("Informe um volume válido entre 1 e 1000 mL.");
            binding.tvPumpingError.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvPumpingError.setVisibility(View.GONE);
        long ts = TimeUtils.resolvePresetTimestamp(selectedPreset, exactEpochMs, System.currentTimeMillis());
        viewModel.addPumping(ts, selectedSide, parsed);
        dismiss();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
