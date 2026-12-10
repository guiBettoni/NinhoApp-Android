package com.example.ui.sheets;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.example.R;
import com.example.databinding.SheetIntervalBinding;
import com.example.domain.TimeUtils;
import com.example.domain.Validators;
import com.example.model.BabyCareConstants;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.views.UiHelpers;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class IntervalBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "IntervalBottomSheet";

    private SheetIntervalBinding binding;
    private NinhoViewModel viewModel;
    private boolean initialized = false;
    private int selectedMinutes = BabyCareConstants.DEFAULT_FEEDING_INTERVAL_MIN;

    public static IntervalBottomSheet newInstance() {
        return new IntervalBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = SheetIntervalBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);

        binding.btnIntervalClose.setOnClickListener(v -> dismiss());
        binding.btnIntervalSave.setOnClickListener(v -> saveInterval());

        binding.etIntervalMinutes.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (!initialized || binding == null) return;
                String raw = s != null ? s.toString().trim() : "";
                int parsed = -1;
                try {
                    if (!raw.isEmpty()) parsed = Integer.parseInt(raw);
                } catch (NumberFormatException ignored) {
                }
                if (parsed != selectedMinutes) {
                    selectedMinutes = parsed;
                    renderPresets();
                }
            }
        });

        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || binding == null || initialized) return;
            initialized = true;
            selectedMinutes = state.settings.getFeedingIntervalMinutes();
            binding.etIntervalMinutes.setText(String.valueOf(selectedMinutes));
            renderPresets();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        UiHelpers.expandBottomSheet(getDialog());
    }

    private void renderPresets() {
        binding.intervalPresetsRow.removeAllViews();
        for (Integer min : BabyCareConstants.FEEDING_INTERVAL_PRESETS_MIN) {
            binding.intervalPresetsRow.addView(UiHelpers.createPillChip(
                    requireContext(),
                    TimeUtils.formatIntervalLabel(min),
                    selectedMinutes == min,
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        selectedMinutes = min;
                        binding.etIntervalMinutes.setText(String.valueOf(min));
                        binding.etIntervalMinutes.setSelection(binding.etIntervalMinutes.length());
                    }
            ));
        }
    }

    private void saveInterval() {
        String raw = binding.etIntervalMinutes.getText() != null
                ? binding.etIntervalMinutes.getText().toString().trim() : "";
        Integer valid = null;
        try {
            if (!raw.isEmpty()) {
                valid = Validators.sanitizePositiveInt(
                        Integer.parseInt(raw),
                        BabyCareConstants.MIN_CUSTOM_INTERVAL_MIN,
                        BabyCareConstants.MAX_CUSTOM_INTERVAL_MIN
                );
            }
        } catch (NumberFormatException ignored) {
        }
        if (valid == null) {
            binding.tvIntervalError.setText("Escolha um valor entre "
                    + BabyCareConstants.MIN_CUSTOM_INTERVAL_MIN + " e "
                    + BabyCareConstants.MAX_CUSTOM_INTERVAL_MIN + " minutos.");
            binding.tvIntervalError.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvIntervalError.setVisibility(View.GONE);
        viewModel.updateFeedingInterval(valid);
        dismiss();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
