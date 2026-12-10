package com.example.ui.sheets;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.example.R;
import com.example.databinding.SheetEditEventBinding;
import com.example.domain.TimeUtils;
import com.example.domain.Validators;
import com.example.model.BabyEvent;
import com.example.model.DiaperType;
import com.example.model.EventCategory;
import com.example.model.FeedingType;
import com.example.model.ParentRole;
import com.example.model.PumpSide;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.views.UiHelpers;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.Calendar;

public class EditEventBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "EditEventBottomSheet";
    private static final String ARG_EVENT_ID = "arg_event_id";

    private SheetEditEventBinding binding;
    private NinhoViewModel viewModel;

    private String eventId;
    private BabyEvent targetEvent;
    private boolean initialized = false;

    private long editedTimestampMs;
    private ParentRole editedRole = ParentRole.MAE;
    private FeedingType editedFeedingType = FeedingType.PEITO_ESQUERDO;
    private PumpSide editedPumpSide = PumpSide.AMBOS;
    private DiaperType editedDiaperType = DiaperType.XIXI;

    public static EditEventBottomSheet newInstance(String eventId) {
        EditEventBottomSheet sheet = new EditEventBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_EVENT_ID, eventId);
        sheet.setArguments(args);
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = SheetEditEventBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);
        eventId = getArguments() != null ? getArguments().getString(ARG_EVENT_ID) : null;

        binding.btnEditEventClose.setOnClickListener(v -> dismiss());
        binding.btnEditPickDate.setOnClickListener(v -> openDatePicker());
        binding.btnEditPickTime.setOnClickListener(v -> openTimePicker());
        binding.btnEditSave.setOnClickListener(v -> saveChanges());

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindInitial);
    }

    @Override
    public void onStart() {
        super.onStart();
        UiHelpers.expandBottomSheet(getDialog());
    }

    private void bindInitial(NinhoUiState state) {
        if (state == null || binding == null || initialized) return;
        if (eventId == null) {
            dismiss();
            return;
        }
        for (BabyEvent ev : state.events) {
            if (eventId.equals(ev.getId())) {
                targetEvent = ev;
                break;
            }
        }
        if (targetEvent == null) {
            dismiss();
            return;
        }
        initialized = true;

        editedTimestampMs = targetEvent.getTimestamp();
        editedRole = targetEvent.getCreatedBy();
        if (targetEvent.getFeedingType() != null) editedFeedingType = targetEvent.getFeedingType();
        if (targetEvent.getPumpSide() != null) editedPumpSide = targetEvent.getPumpSide();
        if (targetEvent.getDiaperType() != null) editedDiaperType = targetEvent.getDiaperType();

        binding.tvEditEventTitle.setText("Editar · " + targetEvent.getCategory().getLabel());
        binding.etEditNote.setText(targetEvent.getNote() != null ? targetEvent.getNote() : "");

        EventCategory cat = targetEvent.getCategory();
        binding.tilEditDuration.setVisibility(
                (cat == EventCategory.FEEDING || cat == EventCategory.SLEEP) ? View.VISIBLE : View.GONE);
        if (targetEvent.getDurationMinutes() != null) {
            binding.etEditDuration.setText(String.valueOf(targetEvent.getDurationMinutes()));
        }

        binding.tilEditVolume.setVisibility(
                (cat == EventCategory.FEEDING || cat == EventCategory.PUMPING) ? View.VISIBLE : View.GONE);
        if (targetEvent.getVolumeMl() != null) {
            binding.etEditVolume.setText(String.valueOf(targetEvent.getVolumeMl()));
        }

        boolean isMed = cat == EventCategory.MEDICATION;
        binding.tilEditMedName.setVisibility(isMed ? View.VISIBLE : View.GONE);
        binding.tilEditMedDosage.setVisibility(isMed ? View.VISIBLE : View.GONE);
        if (isMed) {
            binding.etEditMedName.setText(targetEvent.getMedName() != null ? targetEvent.getMedName() : "");
            binding.etEditMedDosage.setText(targetEvent.getMedDosage() != null ? targetEvent.getMedDosage() : "");
        }

        renderRoleChips();
        renderCategorySubChips();
        updateDateTimeLabels();
    }

    private void renderRoleChips() {
        binding.editEventRoleChips.removeAllViews();
        for (ParentRole role : ParentRole.values()) {
            binding.editEventRoleChips.addView(UiHelpers.createEqualPillChip(
                    requireContext(),
                    role.getLabel(),
                    editedRole == role,
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        editedRole = role;
                        renderRoleChips();
                    }
            ));
        }
    }

    private void renderCategorySubChips() {
        if (targetEvent == null) return;
        binding.editSubChipsRow.removeAllViews();
        EventCategory cat = targetEvent.getCategory();
        if (cat == EventCategory.FEEDING) {
            binding.tvEditSubChipsLabel.setVisibility(View.VISIBLE);
            binding.tvEditSubChipsLabel.setText("Tipo de mamada");
            binding.scrollEditSubChips.setVisibility(View.VISIBLE);
            for (FeedingType ft : FeedingType.values()) {
                binding.editSubChipsRow.addView(UiHelpers.createPillChip(
                        requireContext(),
                        ft.getShortLabel(),
                        editedFeedingType == ft,
                        R.color.nursery_blush_badge_bg,
                        R.color.nursery_blush,
                        v -> {
                            editedFeedingType = ft;
                            renderCategorySubChips();
                        }
                ));
            }
        } else if (cat == EventCategory.PUMPING) {
            binding.tvEditSubChipsLabel.setVisibility(View.VISIBLE);
            binding.tvEditSubChipsLabel.setText("Lado da extração");
            binding.scrollEditSubChips.setVisibility(View.VISIBLE);
            for (PumpSide side : PumpSide.values()) {
                binding.editSubChipsRow.addView(UiHelpers.createPillChip(
                        requireContext(),
                        side.getWireName(),
                        editedPumpSide == side,
                        R.color.nursery_butter_badge_bg,
                        R.color.nursery_butter,
                        v -> {
                            editedPumpSide = side;
                            renderCategorySubChips();
                        }
                ));
            }
        } else if (cat == EventCategory.DIAPER) {
            binding.tvEditSubChipsLabel.setVisibility(View.VISIBLE);
            binding.tvEditSubChipsLabel.setText("Tipo de fralda");
            binding.scrollEditSubChips.setVisibility(View.VISIBLE);
            for (DiaperType dt : DiaperType.values()) {
                binding.editSubChipsRow.addView(UiHelpers.createPillChip(
                        requireContext(),
                        dt.getWireName(),
                        editedDiaperType == dt,
                        R.color.nursery_baby_blue_badge_bg,
                        R.color.nursery_baby_blue,
                        v -> {
                            editedDiaperType = dt;
                            renderCategorySubChips();
                        }
                ));
            }
        } else {
            binding.tvEditSubChipsLabel.setVisibility(View.GONE);
            binding.scrollEditSubChips.setVisibility(View.GONE);
        }
    }

    private void updateDateTimeLabels() {
        binding.btnEditPickDate.setText(TimeUtils.formatDateBR(TimeUtils.getDateKey(editedTimestampMs)));
        binding.btnEditPickTime.setText(TimeUtils.formatTimeHM(editedTimestampMs));
    }

    private void openDatePicker() {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(editedTimestampMs);
        new DatePickerDialog(
                requireContext(),
                (dp, year, month, dayOfMonth) -> {
                    Calendar next = Calendar.getInstance();
                    next.setTimeInMillis(editedTimestampMs);
                    next.set(Calendar.YEAR, year);
                    next.set(Calendar.MONTH, month);
                    next.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    editedTimestampMs = next.getTimeInMillis();
                    updateDateTimeLabels();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void openTimePicker() {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(editedTimestampMs);
        new TimePickerDialog(
                requireContext(),
                (tp, hourOfDay, minute) -> {
                    Calendar next = Calendar.getInstance();
                    next.setTimeInMillis(editedTimestampMs);
                    next.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    next.set(Calendar.MINUTE, minute);
                    next.set(Calendar.SECOND, 0);
                    next.set(Calendar.MILLISECOND, 0);
                    editedTimestampMs = next.getTimeInMillis();
                    updateDateTimeLabels();
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true
        ).show();
    }

    private void saveChanges() {
        if (targetEvent == null) {
            dismiss();
            return;
        }
        Integer duration = parsePositiveOrNull(binding.etEditDuration.getText() != null
                ? binding.etEditDuration.getText().toString() : "");
        duration = Validators.sanitizePositiveInt(duration, 1, 1440);

        Integer volume = parsePositiveOrNull(binding.etEditVolume.getText() != null
                ? binding.etEditVolume.getText().toString() : "");
        volume = Validators.sanitizePositiveInt(volume, 1, 1000);

        String note = binding.etEditNote.getText() != null
                ? binding.etEditNote.getText().toString().trim() : "";
        String finalNote = note.isEmpty() ? null : note;

        String medName = binding.etEditMedName.getText() != null
                ? binding.etEditMedName.getText().toString().trim() : null;
        String medDosage = binding.etEditMedDosage.getText() != null
                ? binding.etEditMedDosage.getText().toString().trim() : null;

        final Integer finalDuration = duration;
        final Integer finalVolume = volume;
        final EventCategory cat = targetEvent.getCategory();

        viewModel.updateEvent(targetEvent.getId(), existing -> {
            BabyEvent.Builder b = existing.toBuilder()
                    .timestamp(editedTimestampMs)
                    .timestampIso(TimeUtils.toIsoString(editedTimestampMs))
                    .createdBy(editedRole)
                    .note(finalNote);
            if (cat == EventCategory.FEEDING) {
                b.feedingType(editedFeedingType)
                        .durationMinutes(finalDuration)
                        .volumeMl(finalVolume);
            } else if (cat == EventCategory.SLEEP) {
                b.durationMinutes(finalDuration);
            } else if (cat == EventCategory.PUMPING) {
                b.pumpSide(editedPumpSide)
                        .volumeMl(finalVolume);
            } else if (cat == EventCategory.DIAPER) {
                b.diaperType(editedDiaperType);
            } else if (cat == EventCategory.MEDICATION) {
                if (!TextUtils.isEmpty(medName)) b.medName(medName);
                if (!TextUtils.isEmpty(medDosage)) b.medDosage(medDosage);
            }
            return b.build();
        });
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
