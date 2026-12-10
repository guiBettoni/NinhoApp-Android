package com.example.ui.sheets;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.example.R;
import com.example.databinding.SheetMedicationEditorBinding;
import com.example.model.MedicationConfig;
import com.example.model.MedicationFrequency;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.views.UiHelpers;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class MedicationEditorBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "MedicationEditorBottomSheet";
    private static final String ARG_MED_ID = "arg_med_id";
    private static final int[] INTERVAL_CHOICES = {4, 6, 8, 12};

    private SheetMedicationEditorBinding binding;
    private NinhoViewModel viewModel;

    @Nullable
    private String editingMedId;
    private MedicationFrequency selectedFrequency = MedicationFrequency.THREE_TIMES;
    private int selectedIntervalHours = 8;
    private boolean initialized = false;

    public static MedicationEditorBottomSheet newInstance(@Nullable String medId) {
        MedicationEditorBottomSheet sheet = new MedicationEditorBottomSheet();
        if (medId != null) {
            Bundle args = new Bundle();
            args.putString(ARG_MED_ID, medId);
            sheet.setArguments(args);
        }
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = SheetMedicationEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);
        editingMedId = getArguments() != null ? getArguments().getString(ARG_MED_ID) : null;

        binding.btnMedEditorClose.setOnClickListener(v -> dismiss());
        binding.btnMedEditorSave.setOnClickListener(v -> saveMedication());
        binding.btnMedEditorDelete.setOnClickListener(v -> {
            if (editingMedId != null) {
                viewModel.deleteMedicationConfig(editingMedId);
            }
            dismiss();
        });

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindInitialState);
    }

    @Override
    public void onStart() {
        super.onStart();
        UiHelpers.expandBottomSheet(getDialog());
    }

    private void bindInitialState(NinhoUiState state) {
        if (state == null || binding == null || initialized) return;
        initialized = true;

        MedicationConfig existing = null;
        if (editingMedId != null) {
            for (MedicationConfig m : state.settings.getMedications()) {
                if (editingMedId.equals(m.getId())) {
                    existing = m;
                    break;
                }
            }
        }

        if (existing != null) {
            binding.tvMedEditorTitle.setText("Editar medicamento");
            binding.etMedName.setText(existing.getName());
            binding.etMedDosage.setText(existing.getDosage());
            selectedFrequency = existing.getFrequency();
            selectedIntervalHours = existing.getIntervalHours() > 0
                    ? existing.getIntervalHours()
                    : selectedFrequency.getDefaultIntervalHours();
            binding.btnMedEditorDelete.setVisibility(View.VISIBLE);
        } else {
            binding.tvMedEditorTitle.setText("Novo medicamento");
            binding.btnMedEditorDelete.setVisibility(View.GONE);
        }

        renderChips();
    }

    private void renderChips() {
        binding.medFrequencyChips.removeAllViews();
        for (MedicationFrequency freq : MedicationFrequency.values()) {
            binding.medFrequencyChips.addView(UiHelpers.createPillChip(
                    requireContext(),
                    freq.getLabel(),
                    selectedFrequency == freq,
                    R.color.nursery_peach_badge_bg,
                    R.color.nursery_peach,
                    v -> {
                        selectedFrequency = freq;
                        selectedIntervalHours = freq.getDefaultIntervalHours();
                        renderChips();
                    }
            ));
        }

        boolean needsInterval = selectedFrequency != MedicationFrequency.ONCE
                && selectedFrequency != MedicationFrequency.SOS;
        binding.medIntervalContainer.setVisibility(needsInterval ? View.VISIBLE : View.GONE);

        binding.medIntervalChips.removeAllViews();
        for (int hours : INTERVAL_CHOICES) {
            binding.medIntervalChips.addView(UiHelpers.createPillChip(
                    requireContext(),
                    "A cada " + hours + "h",
                    selectedIntervalHours == hours,
                    R.color.nursery_peach_badge_bg,
                    R.color.nursery_peach,
                    v -> {
                        selectedIntervalHours = hours;
                        renderChips();
                    }
            ));
        }
    }

    private void saveMedication() {
        String name = binding.etMedName.getText() != null
                ? binding.etMedName.getText().toString().trim() : "";
        if (name.isEmpty()) {
            binding.tvMedEditorError.setText("Informe o nome do remédio ou vitamina.");
            binding.tvMedEditorError.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvMedEditorError.setVisibility(View.GONE);

        String dosage = binding.etMedDosage.getText() != null
                ? binding.etMedDosage.getText().toString().trim() : "";
        if (dosage.isEmpty()) dosage = "Conforme orientação";

        int interval = (selectedFrequency == MedicationFrequency.ONCE) ? 24 : selectedIntervalHours;
        if (editingMedId != null) {
            viewModel.updateMedicationConfig(editingMedId, name, dosage, selectedFrequency, interval);
        } else {
            viewModel.addMedicationConfig(name, dosage, selectedFrequency, interval);
        }
        dismiss();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
