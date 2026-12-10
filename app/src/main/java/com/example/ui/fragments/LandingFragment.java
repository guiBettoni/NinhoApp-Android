package com.example.ui.fragments;

import android.app.DatePickerDialog;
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
import com.example.databinding.FragmentLandingBinding;
import com.example.domain.TimeUtils;
import com.example.domain.Validators;
import com.example.model.AppTab;
import com.example.model.BabyCareConstants;
import com.example.model.FamilyProfile;
import com.example.model.ParentRole;
import com.example.model.SyncState;
import com.example.model.ThemePreference;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.ToastTone;
import com.example.ui.views.UiHelpers;

import java.util.Calendar;
import java.util.Locale;

public class LandingFragment extends Fragment {
    private FragmentLandingBinding binding;
    private NinhoViewModel viewModel;

    private ParentRole selectedRole = ParentRole.MAE;
    private String selectedBirthDate = null;
    private int pendingIntervalMin = BabyCareConstants.DEFAULT_FEEDING_INTERVAL_MIN;
    private boolean initializedForm = false;
    private int lastIntervalRendered = -1;
    @Nullable
    private ThemePreference lastThemePref = null;
    @Nullable
    private Boolean lastNotifEnabled = null;
    @Nullable
    private Boolean lastSoundMuted = null;
    @Nullable
    private String lastSyncText = null;
    @Nullable
    private Boolean lastSyncingNow = null;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentLandingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(NinhoViewModel.class);
        UiHelpers.applyAdaptiveMaxWidth(binding.landingContentColumn);
        if (savedInstanceState != null) {
            String savedRole = savedInstanceState.getString("role");
            if (savedRole != null) selectedRole = ParentRole.fromWire(savedRole) != null ? ParentRole.fromWire(savedRole) : ParentRole.MAE;
            selectedBirthDate = savedInstanceState.getString("birth_date");
            pendingIntervalMin = savedInstanceState.getInt("pending_interval", BabyCareConstants.DEFAULT_FEEDING_INTERVAL_MIN);
        }

        binding.btnLandingBack.setOnClickListener(v -> viewModel.setShowLanding(false));
        binding.btnThemeLight.setOnClickListener(v -> viewModel.setThemePreference(ThemePreference.LIGHT));
        binding.btnThemeDark.setOnClickListener(v -> viewModel.setThemePreference(ThemePreference.DARK));
        binding.btnThemeAuto.setOnClickListener(v -> viewModel.setThemePreference(ThemePreference.AUTO));

        binding.cardRoleMae.setOnClickListener(v -> {
            selectedRole = ParentRole.MAE;
            renderRoleCards();
        });
        binding.cardRolePai.setOnClickListener(v -> {
            selectedRole = ParentRole.PAI;
            renderRoleCards();
        });

        binding.btnPickBirthdate.setOnClickListener(v -> openBirthDatePicker());
        binding.btnClearBirthdate.setOnClickListener(v -> {
            selectedBirthDate = null;
            renderBirthDateLabel();
        });

        binding.btnSubmitProfile.setOnClickListener(v -> submitProfile());

        binding.btnLandingNotify.setOnClickListener(v -> {
            NinhoUiState s = viewModel.getUiState().getValue();
            if (s != null && s.notificationsEnabled) {
                viewModel.sendTestNotification();
            } else if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).requestNotificationsPermission();
            }
        });

        binding.btnLandingMute.setOnClickListener(v -> viewModel.toggleMute());

        binding.btnLandingSyncNow.setOnClickListener(v ->
                viewModel.forceSyncNow(ok -> viewModel.showToast(
                        ok ? "Sincronizado com sucesso" : "Sem conexão no momento",
                        ok ? ToastTone.SUCCESS : ToastTone.INFO,
                        null,
                        BabyCareConstants.TOAST_DEFAULT_MS
                )));

        renderRoleCards();
        renderBirthDateLabel();
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::bindUiState);
    }

    private void bindUiState(NinhoUiState state) {
        if (state == null || binding == null) return;

        boolean hasProfile = state.profile != null;
        binding.btnLandingBack.setVisibility(hasProfile ? View.VISIBLE : View.GONE);
        binding.tvLandingBrandBadge.setVisibility(hasProfile ? View.GONE : View.VISIBLE);
        binding.landingSyncSection.setVisibility(hasProfile ? View.VISIBLE : View.GONE);

        if (hasProfile && !initializedForm) {
            initializedForm = true;
            selectedRole = state.profile.getRole();
            selectedBirthDate = state.profile.getBirthDate();
            binding.etBabyName.setText(state.profile.getBabyName());
            binding.etFamilyCode.setText(state.profile.getFamilyCode());
            binding.tvLandingTitle.setText("Cantinho de " + state.profile.getBabyName());
            binding.btnSubmitProfile.setText("Salvar alterações");
            renderRoleCards();
            renderBirthDateLabel();
        } else if (!hasProfile) {
            binding.tvLandingTitle.setText("Bem-vindo ao Ninho");
            binding.btnSubmitProfile.setText("Entrar no Ninho");
        }

        if (lastThemePref != state.themePreference) {
            lastThemePref = state.themePreference;
            renderThemeBar(state.themePreference);
        }

        int intervalMin = hasProfile ? state.settings.getFeedingIntervalMinutes() : pendingIntervalMin;
        if (lastIntervalRendered != intervalMin) {
            lastIntervalRendered = intervalMin;
            renderIntervalPresets(intervalMin);
        }

        if (lastNotifEnabled == null || lastNotifEnabled != state.notificationsEnabled) {
            lastNotifEnabled = state.notificationsEnabled;
            binding.btnLandingNotify.setText(state.notificationsEnabled ? "Testar aviso" : "Ativar avisos");
            binding.btnLandingNotify.setIconResource(state.notificationsEnabled
                    ? R.drawable.ic_check_circle : R.drawable.ic_notifications_active);
        }

        if (lastSoundMuted == null || lastSoundMuted != state.soundMuted) {
            lastSoundMuted = state.soundMuted;
            binding.btnLandingMute.setText(state.soundMuted ? "Silenciado" : "Som suave");
            binding.btnLandingMute.setIconResource(state.soundMuted
                    ? R.drawable.ic_volume_off : R.drawable.ic_volume_up);
        }

        if (hasProfile) {
            String syncText;
            if (state.isSyncingNow || state.syncState == SyncState.SYNCING) {
                syncText = "Atualizando os dados da família...";
            } else if (state.syncState == SyncState.CONNECTED) {
                String at = state.lastSyncedAt != null
                        ? " às " + TimeUtils.formatTimeHM(state.lastSyncedAt)
                        : "";
                syncText = "Tudo atualizado entre vocês" + at;
            } else if (state.syncState == SyncState.RECONNECTING) {
                syncText = "Tentando conectar novamente...";
            } else {
                syncText = "Sem conexão · os dados seguem salvos neste aparelho";
            }
            if (!syncText.equals(lastSyncText)) {
                lastSyncText = syncText;
                binding.tvLandingSyncStatus.setText(syncText);
            }
            if (lastSyncingNow == null || lastSyncingNow != state.isSyncingNow) {
                lastSyncingNow = state.isSyncingNow;
                binding.btnLandingSyncNow.setEnabled(!state.isSyncingNow);
            }
        }
    }

    private void renderThemeBar(ThemePreference pref) {
        int transparent = android.graphics.Color.TRANSPARENT;
        int primary = ContextCompat.getColor(requireContext(), R.color.nursery_text_primary);
        int secondary = ContextCompat.getColor(requireContext(), R.color.nursery_text_secondary);

        if (pref == ThemePreference.LIGHT) {
            UiHelpers.applyRoundedBg(binding.btnThemeLight, R.color.nursery_blush_badge_bg, 18f);
        } else {
            binding.btnThemeLight.setBackgroundColor(transparent);
        }
        binding.btnThemeLight.setTextColor(pref == ThemePreference.LIGHT ? primary : secondary);

        if (pref == ThemePreference.DARK) {
            UiHelpers.applyRoundedBg(binding.btnThemeDark, R.color.nursery_blush_badge_bg, 18f);
        } else {
            binding.btnThemeDark.setBackgroundColor(transparent);
        }
        binding.btnThemeDark.setTextColor(pref == ThemePreference.DARK ? primary : secondary);

        if (pref == ThemePreference.AUTO) {
            UiHelpers.applyRoundedBg(binding.btnThemeAuto, R.color.nursery_blush_badge_bg, 18f);
        } else {
            binding.btnThemeAuto.setBackgroundColor(transparent);
        }
        binding.btnThemeAuto.setTextColor(pref == ThemePreference.AUTO ? primary : secondary);
    }

    private void renderRoleCards() {
        int activeBg = ContextCompat.getColor(requireContext(), R.color.nursery_blush_badge_bg);
        int activeBorder = ContextCompat.getColor(requireContext(), R.color.nursery_blush);
        int idleBg = ContextCompat.getColor(requireContext(), R.color.nursery_surface);
        int idleBorder = ContextCompat.getColor(requireContext(), R.color.nursery_surface_border);
        int dp2 = UiHelpers.dp(requireContext(), 2);
        int dp1 = UiHelpers.dp(requireContext(), 1);

        boolean mae = selectedRole == ParentRole.MAE;
        binding.cardRoleMae.setCardBackgroundColor(mae ? activeBg : idleBg);
        binding.cardRoleMae.setStrokeColor(mae ? activeBorder : idleBorder);
        binding.cardRoleMae.setStrokeWidth(mae ? dp2 : dp1);

        binding.cardRolePai.setCardBackgroundColor(!mae ? activeBg : idleBg);
        binding.cardRolePai.setStrokeColor(!mae ? activeBorder : idleBorder);
        binding.cardRolePai.setStrokeWidth(!mae ? dp2 : dp1);
    }

    private void renderBirthDateLabel() {
        if (selectedBirthDate != null && !selectedBirthDate.isEmpty()) {
            binding.tvBirthdateValue.setText(TimeUtils.formatDateBR(selectedBirthDate));
            binding.tvBirthdateValue.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.nursery_text_primary));
            binding.btnClearBirthdate.setVisibility(View.VISIBLE);
        } else {
            binding.tvBirthdateValue.setText("Selecionar data de nascimento");
            binding.tvBirthdateValue.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.nursery_text_secondary));
            binding.btnClearBirthdate.setVisibility(View.GONE);
        }
    }

    private void renderIntervalPresets(int currentMin) {
        binding.landingIntervalPresets.removeAllViews();
        for (Integer min : BabyCareConstants.FEEDING_INTERVAL_PRESETS_MIN) {
            binding.landingIntervalPresets.addView(UiHelpers.createPillChip(
                    requireContext(),
                    TimeUtils.formatIntervalLabel(min),
                    currentMin == min,
                    R.color.nursery_blush_badge_bg,
                    R.color.nursery_blush,
                    v -> {
                        pendingIntervalMin = min;
                        NinhoUiState s = viewModel.getUiState().getValue();
                        if (s != null && s.profile != null) {
                            viewModel.updateFeedingInterval(min);
                        } else {
                            lastIntervalRendered = min;
                            renderIntervalPresets(min);
                        }
                    }
            ));
        }
    }

    private void openBirthDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (selectedBirthDate != null && selectedBirthDate.length() == 10) {
            try {
                String[] parts = selectedBirthDate.split("-");
                cal.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
            } catch (Exception ignored) {
            }
        }
        new DatePickerDialog(
                requireContext(),
                (dp, year, month, dayOfMonth) -> {
                    selectedBirthDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    renderBirthDateLabel();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void submitProfile() {
        String babyName = binding.etBabyName.getText() != null
                ? binding.etBabyName.getText().toString().trim() : "";
        String familyCode = binding.etFamilyCode.getText() != null
                ? binding.etFamilyCode.getText().toString().trim() : "";

        if (babyName.isEmpty()) {
            binding.tvLandingError.setText("Informe o nome do bebê para continuar.");
            binding.tvLandingError.setVisibility(View.VISIBLE);
            binding.etBabyName.requestFocus();
            return;
        }

        FamilyProfile raw = new FamilyProfile(
                selectedRole,
                familyCode,
                babyName,
                selectedBirthDate
        );
        FamilyProfile validated = Validators.validateProfile(raw);
        if (validated == null) {
            binding.tvLandingError.setText("Confira o código da família. Ele precisa ter pelo menos 3 caracteres.");
            binding.tvLandingError.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvLandingError.setVisibility(View.GONE);
        NinhoUiState s = viewModel.getUiState().getValue();
        Integer initialInterval = (s == null || s.profile == null) ? pendingIntervalMin : null;
        viewModel.completeProfile(validated, AppTab.HOJE, initialInterval);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("role", selectedRole.getLabel());
        outState.putString("birth_date", selectedBirthDate);
        outState.putInt("pending_interval", pendingIntervalMin);
    }

    @Override
    public void onDestroyView() {
        lastThemePref = null;
        lastNotifEnabled = null;
        lastSoundMuted = null;
        lastSyncText = null;
        lastSyncingNow = null;
        lastIntervalRendered = -1;
        binding = null;
        super.onDestroyView();
    }
}
