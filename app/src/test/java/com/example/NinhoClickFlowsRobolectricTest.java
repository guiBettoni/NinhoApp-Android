package com.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;

import com.example.ui.NinhoUiState;
import com.example.ui.NinhoViewModel;
import com.example.ui.sheets.EditEventBottomSheet;
import com.example.ui.sheets.FeedingBottomSheet;
import com.example.ui.sheets.IntervalBottomSheet;
import com.example.ui.sheets.MedicationEditorBottomSheet;
import com.example.ui.sheets.PumpingBottomSheet;
import com.google.android.material.textfield.TextInputEditText;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class NinhoClickFlowsRobolectricTest {

    private ActivityController<MainActivity> activeController;

    @Before
    public void resetNightModeAndPrefs() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        Context ctx = ApplicationProvider.getApplicationContext();
        if (ctx instanceof NinhoApplication) {
            ((NinhoApplication) ctx).getPreferencesStore().clearAll();
        } else {
            ctx.getSharedPreferences("ninho_prefs_v1", Context.MODE_PRIVATE).edit().clear().commit();
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @org.junit.After
    public void tearDown() {
        Context ctx = ApplicationProvider.getApplicationContext();
        if (ctx instanceof NinhoApplication) {
            ((NinhoApplication) ctx).getPreferencesStore().clearAll();
        } else {
            ctx.getSharedPreferences("ninho_prefs_v1", Context.MODE_PRIVATE).edit().clear().commit();
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        if (activeController != null) {
            try {
                activeController.pause().stop().destroy();
            } catch (Exception ignored) {
            }
            activeController = null;
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void settleMain(ActivityController<MainActivity> controller) {
        MainActivity activity = controller.get();
        activity.getSupportFragmentManager().executePendingTransactions();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        try {
            NinhoApplication app = (NinhoApplication) activity.getApplication();
            app.getRepository().getIoExecutor().submit(() -> {}).get(5, java.util.concurrent.TimeUnit.SECONDS);
            app.getRepository().getIoExecutor().submit(() -> {}).get(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        activity.getSupportFragmentManager().executePendingTransactions();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void layoutRecyclerView(RecyclerView rv) {
        rv.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.AT_MOST)
        );
        rv.layout(0, 0, 1080, 1920);
    }

    private static void awaitUiState(java.util.function.BooleanSupplier ready) {
        long deadline = System.currentTimeMillis() + 2_000L;
        while (!ready.getAsBoolean() && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    @Test
    public void testAllScreensSheetsAndItemClicksWithoutCrash() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create()
                .start()
                .resume()
                .visible();
        activeController = controller;
        MainActivity activity = controller.get();
        settleMain(controller);

        NinhoViewModel vm = new ViewModelProvider(activity).get(NinhoViewModel.class);

        // 1. Landing Screen clicks
        Fragment landing = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        assertNotNull(landing);
        assertEquals("com.example.ui.fragments.LandingFragment", landing.getClass().getName());
        View lv = landing.requireView();

        lv.findViewById(R.id.card_role_pai).performClick();
        lv.findViewById(R.id.card_role_mae).performClick();
        lv.findViewById(R.id.btn_pick_birthdate).performClick();
        lv.findViewById(R.id.btn_clear_birthdate).performClick();

        LinearLayout intervalPresets = lv.findViewById(R.id.landing_interval_presets);
        assertTrue(intervalPresets.getChildCount() > 0);
        intervalPresets.getChildAt(0).performClick();
        settleMain(controller);

        TextInputEditText etBaby = lv.findViewById(R.id.et_baby_name);
        TextInputEditText etCode = lv.findViewById(R.id.et_family_code);
        etCode.setText("helena_test_" + System.currentTimeMillis());

        lv.findViewById(R.id.btn_submit_profile).performClick();
        settleMain(controller);
        assertEquals(View.VISIBLE, lv.findViewById(R.id.tv_landing_error).getVisibility());
        assertEquals(null, vm.getUiState().getValue().profile);

        etBaby.setText("Bebê de teste");

        lv.findViewById(R.id.btn_landing_mute).performClick();
        lv.findViewById(R.id.btn_landing_notify).performClick();

        lv.findViewById(R.id.btn_submit_profile).performClick();
        settleMain(controller);

        assertTrue(vm.getUiState().getValue().events.isEmpty());
        assertTrue(vm.getUiState().getValue().settings.getMedications().isEmpty());

        // 2. Hoje screen loaded
        Fragment hoje = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        assertNotNull(hoje);
        View hv = hoje.requireView();

        hv.findViewById(R.id.btn_hero_alerts).performClick();
        settleMain(controller);

        // Interval BottomSheet
        hv.findViewById(R.id.btn_hero_interval).performClick();
        settleMain(controller);
        Fragment intervalSheet = activity.getSupportFragmentManager().findFragmentByTag(IntervalBottomSheet.TAG);
        assertNotNull(intervalSheet);
        View iv = intervalSheet.requireView();
        LinearLayout ivPresets = iv.findViewById(R.id.interval_presets_row);
        assertTrue(ivPresets.getChildCount() > 0);
        ivPresets.getChildAt(1).performClick();
        iv.findViewById(R.id.btn_interval_save).performClick();
        settleMain(controller);

        // Feeding BottomSheet: Breast + Live timer + Save
        hv.findViewById(R.id.btn_hero_register_feeding).performClick();
        settleMain(controller);
        Fragment feedSheet = activity.getSupportFragmentManager().findFragmentByTag(FeedingBottomSheet.TAG);
        assertNotNull(feedSheet);
        View fv = feedSheet.requireView();
        fv.findViewById(R.id.card_mode_mamadeira).performClick();
        LinearLayout bottleChips = fv.findViewById(R.id.feeding_bottle_type_chips);
        bottleChips.getChildAt(1).performClick();
        LinearLayout volPresets = fv.findViewById(R.id.feeding_volume_presets);
        volPresets.getChildAt(1).performClick();
        fv.findViewById(R.id.card_mode_peito).performClick();
        LinearLayout breastChips = fv.findViewById(R.id.feeding_breast_chips);
        breastChips.getChildAt(1).performClick();
        LinearLayout timePresets = fv.findViewById(R.id.feeding_time_presets);
        timePresets.getChildAt(0).performClick();
        fv.findViewById(R.id.btn_feeding_start_timer).performClick();
        settleMain(controller);

        // Reopen FeedingBottomSheet while live timer active and save
        hv.findViewById(R.id.card_action_feeding).performClick();
        settleMain(controller);
        feedSheet = activity.getSupportFragmentManager().findFragmentByTag(FeedingBottomSheet.TAG);
        assertNotNull(feedSheet);
        fv = feedSheet.requireView();
        assertEquals(View.VISIBLE, fv.findViewById(R.id.card_live_feeding_banner).getVisibility());
        fv.findViewById(R.id.btn_live_save).performClick();
        settleMain(controller);
        awaitUiState(() -> vm.getUiState().getValue() != null
                && vm.getUiState().getValue().latestFeeding != null);
        assertNotNull(vm.getUiState().getValue().latestFeeding);
        assertEquals(View.VISIBLE, hv.findViewById(R.id.tv_hero_last_feeding_time).getVisibility());
        assertTrue(((android.widget.TextView) hv.findViewById(R.id.tv_hero_last_feeding_time))
                .getText().toString().startsWith("Última mamada às "));

        // Snooze + Cancel snooze
        hv.findViewById(R.id.btn_snooze_10).performClick();
        settleMain(controller);
        hv.findViewById(R.id.btn_cancel_snooze).performClick();
        settleMain(controller);

        // Sleep start & stop
        hv.findViewById(R.id.card_action_sleep).performClick();
        settleMain(controller);
        hv.findViewById(R.id.card_action_sleep).performClick();
        settleMain(controller);

        // Pumping BottomSheet
        hv.findViewById(R.id.card_action_pumping).performClick();
        settleMain(controller);
        Fragment pumpSheet = activity.getSupportFragmentManager().findFragmentByTag(PumpingBottomSheet.TAG);
        assertNotNull(pumpSheet);
        View pv = pumpSheet.requireView();
        ((LinearLayout) pv.findViewById(R.id.pumping_side_chips)).getChildAt(0).performClick();
        ((LinearLayout) pv.findViewById(R.id.pumping_volume_presets)).getChildAt(2).performClick();
        ((LinearLayout) pv.findViewById(R.id.pumping_time_presets)).getChildAt(0).performClick();
        pv.findViewById(R.id.btn_pumping_save).performClick();
        settleMain(controller);

        // Diapers + undo
        hv.findViewById(R.id.btn_diaper_xixi).performClick();
        settleMain(controller);
        hv.findViewById(R.id.btn_diaper_coco).performClick();
        settleMain(controller);
        hv.findViewById(R.id.btn_diaper_undo).performClick();
        settleMain(controller);

        // Medications on Hoje card
        LinearLayout hojeMeds = hv.findViewById(R.id.hoje_meds_container);
        assertEquals(0, hojeMeds.getChildCount());

        // 3. Remédios Tab
        activity.findViewById(R.id.tab_remedios).performClick();
        settleMain(controller);
        Fragment remedios = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        assertNotNull(remedios);
        View rvMed = remedios.requireView();
        rvMed.findViewById(R.id.btn_remedios_notify).performClick();
        rvMed.findViewById(R.id.btn_remedios_mute).performClick();

        rvMed.findViewById(R.id.btn_remedios_add).performClick();
        settleMain(controller);
        Fragment medSheet = activity.getSupportFragmentManager().findFragmentByTag(MedicationEditorBottomSheet.TAG);
        assertNotNull(medSheet);
        View mv = medSheet.requireView();
        ((TextInputEditText) mv.findViewById(R.id.et_med_name)).setText("Vitamina D");
        ((TextInputEditText) mv.findViewById(R.id.et_med_dosage)).setText("2 gotas");
        ((LinearLayout) mv.findViewById(R.id.med_frequency_chips)).getChildAt(1).performClick();
        ((LinearLayout) mv.findViewById(R.id.med_interval_chips)).getChildAt(2).performClick();
        mv.findViewById(R.id.btn_med_editor_save).performClick();
        settleMain(controller);

        activity.findViewById(R.id.tab_hoje).performClick();
        settleMain(controller);
        Fragment hojeComMedicamento = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        LinearLayout medsAfterAdding = hojeComMedicamento.requireView().findViewById(R.id.hoje_meds_container);
        assertEquals(1, medsAfterAdding.getChildCount());
        LinearLayout actionRow = medsAfterAdding.getChildAt(0).findViewById(R.id.med_action_buttons_row);
        actionRow.getChildAt(0).performClick();
        settleMain(controller);

        activity.findViewById(R.id.tab_remedios).performClick();
        settleMain(controller);
        remedios = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        rvMed = remedios.requireView();

        LinearLayout remList = rvMed.findViewById(R.id.remedios_list_container);
        assertEquals(1, remList.getChildCount());
        View lastMedCard = remList.getChildAt(remList.getChildCount() - 1);
        lastMedCard.findViewById(R.id.btn_med_edit).performClick();
        settleMain(controller);
        Fragment medEditSheet = activity.getSupportFragmentManager().findFragmentByTag(MedicationEditorBottomSheet.TAG);
        assertNotNull(medEditSheet);
        medEditSheet.requireView().findViewById(R.id.btn_med_editor_delete).performClick();
        settleMain(controller);

        // 4. Histórico Tab & Item Edit/Delete clicks across categories
        activity.findViewById(R.id.tab_historico).performClick();
        settleMain(controller);
        Fragment historico = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        assertNotNull(historico);
        View histV = historico.requireView();

        LinearLayout filterRow = histV.findViewById(R.id.historico_filter_row);
        RecyclerView rvHist = histV.findViewById(R.id.rv_historico);
        for (int i = 1; i < filterRow.getChildCount(); i++) {
            filterRow.getChildAt(i).performClick();
            settleMain(controller);
            layoutRecyclerView(rvHist);
            for (int c = 0; c < rvHist.getChildCount(); c++) {
                View child = rvHist.getChildAt(c);
                View btnEdit = child.findViewById(R.id.btn_event_edit);
                if (btnEdit != null) {
                    btnEdit.performClick();
                    settleMain(controller);
                    Fragment es = activity.getSupportFragmentManager().findFragmentByTag(EditEventBottomSheet.TAG);
                    assertNotNull(es);
                    View esView = es.requireView();
                    ((LinearLayout) esView.findViewById(R.id.edit_event_role_chips)).getChildAt(1).performClick();
                    esView.findViewById(R.id.btn_edit_save).performClick();
                    settleMain(controller);
                    break;
                }
            }
        }
        filterRow.getChildAt(0).performClick();
        settleMain(controller);

        layoutRecyclerView(rvHist);
        assertTrue("Expected history items", rvHist.getChildCount() > 1);

        // Click delete -> cancel -> delete -> confirm
        View eventRow = null;
        for (int i = 0; i < rvHist.getChildCount(); i++) {
            View child = rvHist.getChildAt(i);
            if (child.findViewById(R.id.btn_event_delete) != null) {
                eventRow = child;
                break;
            }
        }
        assertNotNull(eventRow);
        eventRow.findViewById(R.id.btn_event_delete).performClick();
        settleMain(controller);
        layoutRecyclerView(rvHist);
        eventRow.findViewById(R.id.btn_event_cancel_delete).performClick();
        settleMain(controller);
        layoutRecyclerView(rvHist);
        eventRow.findViewById(R.id.btn_event_delete).performClick();
        settleMain(controller);
        layoutRecyclerView(rvHist);
        eventRow.findViewById(R.id.btn_event_confirm_delete).performClick();
        settleMain(controller);

        // 5. Pediatra Tab
        activity.findViewById(R.id.tab_pediatra).performClick();
        settleMain(controller);
        Fragment pediatra = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        assertNotNull(pediatra);
        View pedV = pediatra.requireView();
        pedV.findViewById(R.id.btn_pediatra_pick_date).performClick();
        pedV.findViewById(R.id.btn_pediatra_today).performClick();
        pedV.findViewById(R.id.btn_copy_report).performClick();
        pedV.findViewById(R.id.btn_toggle_preview).performClick();
        assertEquals(View.VISIBLE, pedV.findViewById(R.id.card_report_preview).getVisibility());
        pedV.findViewById(R.id.btn_reset_data).performClick();
        pedV.findViewById(R.id.btn_reset_cancel).performClick();
        pedV.findViewById(R.id.btn_reset_data).performClick();
        pedV.findViewById(R.id.btn_reset_confirm).performClick();
        settleMain(controller);

        // 6. Top bar clicks (profile reopen + theme cycle which triggers Activity recreate cleanly)
        activity.findViewById(R.id.btn_top_profile).performClick();
        settleMain(controller);

        NinhoUiState finalState = vm.getUiState().getValue();
        assertNotNull(finalState);
        assertTrue(finalState.showLanding);
        assertFalse(finalState.events.stream().anyMatch(e -> e.getId() == null));

        // Verify clicking theme cycle updates AppCompat night mode without uncaught exception
        activity.findViewById(R.id.btn_top_theme).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void testDoubleTapBottomSheetDoesNotStackOrCrash() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)
                .create()
                .start()
                .resume()
                .visible();
        activeController = controller;
        MainActivity activity = controller.get();
        settleMain(controller);

        Fragment landing = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        assertNotNull(landing);
        View lv = landing.requireView();
        ((TextInputEditText) lv.findViewById(R.id.et_baby_name)).setText("Bebê de teste");
        ((TextInputEditText) lv.findViewById(R.id.et_family_code)).setText("teste_" + System.currentTimeMillis());
        ((LinearLayout) lv.findViewById(R.id.landing_interval_presets)).getChildAt(0).performClick();
        lv.findViewById(R.id.btn_submit_profile).performClick();
        settleMain(controller);

        NinhoViewModel vm = new ViewModelProvider(activity).get(NinhoViewModel.class);
        assertEquals(120, vm.getUiState().getValue().settings.getFeedingIntervalMinutes());

        Fragment hoje = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        assertNotNull(hoje);
        View hv = hoje.requireView();

        // Double tap feeding card rapidly
        hv.findViewById(R.id.card_action_feeding).performClick();
        hv.findViewById(R.id.card_action_feeding).performClick();
        settleMain(controller);

        Fragment feedSheet = activity.getSupportFragmentManager().findFragmentByTag(FeedingBottomSheet.TAG);
        assertNotNull(feedSheet);
        feedSheet.requireView().findViewById(R.id.btn_feeding_close).performClick();
        settleMain(controller);
    }
}
