package com.example.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.R;
import com.example.databinding.FragmentHistoricoBinding;
import com.example.domain.FeedingService;
import com.example.domain.TimeUtils;
import com.example.model.BabyEvent;
import com.example.model.EventCategory;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.sheets.EditEventBottomSheet;
import com.example.ui.views.UiHelpers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class HistoricoFragment extends Fragment {
    private FragmentHistoricoBinding binding;
    private NinhoViewModel viewModel;
    private HistoricoAdapter adapter;
    @Nullable
    private EventCategory selectedFilter = null;
    private boolean forceNextBind = true;
    private List<BabyEvent> lastEventsRef = null;
    @Nullable
    private EventCategory lastFilter = null;
    private String lastTodayKey = null;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentHistoricoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);
        UiHelpers.applyAdaptiveMaxWidth(binding.historicoContentColumn);
        UiHelpers.applyRoundedBg(binding.tvHistoricoCount, R.color.nursery_surface, 12f);

        adapter = new HistoricoAdapter(new HistoricoAdapter.EventActionListener() {
            @Override
            public void onEdit(BabyEvent event) {
                UiHelpers.showBottomSheetSafely(getParentFragmentManager(),
                        EditEventBottomSheet.newInstance(event.getId()),
                        EditEventBottomSheet.TAG);
            }

            @Override
            public void onDelete(BabyEvent event) {
                viewModel.deleteEventById(event.getId());
            }
        });

        binding.rvHistorico.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHistorico.setAdapter(adapter);

        forceNextBind = true;
        renderFilterChips();
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindUiState);
    }

    private void renderFilterChips() {
        if (binding == null) return;
        binding.historicoFilterRow.removeAllViews();

        binding.historicoFilterRow.addView(UiHelpers.createPillChip(
                requireContext(),
                "Todos",
                selectedFilter == null,
                R.color.nursery_blush_badge_bg,
                R.color.nursery_blush,
                v -> {
                    selectedFilter = null;
                    forceNextBind = true;
                    renderFilterChips();
                    bindUiState(viewModel.getUiState().getValue());
                }
        ));

        EventCategory[] order = {
                EventCategory.FEEDING,
                EventCategory.SLEEP,
                EventCategory.PUMPING,
                EventCategory.DIAPER,
                EventCategory.MEDICATION
                ,EventCategory.OCCURRENCE
        };
        for (EventCategory cat : order) {
            binding.historicoFilterRow.addView(UiHelpers.createPillChip(
                    requireContext(),
                    cat.getLabel(),
                    selectedFilter == cat,
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        selectedFilter = cat;
                        forceNextBind = true;
                        renderFilterChips();
                        bindUiState(viewModel.getUiState().getValue());
                    }
            ));
        }
    }

    private void bindUiState(NinhoUiState state) {
        if (state == null || binding == null) return;

        String todayKey = TimeUtils.getTodayKey(state.nowMs);
        if (!forceNextBind
                && state.events == lastEventsRef
                && selectedFilter == lastFilter
                && todayKey.equals(lastTodayKey)) {
            return;
        }
        forceNextBind = false;
        lastEventsRef = state.events;
        lastFilter = selectedFilter;
        lastTodayKey = todayKey;

        List<BabyEvent> filtered = new ArrayList<>();
        for (BabyEvent ev : state.events) {
            if (!ev.isDeleted() && (selectedFilter == null || ev.getCategory() == selectedFilter)) {
                filtered.add(ev);
            }
        }

        binding.tvHistoricoCount.setText(filtered.size() + (filtered.size() == 1 ? " registro" : " registros"));

        if (filtered.isEmpty()) {
            binding.cardHistoricoEmpty.setVisibility(View.VISIBLE);
            binding.rvHistorico.setVisibility(View.GONE);
        } else {
            binding.cardHistoricoEmpty.setVisibility(View.GONE);
            binding.rvHistorico.setVisibility(View.VISIBLE);
            Map<String, Long> intervals = FeedingService.computeChronologicalFeedingIntervals(state.events);
            adapter.submitData(filtered, intervals, todayKey);
        }
    }

    @Override
    public void onDestroyView() {
        lastEventsRef = null;
        lastFilter = null;
        lastTodayKey = null;
        binding = null;
        super.onDestroyView();
    }
}
