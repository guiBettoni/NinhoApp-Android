package com.example;

import android.Manifest;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.lifecycle.ViewModelProvider;

import com.example.databinding.ActivityMainBinding;
import com.example.domain.TimeUtils;
import com.example.model.AppTab;
import com.example.model.BabyCareConstants;
import com.example.model.SyncState;
import com.example.model.ThemePreference;
import com.example.notifications.NurseryNotifier;
import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.ToastItem;
import com.example.ui.ToastTone;
import com.example.ui.fragments.HistoricoFragment;
import com.example.ui.fragments.HojeFragment;
import com.example.ui.fragments.LandingFragment;
import com.example.ui.fragments.PediatraFragment;
import com.example.ui.fragments.RemediosFragment;
import com.example.ui.views.UiHelpers;
import com.google.android.material.card.MaterialCardView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private NinhoViewModel viewModel;

    @Nullable
    private String currentScreenTag = null;
    @Nullable
    private String lastToastId = null;
    private int lastStatusBarTopPx = 0;
    private int lastNavBarBottomPx = 0;

    @Nullable
    private String lastTopGreeting = null;
    @Nullable
    private String lastTopBabyAge = null;
    @Nullable
    private String lastTopRoleCode = null;
    private int lastDotColorRes = 0;
    private int lastThemeIcon = 0;
    private boolean manualSyncInFlight = false;
    @Nullable
    private AppTab lastRenderedTab = null;

    private final ActivityResultLauncher<String> requestNotificationLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    viewModel.onNotificationPermissionResult(granted));

    private final ActivityResultLauncher<String> exportBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri == null) return;
                viewModel.exportBackupJson(json -> writeJsonToUri(uri, json));
            });

    private final ActivityResultLauncher<String[]> importBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                String raw = readTextFromUri(uri);
                if (raw == null) {
                    viewModel.setBackupStatusMessage("Não foi possível ler o arquivo selecionado.");
                    return;
                }
                viewModel.importBackupJson(raw, (count, err) -> {
                    if (err != null) {
                        viewModel.setBackupStatusMessage("Arquivo inválido: " + err.getMessage());
                    } else {
                        viewModel.setBackupStatusMessage("Restaurados " + count + " registros com sucesso.");
                    }
                });
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        NurseryNotifier.ensureChannel(this);
        viewModel = new ViewModelProvider(this).get(NinhoViewModel.class);

        Fragment existing = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (existing != null) {
            currentScreenTag = existing.getTag();
        }

        setupInsets();
        setupNavigationClicks();
        setupBackNavigation();

        viewModel.getUiState().observe(this, this::renderUiState);
    }

    private void setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            lastStatusBarTopPx = bars.top;
            lastNavBarBottomPx = bars.bottom;

            binding.topBarContainer.setPadding(bars.left, bars.top, bars.right, 0);
            binding.toastWrapper.setPadding(
                    UiHelpers.dp(this, 16) + bars.left,
                    bars.top + UiHelpers.dp(this, 10),
                    UiHelpers.dp(this, 16) + bars.right,
                    0
            );
            binding.bottomDockWrapper.setPadding(
                    UiHelpers.dp(this, 14) + bars.left,
                    0,
                    UiHelpers.dp(this, 14) + bars.right,
                    bars.bottom + UiHelpers.dp(this, 10)
            );
            applyFragmentContainerInsets();
            return windowInsets;
        });

        binding.bottomDock.post(() -> {
            View parent = (View) binding.bottomDock.getParent();
            if (parent == null) return;
            int maxPx = UiHelpers.dp(this, 520);
            int avail = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            if (avail > 0) {
                ViewGroup.LayoutParams lp = binding.bottomDock.getLayoutParams();
                lp.width = Math.min(avail, maxPx);
                binding.bottomDock.setLayoutParams(lp);
            }
        });
    }

    private void applyFragmentContainerInsets() {
        boolean isLanding = "landing".equals(currentScreenTag);
        binding.fragmentContainer.setPadding(
                0,
                isLanding ? lastStatusBarTopPx : 0,
                0,
                isLanding ? lastNavBarBottomPx : 0
        );
    }

    private void setupNavigationClicks() {
        binding.btnTopProfile.setOnClickListener(v -> viewModel.setShowLanding(true));
        binding.btnTopSyncPill.setOnClickListener(v -> syncFamilyNow());
        binding.btnTopTheme.setOnClickListener(v -> viewModel.cycleThemePreference());

        binding.syncSwipeRefresh.setColorSchemeResources(
                R.color.nursery_blush,
                R.color.nursery_baby_blue,
                R.color.nursery_sage
        );
        binding.syncSwipeRefresh.setOnChildScrollUpCallback(
                (parent, child) -> canCurrentContentScrollUp()
        );
        binding.syncSwipeRefresh.setOnRefreshListener(this::syncFamilyNow);

        binding.tabHoje.setOnClickListener(v -> viewModel.setActiveTab(AppTab.HOJE));
        binding.tabRemedios.setOnClickListener(v -> viewModel.setActiveTab(AppTab.REMEDIOS));
        binding.tabHistorico.setOnClickListener(v -> viewModel.setActiveTab(AppTab.HISTORICO));
        binding.tabPediatra.setOnClickListener(v -> viewModel.setActiveTab(AppTab.PEDIATRA));

        binding.toastCard.setOnClickListener(v -> viewModel.dismissToast());
    }

    private boolean canCurrentContentScrollUp() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        return current != null && canScrollUp(current.getView());
    }

    private boolean canScrollUp(@Nullable View view) {
        if (view == null || view.getVisibility() != View.VISIBLE) return false;
        if (view.canScrollVertically(-1)) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (canScrollUp(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private void syncFamilyNow() {
        if (manualSyncInFlight) return;
        NinhoUiState state = viewModel.getUiState().getValue();
        if (state == null || state.profile == null) {
            binding.syncSwipeRefresh.setRefreshing(false);
            return;
        }
        manualSyncInFlight = true;
        binding.syncSwipeRefresh.setRefreshing(true);
        viewModel.forceSyncNow(ok -> {
            manualSyncInFlight = false;
            if (binding == null) return;
            binding.syncSwipeRefresh.setRefreshing(false);
            viewModel.showToast(
                    ok ? "Está tudo atualizado entre vocês." : "Não consegui atualizar agora. Confira a conexão.",
                    ok ? ToastTone.SUCCESS : ToastTone.INFO,
                    null,
                    BabyCareConstants.TOAST_DEFAULT_MS
            );
        });
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                NinhoUiState state = viewModel.getUiState().getValue();
                if (state != null && state.showLanding && state.profile != null) {
                    viewModel.setShowLanding(false);
                } else if (state != null && state.profile != null && state.activeTab != AppTab.HOJE) {
                    viewModel.setActiveTab(AppTab.HOJE);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void renderUiState(NinhoUiState state) {
        if (state == null || binding == null) return;

        // Sync AppCompat DayNight mode without recreate loops
        int desiredNightMode;
        if (state.themePreference == ThemePreference.LIGHT) {
            desiredNightMode = AppCompatDelegate.MODE_NIGHT_NO;
        } else if (state.themePreference == ThemePreference.DARK) {
            desiredNightMode = AppCompatDelegate.MODE_NIGHT_YES;
        } else {
            desiredNightMode = state.isDark
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO;
        }
        if (AppCompatDelegate.getDefaultNightMode() != desiredNightMode) {
            AppCompatDelegate.setDefaultNightMode(desiredNightMode);
        }

        boolean showLandingScreen = state.profile == null || state.showLanding;
        binding.topBarContainer.setVisibility(showLandingScreen ? View.GONE : View.VISIBLE);
        binding.bottomDockWrapper.setVisibility(showLandingScreen ? View.GONE : View.VISIBLE);

        // Screen routing
        String nextTag;
        if (showLandingScreen) {
            nextTag = "landing";
        } else {
            switch (state.activeTab) {
                case REMEDIOS: nextTag = "remedios"; break;
                case HISTORICO: nextTag = "historico"; break;
                case PEDIATRA: nextTag = "pediatra"; break;
                case HOJE:
                default: nextTag = "hoje"; break;
            }
        }

        if (!nextTag.equals(currentScreenTag)) {
            androidx.fragment.app.FragmentManager fm = getSupportFragmentManager();
            if (!fm.isDestroyed()) {
                currentScreenTag = nextTag;
                Fragment target;
                switch (nextTag) {
                    case "landing": target = new LandingFragment(); break;
                    case "remedios": target = new RemediosFragment(); break;
                    case "historico": target = new HistoricoFragment(); break;
                    case "pediatra": target = new PediatraFragment(); break;
                    case "hoje":
                    default: target = new HojeFragment(); break;
                }
                androidx.fragment.app.FragmentTransaction tx = fm.beginTransaction()
                        .replace(R.id.fragment_container, target, nextTag);
                if (fm.isStateSaved()) {
                    tx.commitAllowingStateLoss();
                } else {
                    tx.commit();
                }
                applyFragmentContainerInsets();
            }
        }

        // Top Bar Content (diffed to skip redundant updates on 1-second ticks)
        if (!showLandingScreen && state.profile != null) {
            String greeting = TimeUtils.getNurseryGreeting(state.profile.getRole(), state.nowMs);
            if (!greeting.equals(lastTopGreeting)) {
                lastTopGreeting = greeting;
                binding.tvTopGreeting.setText(greeting);
            }

            String babyName = state.profile.getBabyName().trim().isEmpty()
                    ? BabyCareConstants.APP_BABY_DEFAULT_NAME
                    : state.profile.getBabyName();
            String age = TimeUtils.formatBabyAgeLabel(state.profile.getBirthDate(), state.nowMs);
            String babyAge = babyName + " · " + age;
            if (!babyAge.equals(lastTopBabyAge)) {
                lastTopBabyAge = babyAge;
                binding.tvTopBabyAge.setText(babyAge);
            }

            String roleCode = state.profile.getRole().getLabel()
                    + " · " + state.profile.getFamilyCode();
            if (!roleCode.equals(lastTopRoleCode)) {
                lastTopRoleCode = roleCode;
                binding.tvTopRoleCode.setText(roleCode);
            }

            int dotColorRes;
            if (state.syncState == SyncState.CONNECTED) {
                dotColorRes = R.color.nursery_connected_dot;
            } else if (state.syncState == SyncState.SYNCING || state.syncState == SyncState.RECONNECTING) {
                dotColorRes = R.color.nursery_pending_dot;
            } else {
                dotColorRes = R.color.nursery_text_muted;
            }
            if (dotColorRes != lastDotColorRes) {
                lastDotColorRes = dotColorRes;
                binding.viewTopSyncDot.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(this, dotColorRes)));
            }

            int themeIcon;
            switch (state.themePreference) {
                case DARK: themeIcon = R.drawable.ic_dark_mode; break;
                case AUTO: themeIcon = R.drawable.ic_auto_awesome; break;
                case LIGHT:
                default: themeIcon = R.drawable.ic_light_mode; break;
            }
            if (themeIcon != lastThemeIcon) {
                lastThemeIcon = themeIcon;
                binding.ivTopTheme.setImageResource(themeIcon);
            }
        }

        // Bottom Dock active state
        if (lastRenderedTab != state.activeTab) {
            lastRenderedTab = state.activeTab;
            renderTabItem(binding.tabHoje, binding.ivTabHoje, binding.tvTabHoje, state.activeTab == AppTab.HOJE);
            renderTabItem(binding.tabRemedios, binding.ivTabRemedios, binding.tvTabRemedios, state.activeTab == AppTab.REMEDIOS);
            renderTabItem(binding.tabHistorico, binding.ivTabHistorico, binding.tvTabHistorico, state.activeTab == AppTab.HISTORICO);
            renderTabItem(binding.tabPediatra, binding.ivTabPediatra, binding.tvTabPediatra, state.activeTab == AppTab.PEDIATRA);
        }

        // Affection Burst
        binding.affectionBurst.triggerIfChanged(state.affectionTick);

        // Dynamic Toast
        renderToast(state.toast);
    }

    private void renderTabItem(MaterialCardView card, ImageView icon, TextView label, boolean selected) {
        int activeBg = ContextCompat.getColor(this, R.color.nursery_blush_badge_bg);
        int activeText = ContextCompat.getColor(this, R.color.nursery_text_primary);
        int mutedText = ContextCompat.getColor(this, R.color.nursery_text_muted);

        card.setCardBackgroundColor(selected ? activeBg : Color.TRANSPARENT);
        icon.setColorFilter(selected ? activeText : mutedText);
        label.setTextColor(selected ? activeText : mutedText);
        label.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void renderToast(@Nullable ToastItem toast) {
        if (toast == null) {
            lastToastId = null;
            binding.toastWrapper.setVisibility(View.GONE);
            return;
        }
        binding.tvToastMessage.setText(toast.message);

        int iconRes;
        int tintRes;
        if (toast.tone == ToastTone.SYNC) {
            iconRes = R.drawable.ic_auto_awesome;
            tintRes = R.color.nursery_baby_blue_badge_text;
        } else if (toast.tone == ToastTone.INFO) {
            iconRes = R.drawable.ic_notifications_active;
            tintRes = R.color.nursery_blush_badge_text;
        } else {
            iconRes = R.drawable.ic_check;
            tintRes = R.color.nursery_sage_badge_text;
        }
        binding.ivToastIcon.setImageResource(iconRes);
        binding.ivToastIcon.setColorFilter(ContextCompat.getColor(this, tintRes));

        if (toast.onUndo != null) {
            binding.btnToastUndo.setVisibility(View.VISIBLE);
            binding.btnToastUndo.setOnClickListener(v -> {
                toast.onUndo.run();
                viewModel.dismissToast();
            });
        } else {
            binding.btnToastUndo.setVisibility(View.GONE);
        }

        if (!toast.id.equals(lastToastId)) {
            lastToastId = toast.id;
            binding.toastWrapper.setVisibility(View.VISIBLE);
            binding.toastWrapper.setAlpha(0f);
            binding.toastWrapper.setTranslationY(-UiHelpers.dp(this, 16));
            binding.toastWrapper.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(220L)
                    .start();
        }
    }

    public void requestNotificationsPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (NurseryNotifier.hasNotificationPermission(this)) {
                viewModel.onNotificationPermissionResult(true);
            } else {
                requestNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        } else {
            viewModel.onNotificationPermissionResult(true);
        }
    }

    public void launchBackupExport() {
        String date = TimeUtils.getTodayKey(System.currentTimeMillis());
        exportBackupLauncher.launch("ninho-backup-" + date + ".json");
    }

    public void launchBackupImport() {
        importBackupLauncher.launch(new String[]{"application/json", "text/plain", "*/*"});
    }

    private void writeJsonToUri(@NonNull Uri uri, @NonNull String json) {
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os != null) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
                os.flush();
                viewModel.showToast("Cópia salva com sucesso", ToastTone.SUCCESS, null,
                        BabyCareConstants.TOAST_DEFAULT_MS);
            }
        } catch (Exception e) {
            viewModel.showToast("Erro ao salvar cópia", ToastTone.INFO, null,
                    BabyCareConstants.TOAST_DEFAULT_MS);
        }
    }

    @Nullable
    private String readTextFromUri(@NonNull Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n = is.read(chunk)) != -1) {
                buffer.write(chunk, 0, n);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return null;
        }
    }
}
