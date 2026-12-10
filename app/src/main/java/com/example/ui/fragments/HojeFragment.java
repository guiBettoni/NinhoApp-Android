package com.example.ui.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.MainActivity;
import com.example.R;
import com.example.databinding.FragmentHojeBinding;
import com.example.domain.FeedingService;
import com.example.domain.FeedingService.FeedingCountdownState;
import com.example.domain.MedicationService;
import com.example.domain.MedicationService.MedicationDailySchedule;
import com.example.domain.TimeUtils;
import com.example.model.AppTab;
import com.example.model.BabyEvent;
import com.example.model.DiaperType;
import com.example.model.EventCategory;
import com.example.model.MedicationConfig;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.sheets.FeedingBottomSheet;
import com.example.ui.sheets.IntervalBottomSheet;
import com.example.ui.sheets.PumpingBottomSheet;
import com.example.ui.views.UiHelpers;

import java.util.ArrayList;
import java.util.List;

public class HojeFragment extends Fragment {
    private FragmentHojeBinding binding;
    private NinhoViewModel viewModel;

    @Nullable
    private String lastMedSignature = null;
    private final List<View> boundMedCards = new ArrayList<>();
    @Nullable
    private Boolean lastNotifEnabled = null;
    @Nullable
    private Boolean lastActiveFeeding = null;
    @Nullable
    private Boolean lastActiveSleep = null;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentHojeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);
        UiHelpers.applyAdaptiveMaxWidth(binding.hojeContentColumn);

        binding.btnHeroInterval.setOnClickListener(v ->
                UiHelpers.showBottomSheetSafely(getParentFragmentManager(),
                        IntervalBottomSheet.newInstance(), IntervalBottomSheet.TAG));

        View.OnClickListener openFeeding = v ->
                UiHelpers.showBottomSheetSafely(getParentFragmentManager(),
                        FeedingBottomSheet.newInstance(), FeedingBottomSheet.TAG);

        binding.btnHeroRegisterFeeding.setOnClickListener(openFeeding);
        binding.btnOverdueRegister.setOnClickListener(openFeeding);
        binding.cardActionFeeding.setOnClickListener(openFeeding);

        binding.btnSnooze10.setOnClickListener(v -> viewModel.snoozeFeeding(10));
        binding.btnSnooze15.setOnClickListener(v -> viewModel.snoozeFeeding(15));
        binding.btnCancelSnooze.setOnClickListener(v -> viewModel.cancelSnooze());

        binding.btnHeroAlerts.setOnClickListener(v -> {
            NinhoUiState s = viewModel.getUiState().getValue();
            if (s != null && s.notificationsEnabled) {
                viewModel.sendTestNotification();
            } else if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).requestNotificationsPermission();
            }
        });

        binding.cardActionSleep.setOnClickListener(v -> viewModel.toggleSleep());
        binding.cardActionPumping.setOnClickListener(v ->
                UiHelpers.showBottomSheetSafely(getParentFragmentManager(),
                        PumpingBottomSheet.newInstance(), PumpingBottomSheet.TAG));

        binding.btnDiaperXixi.setOnClickListener(v -> viewModel.quickDiaper(DiaperType.XIXI));
        binding.btnDiaperCoco.setOnClickListener(v -> viewModel.quickDiaper(DiaperType.COCO));
        binding.btnDiaperUndo.setOnClickListener(v -> {
            NinhoUiState s = viewModel.getUiState().getValue();
            if (s != null && s.lastDiaperFeedback != null) {
                viewModel.undoDiaper(s.lastDiaperFeedback.id);
            }
        });

        binding.btnHojeViewAllMeds.setOnClickListener(v -> viewModel.setActiveTab(AppTab.REMEDIOS));

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindUiState);
    }

    private void bindUiState(NinhoUiState state) {
        if (state == null || binding == null) return;
        Context ctx = requireContext();

        FeedingCountdownState cd = FeedingService.computeFeedingCountdown(
                state.latestFeeding, state.settings, state.nowMs);

        binding.tvHeroInterval.setText("A cada "
                + TimeUtils.formatIntervalLabel(state.settings.getFeedingIntervalMinutes()));

        // Hero Ring & Overdue Banner
        if (!cd.hasFeeding) {
            binding.cardOverdueBanner.setVisibility(View.GONE);
            binding.heroRingCountdownContent.setVisibility(View.GONE);
            binding.heroRingEmptyContent.setVisibility(View.VISIBLE);
            binding.heroProgressRing.setProgress(0f);
            binding.tvHeroKicker.setText("PRIMEIRA MAMADA");
            binding.tvHeroSummary.setText("Prontos para registrar a primeira mamada?");
            binding.tvHeroLastFeedingTime.setVisibility(View.GONE);
            binding.tvHeroSuggestedSide.setVisibility(View.GONE);
            binding.btnSnooze10.setVisibility(View.GONE);
            binding.btnSnooze15.setVisibility(View.GONE);
            binding.btnCancelSnooze.setVisibility(View.GONE);
        } else {
            binding.heroRingCountdownContent.setVisibility(View.VISIBLE);
            binding.heroRingEmptyContent.setVisibility(View.GONE);
            binding.heroProgressRing.setProgress(cd.progressRatio);

            binding.btnSnooze10.setVisibility(View.VISIBLE);
            binding.btnSnooze15.setVisibility(View.VISIBLE);
            binding.btnCancelSnooze.setVisibility(cd.hasActiveSnooze ? View.VISIBLE : View.GONE);

            if (cd.isOverdue) {
                binding.cardOverdueBanner.setVisibility(View.VISIBLE);
                binding.tvOverdueTitle.setText("Hora da mamada · +" + TimeUtils.formatCountdownHMS(cd.remainingMs));
                binding.tvHeroKicker.setText("MAMADA PRONTA");
                binding.tvRingCaption.setText("atraso");
                binding.tvRingHms.setText("+" + TimeUtils.formatCountdownHMS(cd.remainingMs));
            } else {
                binding.cardOverdueBanner.setVisibility(View.GONE);
                binding.tvHeroKicker.setText("PRÓXIMA MAMADA");
                binding.tvRingCaption.setText("faltam");
                binding.tvRingHms.setText(TimeUtils.formatCountdownHMS(cd.remainingMs));
            }

            if (cd.effectiveTargetMs != null) {
                binding.tvRingTargetTime.setText("às " + TimeUtils.formatTimeHM(cd.effectiveTargetMs));
            }
            binding.tvHeroSummary.setText(TimeUtils.formatRelativeAgo(
                    state.latestFeeding.getTimestamp(), state.nowMs) + " · " + cd.lastSideLabel);
            binding.tvHeroLastFeedingTime.setVisibility(View.VISIBLE);
            binding.tvHeroLastFeedingTime.setText("Última mamada às "
                    + TimeUtils.formatTimeHM(state.latestFeeding.getTimestamp()));
            binding.tvHeroSuggestedSide.setVisibility(View.VISIBLE);
            binding.tvHeroSuggestedSide.setText("Sugestão: " + cd.suggestedNextBreast.getWireName());
        }

        if (lastNotifEnabled == null || lastNotifEnabled != state.notificationsEnabled) {
            lastNotifEnabled = state.notificationsEnabled;
            binding.btnHeroAlerts.setText(state.notificationsEnabled ? "Alertas" : "Ativar avisos");
            binding.btnHeroAlerts.setIconResource(state.notificationsEnabled
                    ? R.drawable.ic_check_circle : R.drawable.ic_notifications_active);
        }

        // Daily counters
        int feedingCount = 0;
        int sleepMinTotal = 0;
        int sleepCount = 0;
        int pumpMlTotal = 0;
        int xixiCount = 0;
        int cocoCount = 0;

        for (BabyEvent ev : state.todayEvents) {
            if (ev.isDeleted()) continue;
            if (ev.getCategory() == EventCategory.FEEDING) {
                feedingCount++;
            } else if (ev.getCategory() == EventCategory.SLEEP) {
                sleepCount++;
                sleepMinTotal += ev.getDurationMinutes() != null ? ev.getDurationMinutes() : 0;
            } else if (ev.getCategory() == EventCategory.PUMPING) {
                pumpMlTotal += ev.getVolumeMl() != null ? ev.getVolumeMl() : 0;
            } else if (ev.getCategory() == EventCategory.DIAPER && ev.getDiaperType() != null) {
                switch (ev.getDiaperType()) {
                    case XIXI: xixiCount++; break;
                    case COCO: cocoCount++; break;
                    case AMBOS: xixiCount++; cocoCount++; break;
                }
            }
        }

        Long activeFeedingStart = state.settings.getActiveFeedingStart();
        boolean isFeedingActive = activeFeedingStart != null;
        if (lastActiveFeeding == null || lastActiveFeeding != isFeedingActive) {
            lastActiveFeeding = isFeedingActive;
            binding.cardActionFeeding.setCardBackgroundColor(ContextCompat.getColor(ctx,
                    isFeedingActive ? R.color.nursery_blush_badge_bg : R.color.nursery_card));
            binding.cardActionFeeding.setStrokeColor(ContextCompat.getColor(ctx,
                    isFeedingActive ? R.color.nursery_blush : R.color.nursery_card_border));
            binding.cardActionFeeding.setStrokeWidth(UiHelpers.dp(ctx, isFeedingActive ? 2 : 1));
        }
        if (isFeedingActive) {
            long elapsed = Math.max(0L, state.nowMs - activeFeedingStart);
            binding.tvActionFeedingTitle.setText("Mamando agora");
            binding.tvActionFeedingSub.setText("Toque para concluir · " + TimeUtils.formatCountdownHMS(elapsed));
            binding.tvActionFeedingBadge.setText("Ao vivo");
        } else {
            binding.tvActionFeedingTitle.setText("Mamada");
            binding.tvActionFeedingSub.setText("Peito ou mamadeira");
            binding.tvActionFeedingBadge.setText(feedingCount + " hoje");
        }

        Long activeSleepStart = state.settings.getActiveSleepStart();
        boolean isSleepActive = activeSleepStart != null;
        if (lastActiveSleep == null || lastActiveSleep != isSleepActive) {
            lastActiveSleep = isSleepActive;
            binding.cardActionSleep.setCardBackgroundColor(ContextCompat.getColor(ctx,
                    isSleepActive ? R.color.nursery_baby_blue_badge_bg : R.color.nursery_card));
            binding.cardActionSleep.setStrokeColor(ContextCompat.getColor(ctx,
                    isSleepActive ? R.color.nursery_baby_blue : R.color.nursery_card_border));
            binding.cardActionSleep.setStrokeWidth(UiHelpers.dp(ctx, isSleepActive ? 2 : 1));
        }
        if (isSleepActive) {
            long elapsed = Math.max(0L, state.nowMs - activeSleepStart);
            binding.tvActionSleepTitle.setText("Dormindo agora");
            binding.tvActionSleepSub.setText("Há " + TimeUtils.formatCountdownHMS(elapsed));
            binding.tvActionSleepBadge.setText("Acordar");
        } else {
            binding.tvActionSleepTitle.setText("Soninho");
            String sleepSummary = sleepCount > 0
                    ? sleepCount + " sonecas · " + TimeUtils.formatDurationHuman(sleepMinTotal * 60_000L)
                    : "Iniciar ou concluir soneca";
            binding.tvActionSleepSub.setText(sleepSummary);
            binding.tvActionSleepBadge.setText("Dormir");
        }

        binding.tvActionPumpingBadge.setText(pumpMlTotal + " mL hoje");
        binding.tvActionDiaperSub.setText("Hoje: " + xixiCount + " xixi · " + cocoCount + " cocô");

        boolean showUndo = state.lastDiaperFeedback != null && state.lastDiaperFeedback.expiresAt > state.nowMs;
        binding.btnDiaperUndo.setVisibility(showUndo ? View.VISIBLE : View.GONE);

        // Today's Medications Section (only re-inflate when configs or doses change)
        List<MedicationConfig> meds = MedicationService.getActiveMedications(state.settings);
        List<MedicationDailySchedule> schedules = new ArrayList<>(meds.size());
        for (MedicationConfig med : meds) {
            schedules.add(MedicationService.computeMedicationSchedule(med, state.todayEvents, state.nowMs));
        }
        String signature = UiHelpers.computeMedScheduleSignature(schedules);
        if (!signature.equals(lastMedSignature) || boundMedCards.size() != schedules.size()) {
            lastMedSignature = signature;
            boundMedCards.clear();
            binding.hojeMedsContainer.removeAllViews();
            LayoutInflater inflater = LayoutInflater.from(ctx);
            for (MedicationDailySchedule sched : schedules) {
                View card = UiHelpers.inflateAndBindMedicationCard(
                        inflater,
                        binding.hojeMedsContainer,
                        sched,
                        state.nowMs,
                        false,
                        new UiHelpers.MedicationCardCallbacks() {
                            @Override
                            public void onGiveDose(MedicationConfig m, int doseNumber) {
                                viewModel.giveMedication(m, doseNumber);
                            }

                            @Override
                            public void onEditMedication(MedicationConfig m) {
                                // Editing is handled inside RemediosFragment
                            }
                        }
                );
                boundMedCards.add(card);
                binding.hojeMedsContainer.addView(card);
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
        lastNotifEnabled = null;
        lastActiveFeeding = null;
        lastActiveSleep = null;
        binding = null;
        super.onDestroyView();
    }
}
