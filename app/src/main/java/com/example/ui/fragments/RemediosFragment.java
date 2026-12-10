package com.example.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.MainActivity;
import com.example.R;
import com.example.databinding.FragmentRemediosBinding;
import com.example.domain.MedicationService;
import com.example.domain.MedicationService.MedicationDailySchedule;
import com.example.domain.TimeUtils;
import com.example.model.MedicationConfig;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.sheets.MedicationEditorBottomSheet;
import com.example.ui.views.UiHelpers;

import java.util.ArrayList;
import java.util.List;

public class RemediosFragment extends Fragment {
    private FragmentRemediosBinding binding;
    private NinhoViewModel viewModel;

    @Nullable
    private String lastMedSignature = null;
    private final List<View> boundMedCards = new ArrayList<>();
    @Nullable
    private String lastDateText = null;
    @Nullable
    private Boolean lastNotifEnabled = null;
    @Nullable
    private Boolean lastSoundMuted = null;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentRemediosBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);
        UiHelpers.applyAdaptiveMaxWidth(binding.remediosContentColumn);

        binding.btnRemediosAdd.setOnClickListener(v ->
                UiHelpers.showBottomSheetSafely(getParentFragmentManager(),
                        MedicationEditorBottomSheet.newInstance(null), MedicationEditorBottomSheet.TAG));

        binding.btnRemediosNotify.setOnClickListener(v -> {
            NinhoUiState s = viewModel.getUiState().getValue();
            if (s != null && s.notificationsEnabled) {
                viewModel.sendTestNotification();
            } else if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).requestNotificationsPermission();
            }
        });

        binding.btnRemediosMute.setOnClickListener(v -> viewModel.toggleMute());

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindUiState);
    }

    private void bindUiState(NinhoUiState state) {
        if (state == null || binding == null) return;

        String dateText = "Agenda de " + TimeUtils.formatDateBR(TimeUtils.getTodayKey(state.nowMs));
        if (!dateText.equals(lastDateText)) {
            lastDateText = dateText;
            binding.tvRemediosDate.setText(dateText);
        }

        if (lastNotifEnabled == null || lastNotifEnabled != state.notificationsEnabled) {
            lastNotifEnabled = state.notificationsEnabled;
            binding.btnRemediosNotify.setText(state.notificationsEnabled ? "Testar" : "Avisos");
            binding.btnRemediosNotify.setIconResource(state.notificationsEnabled
                    ? R.drawable.ic_check_circle : R.drawable.ic_notifications_active);
        }

        if (lastSoundMuted == null || lastSoundMuted != state.soundMuted) {
            lastSoundMuted = state.soundMuted;
            binding.btnRemediosMute.setText(state.soundMuted ? "Mudo" : "Som");
            binding.btnRemediosMute.setIconResource(state.soundMuted
                    ? R.drawable.ic_volume_off : R.drawable.ic_volume_up);
        }

        List<MedicationConfig> meds = MedicationService.getActiveMedications(state.settings);
        if (meds.isEmpty()) {
            lastMedSignature = "";
            boundMedCards.clear();
            binding.remediosListContainer.removeAllViews();
            binding.cardRemediosEmpty.setVisibility(View.VISIBLE);
            return;
        }
        binding.cardRemediosEmpty.setVisibility(View.GONE);

        List<MedicationDailySchedule> schedules = new ArrayList<>(meds.size());
        for (MedicationConfig med : meds) {
            schedules.add(MedicationService.computeMedicationSchedule(med, state.todayEvents, state.nowMs));
        }

        String signature = UiHelpers.computeMedScheduleSignature(schedules);
        if (!signature.equals(lastMedSignature) || boundMedCards.size() != schedules.size()) {
            lastMedSignature = signature;
            boundMedCards.clear();
            binding.remediosListContainer.removeAllViews();
            LayoutInflater inflater = LayoutInflater.from(requireContext());
            for (MedicationDailySchedule sched : schedules) {
                View card = UiHelpers.inflateAndBindMedicationCard(
                        inflater,
                        binding.remediosListContainer,
                        sched,
                        state.nowMs,
                        true,
                        new UiHelpers.MedicationCardCallbacks() {
                            @Override
                            public void onGiveDose(MedicationConfig m, int doseNumber) {
                                viewModel.giveMedication(m, doseNumber);
                            }

                            @Override
                            public void onEditMedication(MedicationConfig m) {
                                UiHelpers.showBottomSheetSafely(getParentFragmentManager(),
                                        MedicationEditorBottomSheet.newInstance(m.getId()),
                                        MedicationEditorBottomSheet.TAG);
                            }
                        }
                );
                boundMedCards.add(card);
                binding.remediosListContainer.addView(card);
            }
        } else {
            for (int i = 0; i < schedules.size(); i++) {
                UiHelpers.updateMedicationCardStatusBanner(boundMedCards.get(i), schedules.get(i), state.nowMs);
            }
        }
    }

    @Override
    public void onDestroyView() {
        lastMedSignature = null;
        boundMedCards.clear();
        lastDateText = null;
        lastNotifEnabled = null;
        lastSoundMuted = null;
        binding = null;
        super.onDestroyView();
    }
}
