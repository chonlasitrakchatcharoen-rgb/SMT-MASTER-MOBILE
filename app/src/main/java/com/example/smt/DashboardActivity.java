package com.example.smt;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DashboardActivity extends AppCompatActivity {

    // Toggle-able regions
    private NestedScrollView dashboardContent;
    private View lockedOverlay;
    private ProgressBar pbLoading;
    private MaterialButton btnScanToStart;
    private FloatingActionButton fabScan;

    // Manual entry fallback (broken scanner / unreadable barcode)
    private TextInputLayout tilManualRuncard;
    private TextInputEditText etManualRuncard;

    // Quick-action cards
    private MaterialCardView cardSplit, cardMerge, cardCombine, cardHold;

    // Runcard panel views
    private TextView tvRuncardNo, tvWorkOrderNo, tvWorkCenter, tvProduct;
    private TextView tvStatusPill;
    private TextView tvMaterial, tvAssyLot, tvDateCode, tvLotType;
    private TextView tvActiveOper, tvReceiveQtyValue, tvConfirmDates;
    private EditText etGoodQty, etScrapQty, etDowntime;
    private MaterialButton btnReject, btnSubmit;

    // OPER transaction table (Section 4)
    private RecyclerView rvOperRows;
    private TextView tvOperProgress, tvOperEmpty;
    private final OperRowAdapter operAdapter = new OperRowAdapter();

    // Guards the Scrap→Good auto-calculation from re-triggering itself.
    private boolean updatingGoodFromScrap = false;

    // Current runcard lifecycle state — drives which actions are available.
    private RuncardStatus currentStatus = RuncardStatus.ACTIVE;

    // Special Process Verification (LoadStepConf) banner + resolve actions.
    private TextView tvStepConfError;
    private View layoutStepActions;
    private MaterialButton btnFifo, btnIcTest;

    // Latest step-condition result — kept so FIFO / IC Test resolutions can
    // update it in place and re-gate SAVE CONFIRM without another round-trip.
    private CimStepConfigResponse lastStepConf;

    // Simulated toggle for testing: flip to false to force a failing verification.
    private boolean simulateStepConfPass = true;

    // MASTER SWITCH: true = simulated data (offline demo), false = live backend.
    // Flip to false once the API + database are ready. Governs scan fetch, the
    // Work-Order runcard list, and the SAP confirm round-trip.
    private static final boolean USE_MOCK = true;

    // Zebra DataWedge hardware scanner integration.
    private static final String DATAWEDGE_ACTION = "com.symbol.datawedge.data";
    private static final String DATAWEDGE_EXTRA = "com.symbol.datawedge.data_string";
    private static final String DATAWEDGE_EXTRA_LEGACY =
            "com.motorolasolutions.emdk.datawedge.data_string";
    private final BroadcastReceiver dataWedgeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            handleScannerIntent(intent);
        }
    };

    // Keep a handle so we can cancel an in-flight request if needed.
    private Call<RuncardLoadResult> activeCall;

    // The runcard currently loaded on screen — source for all action payloads.
    // Aggregate of ProductionDetail + status + OPER transaction rows.
    private RuncardLoadResult currentRuncard;
    // Operator id (Cby), passed from LoginActivity via the "cardEn" intent extra.
    private String currentUserId = "";
    // Prevents overlapping action submissions.
    private boolean isSubmittingAction = false;

    // Guards against re-triggering a scan/fetch while one is already running.
    // We use this instead of disabling the FAB, because disabling a Material
    // FloatingActionButton drops its elevation to 0 (its internal state
    // animator's disabled state), making it sink behind the bottom bar.
    private boolean isFetching = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        // Operator id for the Cby/audit fields (set by LoginActivity).
        currentUserId = nz(getIntent().getStringExtra("cardEn"));

        bindViews();
        showLockedState();
        setupBottomNav();

        // Scan triggers — FAB and the overlay button both kick off a scan.
        // Replace the simulated value with the real scanner result string.
        View.OnClickListener scanListener = v ->
                onScanSuccess("RC-2024-001");

        fabScan.setOnClickListener(scanListener);
        btnScanToStart.setOnClickListener(scanListener);

        setupManualEntry();
        setupActionListeners();

        loadReasonLists();       // populate Reject/Hold dropdowns from backend
        registerDataWedge();     // Zebra hardware scanner
        handleScannerIntent(getIntent()); // a scan may have launched us
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleScannerIntent(intent);
    }

    /**
     * Wires the loaded-dashboard actions: the four Quick Action cards plus the
     * Reject / Submit buttons in the Runcard panel. These only do anything once
     * the dashboard is unlocked (setActionsEnabled(true)).
     */
    private void setupActionListeners() {
        // Quick Action grid → open the matching modal.
        cardSplit.setOnClickListener(v -> showSplitDialog());
        cardMerge.setOnClickListener(v -> showMergeDialog("MERGE"));
        cardCombine.setOnClickListener(v -> showMergeDialog("COMBINE"));
        // The Hold card doubles as Release when the runcard is already on hold.
        cardHold.setOnClickListener(v -> {
            if (currentStatus == RuncardStatus.HOLD) {
                showReleaseDialog();
            } else {
                showHoldDialog();
            }
        });

        // Runcard panel actions.
        btnReject.setOnClickListener(v -> showRejectDialog());
        btnSubmit.setOnClickListener(v -> submitReceiveQty());

        // Scrap → Good auto-calculation (mirrors the legacy screen):
        // Good = Receive − Scrap, unless the operator is mid-programmatic update.
        etScrapQty.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable editable) {
                if (updatingGoodFromScrap || currentRuncard == null) {
                    return;
                }
                int receive = currentRuncard.activeReceiveQty();
                int scrap = parseIntOrZero(editable.toString());
                int good = Math.max(0, receive - scrap);
                updatingGoodFromScrap = true;
                etGoodQty.setText(String.valueOf(good));
                updatingGoodFromScrap = false;
            }
        });
    }

    /**
     * SAVE CONFIRM → posts an RC_Transaction confirmation to the backend.
     * Reads Good Qty / Scrap Qty / Downtime, validates them against the active
     * OPER row's Receive Qty, then builds a ConfirmRequestDto and calls the API.
     */
    private void submitReceiveQty() {
        if (currentRuncard == null) {
            Toast.makeText(this, "No runcard loaded.", Toast.LENGTH_SHORT).show();
            return;
        }

        int goodQty = parseIntOrZero(textOf(etGoodQty));
        int scrapQty = parseIntOrZero(textOf(etScrapQty));
        int downtime = parseIntOrZero(textOf(etDowntime));
        int receiveQty = currentRuncard.activeReceiveQty();

        // Validation: must confirm something, and Good + Scrap can never
        // exceed what this operation actually received.
        if (goodQty + scrapQty <= 0) {
            etGoodQty.setError("Enter Good Qty (or Scrap)");
            etGoodQty.requestFocus();
            return;
        }
        if (receiveQty > 0 && goodQty + scrapQty > receiveQty) {
            etGoodQty.setError("Good + Scrap (" + (goodQty + scrapQty)
                    + ") exceeds Receive Qty (" + receiveQty + ")");
            etGoodQty.requestFocus();
            return;
        }
        etGoodQty.setError(null);
        if (isSubmittingAction) {
            return;
        }

        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        String now = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());

        ProductionDetail d = currentRuncard.detail;
        ConfirmRequestDto req = new ConfirmRequestDto(
                nz(d == null ? "" : d.workOrder),      // orderId (ORDERID)
                nz(currentRuncard.routingNo),          // routingNo (WORKORDER.ROUTING_NO)
                nz(d == null ? "" : d.material),       // material
                nz(d == null ? "" : d.runcardNo),      // runcard
                currentRuncard.activeOperation(),      // operation from active OPER row
                currentRuncard.activeWorkCenter(),     // workCenter from active OPER row
                goodQty,                               // yield (Good Qty)
                scrapQty,                              // scrap (Reject Qty)
                downtime,                              // downtime minutes
                today,                                 // execStartDate yyyyMMdd
                now,                                   // execStartTime HH:mm:ss
                "X"                                    // finConf flag
        );

        setActionInFlight(true);
        sendConfirm(req, goodQty, receiveQty);
    }

    /** Percent yield below which the backend Auto-HOLDs the runcard (simulated). */
    private static final double AUTO_HOLD_YIELD_PCT = 90.0;

    /**
     * Posts the confirm and routes the three-way SAP result. TEMPORARY: the
     * result is simulated (SAP backend not reachable yet); the real enqueue is
     * kept behind the comment block below.
     */
    private void sendConfirm(ConfirmRequestDto req, int goodQty, int receiveQty) {
        if (USE_MOCK) {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setActionInFlight(false);

                ConfirmResponseDto res = new ConfirmResponseDto();
                double yieldPct = receiveQty > 0 ? (goodQty * 100.0 / receiveQty) : 100.0;
                // Simulated Auto-HOLD so the branch is demoable; the real
                // decision (Low Yield threshold) belongs to the backend.
                if (yieldPct < AUTO_HOLD_YIELD_PCT) {
                    res.result = ConfirmResponseDto.RESULT_AUTO_HOLD;
                    res.holdReason = "Low Yield (" + Math.round(yieldPct) + "%)";
                } else {
                    res.result = ConfirmResponseDto.RESULT_OK;
                    res.grNo = "GR-" + new SimpleDateFormat("yyMMddHHmmss", Locale.US)
                            .format(new Date());
                    res.grQty = goodQty;
                }
                handleConfirmResult(res);
            }, 1200L);
            return;
        }

        RetrofitProvider.productionApi().saveConfirm(req)
                .enqueue(new Callback<ConfirmResponseDto>() {
                    @Override
                    public void onResponse(@NonNull Call<ConfirmResponseDto> call,
                                           @NonNull Response<ConfirmResponseDto> resp) {
                        setActionInFlight(false);
                        if (resp.isSuccessful() && resp.body() != null) {
                            handleConfirmResult(resp.body());
                        } else {
                            showActionError("Server error (" + resp.code() + ").");
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ConfirmResponseDto> call,
                                          @NonNull Throwable t) {
                        setActionInFlight(false);
                        showActionError("Network error. Check your connection and try again.");
                    }
                });
    }

    /** Routes the three-way confirm outcome: OK / Auto-HOLD / error. */
    private void handleConfirmResult(ConfirmResponseDto res) {
        if (res == null) {
            showActionError("Empty confirm response. Please retry.");
            return;
        }
        if (res.isOk()) {
            showGrSheet(res);          // Goods Receipt created
            reloadCurrentRuncard();    // refresh progress / status
        } else if (res.isAutoHold()) {
            new AlertDialog.Builder(this)
                    .setTitle("Auto-HOLD Triggered")
                    .setMessage("Production was confirmed but this runcard was placed ON HOLD.\n\nReason: "
                            + (TextUtils.isEmpty(res.holdReason) ? "Low Yield" : res.holdReason))
                    .setPositiveButton("OK", null)
                    .show();
            reloadCurrentRuncard();
        } else {
            showActionError(TextUtils.isEmpty(res.message)
                    ? "Confirm failed. Please try again." : res.message);
        }
    }

    /** Post-confirm Goods Receipt sheet. */
    private void showGrSheet(ConfirmResponseDto res) {
        BottomSheetDialog dialog = buildSheet(R.layout.dialog_gr);
        TextView grNo = dialog.findViewById(R.id.tvGrNo);
        TextView grQty = dialog.findViewById(R.id.tvGrQty);
        MaterialButton done = dialog.findViewById(R.id.btnGrDone);

        grNo.setText(TextUtils.isEmpty(res.grNo) ? "—" : res.grNo);
        grQty.setText(NumberFormat.getInstance(Locale.US).format(res.grQty));
        done.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    /** Re-fetch the current runcard so the screen reflects post-action state. */
    private void reloadCurrentRuncard() {
        if (currentRuncard == null || currentRuncard.detail == null) {
            return;
        }
        String id = currentRuncard.detail.runcardNo;
        if (!TextUtils.isEmpty(id)) {
            fetchRuncard(id);
        }
    }

    /** Null-safe read of an EditText's current text. */
    private String textOf(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    // ============================================================
    // PROCESS ACTION MODALS (Split / Merge / Combine / Hold / Reject)
    // ============================================================

    // Dropdown options. Swap these for values fetched from your backend later.
    private static final String[] REJECT_REASONS = {
            "Cosmetic Defect", "Dimension Out of Spec", "Functional Failure",
            "Contamination", "Other"
    };
    private static final String[] HOLD_REASONS = {
            "Waiting for QA", "Material Shortage", "Machine Down",
            "Engineering Review", "Other"
    };

    // Live reason labels — start from the hardcoded defaults and get replaced by
    // getRejectReasons()/getHoldReasons() when running against the backend.
    private final List<String> rejectReasonLabels =
            new ArrayList<>(Arrays.asList(REJECT_REASONS));
    private final List<String> holdReasonLabels =
            new ArrayList<>(Arrays.asList(HOLD_REASONS));

    /**
     * Inflates a layout into a rounded-corner BottomSheetDialog. The sheet's own
     * background is cleared so our layout's rounded @drawable/bg_bottom_sheet shows.
     */
    private BottomSheetDialog buildSheet(int layoutRes) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View content = getLayoutInflater().inflate(layoutRes, null);
        dialog.setContentView(content);
        View sheet = (View) content.getParent();
        if (sheet != null) {
            sheet.setBackgroundColor(Color.TRANSPARENT);
        }
        return dialog;
    }

    /** MDReject — reason code (dropdown) + reject qty. */
    private void showRejectDialog() {
        BottomSheetDialog dialog = buildSheet(R.layout.dialog_reject);

        AutoCompleteTextView actReason = dialog.findViewById(R.id.actRejectReason);
        TextInputLayout tilReason = dialog.findViewById(R.id.tilRejectReason);
        TextInputLayout tilOther = dialog.findViewById(R.id.tilRejectOther);
        TextInputEditText etOther = dialog.findViewById(R.id.etRejectOther);
        TextInputLayout tilQty = dialog.findViewById(R.id.tilRejectQty);
        TextInputEditText etQty = dialog.findViewById(R.id.etRejectQty);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnDialogConfirm);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnDialogCancel);

        if (actReason != null) {
            actReason.setAdapter(new ArrayAdapter<>(
                    this, android.R.layout.simple_list_item_1, rejectReasonLabels));
        }
        // Toggle the "specify reason" field when "Other" is selected.
        wireOtherReasonToggle(actReason, tilOther);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            String selected = textOfAct(actReason);
            String qtyText = etQty == null || etQty.getText() == null
                    ? "" : etQty.getText().toString().trim();

            if (TextUtils.isEmpty(selected)) {
                tilReason.setError("Select a reason code");
                return;
            }
            tilReason.setError(null);

            // Resolve the effective reason (custom text when "Other").
            String reason = resolveReason(selected, tilOther, etOther);
            if (reason == null) {
                return; // "Other" selected but custom text empty → error already shown
            }

            if (TextUtils.isEmpty(qtyText)) {
                tilQty.setError("Enter reject qty");
                return;
            }
            tilQty.setError(null);

            submitProcessAction("REJECT", reason, parseIntOrZero(qtyText), "");
            dialog.dismiss();
        });

        dialog.show();
    }

    /** MDHold — hold reason (dropdown). */
    private void showHoldDialog() {
        BottomSheetDialog dialog = buildSheet(R.layout.dialog_hold);

        AutoCompleteTextView actReason = dialog.findViewById(R.id.actHoldReason);
        TextInputLayout tilReason = dialog.findViewById(R.id.tilHoldReason);
        TextInputLayout tilOther = dialog.findViewById(R.id.tilHoldOther);
        TextInputEditText etOther = dialog.findViewById(R.id.etHoldOther);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnDialogConfirm);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnDialogCancel);

        if (actReason != null) {
            actReason.setAdapter(new ArrayAdapter<>(
                    this, android.R.layout.simple_list_item_1, holdReasonLabels));
        }
        wireOtherReasonToggle(actReason, tilOther);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            String selected = textOfAct(actReason);
            if (TextUtils.isEmpty(selected)) {
                tilReason.setError("Select a hold reason");
                return;
            }
            tilReason.setError(null);

            String reason = resolveReason(selected, tilOther, etOther);
            if (reason == null) {
                return;
            }

            submitProcessAction("HOLD", reason, 0, "");
            dialog.dismiss();
        });

        dialog.show();
    }

    /**
     * Shows/hides the "specify reason" field as the dropdown selection changes.
     * The custom field appears only for the "Other" option.
     */
    private void wireOtherReasonToggle(AutoCompleteTextView act, TextInputLayout tilOther) {
        if (act == null || tilOther == null) {
            return;
        }
        act.setOnItemClickListener((parent, view, position, id) -> {
            String selected = String.valueOf(parent.getItemAtPosition(position));
            boolean isOther = "Other".equalsIgnoreCase(selected.trim());
            tilOther.setVisibility(isOther ? View.VISIBLE : View.GONE);
            if (!isOther) {
                tilOther.setError(null);
            }
        });
    }

    /**
     * Resolves the reason to submit. For a normal selection it returns the
     * selected label; for "Other" it validates and returns the custom text,
     * or null (after showing an inline error) when the custom text is empty.
     */
    private String resolveReason(String selected, TextInputLayout tilOther,
                                 TextInputEditText etOther) {
        if (!"Other".equalsIgnoreCase(selected.trim())) {
            return selected;
        }
        String custom = etOther == null || etOther.getText() == null
                ? "" : etOther.getText().toString().trim();
        if (TextUtils.isEmpty(custom)) {
            tilOther.setError("Please specify a reason");
            etOther.requestFocus();
            return null;
        }
        tilOther.setError(null);
        return custom;
    }

    /** Null-safe read of an AutoCompleteTextView's current text. */
    private String textOfAct(AutoCompleteTextView act) {
        return act == null || act.getText() == null ? "" : act.getText().toString().trim();
    }

    /**
     * Release confirm — lifts a HOLD so production can resume. The Hold card
     * routes here when the runcard is already on hold.
     */
    private void showReleaseDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Release Hold")
                .setMessage("Release this runcard from hold and resume production?")
                .setPositiveButton("Release",
                        (d, w) -> submitProcessAction("RELEASE", "", 0, ""))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** MDSplit — split qty + optional reason. */
    private void showSplitDialog() {
        BottomSheetDialog dialog = buildSheet(R.layout.dialog_split);

        TextInputLayout tilQty = dialog.findViewById(R.id.tilSplitQty);
        TextInputEditText etQty = dialog.findViewById(R.id.etSplitQty);
        TextInputEditText etReason = dialog.findViewById(R.id.etSplitReason);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnDialogConfirm);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnDialogCancel);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            String qtyText = etQty == null || etQty.getText() == null
                    ? "" : etQty.getText().toString().trim();
            String reason = etReason == null || etReason.getText() == null
                    ? "" : etReason.getText().toString().trim();

            if (TextUtils.isEmpty(qtyText) || parseIntOrZero(qtyText) <= 0) {
                tilQty.setError("Enter a valid split qty");
                return;
            }
            tilQty.setError(null);

            submitProcessAction("SPLIT", reason, parseIntOrZero(qtyText), "");
            dialog.dismiss();
        });

        dialog.show();
    }

    /** MDmc — Merge/Combine, target runcard. actionType is "MERGE" or "COMBINE". */
    private void showMergeDialog(String actionType) {
        BottomSheetDialog dialog = buildSheet(R.layout.dialog_merge);

        TextView tvTitle = dialog.findViewById(R.id.tvMergeTitle);
        TextInputLayout tilTarget = dialog.findViewById(R.id.tilMergeTarget);
        TextInputEditText etTarget = dialog.findViewById(R.id.etMergeTarget);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnDialogConfirm);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnDialogCancel);

        if (tvTitle != null) {
            tvTitle.setText("COMBINE".equals(actionType) ? "Combine Runcard" : "Merge Runcard");
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            String targetRc = etTarget == null || etTarget.getText() == null
                    ? "" : etTarget.getText().toString().trim();
            if (TextUtils.isEmpty(targetRc)) {
                tilTarget.setError("Enter target runcard");
                return;
            }
            tilTarget.setError(null);

            submitProcessAction(actionType, "", 0, targetRc);
            dialog.dismiss();
        });

        dialog.show();
    }

    /**
     * Central handler for every process action. Each modal validates its own
     * inputs, then calls this with whatever it captured (unused fields come in
     * empty / 0). Hook your API call up here later — one place for all actions.
     *
     * @param actionType "REJECT" | "HOLD" | "SPLIT" | "MERGE" | "COMBINE"
     * @param reasonCode reason/hold code (empty for Merge/Combine)
     * @param qty        quantity (0 for Hold/Merge/Combine)
     * @param targetRc   target runcard (empty for Reject/Hold/Split)
     */
    private void submitProcessAction(String actionType, String reasonCode, int qty, String targetRc) {
        if (currentRuncard == null) {
            Toast.makeText(this, "No runcard loaded.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isSubmittingAction) {
            return;
        }

        ProductionRetrofitApi api = RetrofitProvider.productionApi();
        ProductionDetail d = currentRuncard.detail;
        String wo = nz(d == null ? "" : d.workOrder);
        String rc = nz(d == null ? "" : d.runcardNo);
        String wc = currentRuncard.activeWorkCenter();
        String oper = currentRuncard.activeOperation();
        int motherQty = currentRuncard.activeReceiveQty();
        Call<ResponseBody> call;

        switch (actionType) {
            case "REJECT": {
                RejectRequestDto req = new RejectRequestDto(
                        wo, rc, wc,
                        oper,               // operation from active OPER row
                        qty,                // rejectQty
                        reasonCode,         // reasonCode
                        reasonCode,         // reasonDesc — TODO: resolve full text from REASON_MASTER
                        currentUserId);     // cby
                call = api.saveRejectDetail(req);
                break;
            }
            case "HOLD":
            case "RELEASE": {
                ActionHistoryRequestDto req = new ActionHistoryRequestDto(
                        actionType, wc, oper,
                        rc, wo, motherQty,  // mother = current runcard
                        "", "", 0,          // no child for hold/release
                        0,                  // sumQty n/a
                        reasonCode,         // holdRemark (Reason_Code; empty for release)
                        currentUserId);
                call = api.saveActionHistory(req);
                break;
            }
            case "SPLIT": {
                int sum = motherQty - qty; // SPLIT: mother - child
                ActionHistoryRequestDto req = new ActionHistoryRequestDto(
                        ActionHistoryRequestDto.TYPE_SPLIT, wc, oper,
                        rc, wo, motherQty,
                        "", "", qty,        // child qty = split qty (new runcard id assigned by backend)
                        sum, "", currentUserId);
                call = api.saveActionHistory(req);
                break;
            }
            case "MERGE":
            case "COMBINE": {
                int sum = motherQty + qty; // MERGE/COMBINE: mother + child
                ActionHistoryRequestDto req = new ActionHistoryRequestDto(
                        actionType, wc, oper,
                        rc, wo, motherQty,
                        targetRc, "", qty,  // child = target runcard entered in modal
                        sum, "", currentUserId);
                call = api.saveActionHistory(req);
                break;
            }
            default:
                Toast.makeText(this, "Unknown action: " + actionType, Toast.LENGTH_SHORT).show();
                return;
        }

        setActionInFlight(true);
        call.enqueue(actionCallback(actionType + " submitted successfully."));
    }

    /**
     * Shared Retrofit callback for every action (Confirm / Reject / History).
     * Clears the busy state, then reports success or a clear error.
     */
    private Callback<ResponseBody> actionCallback(String successMessage) {
        return new Callback<ResponseBody>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call,
                                   @NonNull Response<ResponseBody> response) {
                setActionInFlight(false);
                if (response.isSuccessful()) {
                    Toast.makeText(DashboardActivity.this, successMessage, Toast.LENGTH_SHORT).show();
                    reloadCurrentRuncard(); // reflect new qty / status after the action
                } else {
                    showActionError("Server error (" + response.code() + "). Please try again.");
                }
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                setActionInFlight(false);
                showActionError("Network error. Check your connection and try again.");
            }
        };
    }

    private void showActionError(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Action Failed")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    /**
     * Global busy toggle for action submissions. Blocks re-entry and reflects a
     * saving state on the primary button without breaking the step-condition lock.
     */
    private void setActionInFlight(boolean inFlight) {
        isSubmittingAction = inFlight;
        btnSubmit.setText(inFlight ? "Saving..." : "Submit");
        if (inFlight) {
            btnSubmit.setEnabled(false);
        } else {
            // Only re-enable if the CIM step conditions permit it.
            btnSubmit.setEnabled(tvStepConfError.getVisibility() != View.VISIBLE);
        }
    }

    /** Null-safe string: returns "" instead of null (for API payloads). */
    private String nz(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Safe integer parse for qty fields; returns 0 on empty/invalid input.
     * Delegates to the shared lenient parser (handles "16,750" comma grouping
     * that NumberFormat writes into the qty field).
     */
    private int parseIntOrZero(String value) {
        return RuncardLoadResult.parseQty(value);
    }

    /**
     * Manual entry fallback: lets the operator type a Runcard / Work Order id
     * when the camera or scanner is unavailable. Both the end-icon tap and the
     * keyboard "search" action funnel into the SAME data-fetch path as the scanner.
     */
    private void setupManualEntry() {
        // End-icon (search) tap.
        tilManualRuncard.setEndIconOnClickListener(v -> submitManualEntry());

        // Keyboard action (IME "search"/"done") on the input field.
        etManualRuncard.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_DONE) {
                submitManualEntry();
                return true;
            }
            return false;
        });
    }

    /**
     * Validate the typed id and hand it to the exact same entry point the
     * scanner uses ({@link #onScanSuccess(String)}).
     */
    private void submitManualEntry() {
        String manualId = etManualRuncard.getText() == null
                ? "" : etManualRuncard.getText().toString().trim();

        if (TextUtils.isEmpty(manualId)) {
            tilManualRuncard.setError("Please enter a Runcard or Work Order");
            return;
        }

        tilManualRuncard.setError(null);
        onScanSuccess(manualId);
    }

    /**
     * Bottom navigation actions. The center FAB (scan) is wired in onCreate.
     */
    private void setupBottomNav() {
        // Home → refresh / reset the dashboard to the initial locked state.
        findViewById(R.id.navHome).setOnClickListener(v -> showLockedState());

        // Explore → placeholder for the full data screen.
        findViewById(R.id.navExplore).setOnClickListener(v ->
                Toast.makeText(this, "Navigate to All Runcard Data", Toast.LENGTH_SHORT).show());

        // Plan → placeholder for the production overview screen.
        findViewById(R.id.navPlan).setOnClickListener(v ->
                Toast.makeText(this, "Navigate to Production Overview", Toast.LENGTH_SHORT).show());

        // AI → placeholder for the AI chatbot.
        findViewById(R.id.navAi).setOnClickListener(v ->
                Toast.makeText(this, "Open AI Chatbot", Toast.LENGTH_SHORT).show());
    }

    private void bindViews() {
        dashboardContent = findViewById(R.id.dashboardContent);
        lockedOverlay = findViewById(R.id.lockedOverlay);
        pbLoading = findViewById(R.id.pbLoading);
        btnScanToStart = findViewById(R.id.btnScanToStart);
        fabScan = findViewById(R.id.fabScan);
        tilManualRuncard = findViewById(R.id.tilManualRuncard);
        etManualRuncard = findViewById(R.id.etManualRuncard);

        cardSplit = findViewById(R.id.cardSplit);
        cardMerge = findViewById(R.id.cardMerge);
        cardCombine = findViewById(R.id.cardCombine);
        cardHold = findViewById(R.id.cardHold);

        tvRuncardNo = findViewById(R.id.tvRuncardNo);
        tvWorkOrderNo = findViewById(R.id.tvWorkOrderNo);
        tvWorkCenter = findViewById(R.id.tvWorkCenter);
        tvProduct = findViewById(R.id.tvProduct);
        tvStatusPill = findViewById(R.id.tvStatusPill);
        tvMaterial = findViewById(R.id.tvMaterial);
        tvAssyLot = findViewById(R.id.tvAssyLot);
        tvDateCode = findViewById(R.id.tvDateCode);
        tvLotType = findViewById(R.id.tvLotType);
        tvActiveOper = findViewById(R.id.tvActiveOper);
        tvReceiveQtyValue = findViewById(R.id.tvReceiveQtyValue);
        tvConfirmDates = findViewById(R.id.tvConfirmDates);
        etGoodQty = findViewById(R.id.etGoodQty);
        etScrapQty = findViewById(R.id.etScrapQty);
        etDowntime = findViewById(R.id.etDowntime);
        btnReject = findViewById(R.id.btnReject);
        btnSubmit = findViewById(R.id.btnSubmit);
        tvStepConfError = findViewById(R.id.tvStepConfError);
        layoutStepActions = findViewById(R.id.layoutStepActions);
        btnFifo = findViewById(R.id.btnFifo);
        btnIcTest = findViewById(R.id.btnIcTest);
        btnFifo.setOnClickListener(v -> resolveFifo());
        btnIcTest.setOnClickListener(v -> showIcTestDialog());

        tvOperProgress = findViewById(R.id.tvOperProgress);
        tvOperEmpty = findViewById(R.id.tvOperEmpty);
        rvOperRows = findViewById(R.id.rvOperRows);
        rvOperRows.setLayoutManager(new LinearLayoutManager(this));
        rvOperRows.setAdapter(operAdapter);
        rvOperRows.setNestedScrollingEnabled(false);
    }

    // ============================================================
    // 1) SCAN TRIGGER
    // ============================================================

    /**
     * Entry point after a barcode (Runcard / Work Order) is scanned.
     * A Work Order may map to several runcards → show a picker; a single
     * runcard loads directly.
     */
    public void onScanSuccess(String scannedId) {
        if (TextUtils.isEmpty(scannedId)) {
            Toast.makeText(this, "Empty scan. Please try again.", Toast.LENGTH_SHORT).show();
            return;
        }
        String id = scannedId.trim();
        if (looksLikeWorkOrder(id)) {
            showRuncardPicker(id);
        } else {
            fetchRuncard(id);
        }
    }

    /**
     * Heuristic to tell a Work Order from a Runcard. In the sample data a WO is
     * a 12-digit numeric ("110100051908") while a runcard is shorter
     * ("2512246180"). TODO(Phase 6): the real LoadKeyData endpoint should
     * disambiguate server-side and return the runcard list directly.
     */
    private boolean looksLikeWorkOrder(String id) {
        return id.matches("\\d{12,}");
    }

    /**
     * Multi-RC picker: fetch the runcards under a Work Order and let the
     * operator choose one. Selecting a row loads it through the normal path.
     */
    private void showRuncardPicker(String workOrderNo) {
        BottomSheetDialog dialog = buildSheet(R.layout.dialog_select_runcard);

        TextView subtitle = dialog.findViewById(R.id.tvPickSubtitle);
        ProgressBar loading = dialog.findViewById(R.id.pbPickLoading);
        TextView message = dialog.findViewById(R.id.tvPickMessage);
        RecyclerView list = dialog.findViewById(R.id.rvPickRuncards);

        subtitle.setText("WO: " + workOrderNo);
        RuncardPickAdapter adapter = new RuncardPickAdapter(rc -> {
            dialog.dismiss();
            fetchRuncard(rc);
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        loading.setVisibility(View.VISIBLE);
        dialog.show();

        loadWorkOrderRuncards(workOrderNo, adapter, loading, message);
    }

    /**
     * Loads the runcards for a Work Order into the picker.
     *
     * TEMPORARY: mocked while the backend DB is empty (mirrors the scan mock).
     * Re-enable the real getRuncardsByWorkOrder call below when ready.
     */
    private void loadWorkOrderRuncards(String workOrderNo, RuncardPickAdapter adapter,
                                       ProgressBar loading, TextView message) {
        if (USE_MOCK) {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                java.util.List<RuncardOverviewModel> mock = mockWorkOrderRuncards();
                loading.setVisibility(View.GONE);
                if (mock.isEmpty()) {
                    message.setText("No runcards found for WO " + workOrderNo);
                    message.setVisibility(View.VISIBLE);
                } else {
                    adapter.submit(mock);
                }
            }, 900L);
            return;
        }

        RetrofitProvider.productionApi().getRuncardsByWorkOrder(workOrderNo)
                .enqueue(new Callback<java.util.List<RuncardOverviewModel>>() {
                    @Override
                    public void onResponse(@NonNull Call<java.util.List<RuncardOverviewModel>> call,
                                           @NonNull Response<java.util.List<RuncardOverviewModel>> resp) {
                        loading.setVisibility(View.GONE);
                        if (resp.isSuccessful() && resp.body() != null && !resp.body().isEmpty()) {
                            adapter.submit(resp.body());
                        } else {
                            message.setText("No runcards found for WO " + workOrderNo);
                            message.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<java.util.List<RuncardOverviewModel>> call,
                                          @NonNull Throwable t) {
                        loading.setVisibility(View.GONE);
                        message.setText("Failed to load runcards. Please retry.");
                        message.setVisibility(View.VISIBLE);
                    }
                });
    }

    /**
     * TEMPORARY mock runcard list for the picker. Built via Gson from JSON
     * because RuncardOverviewModel is populated by the serializer (no public
     * constructor). Delete alongside the other mocks once the backend is live.
     */
    private java.util.List<RuncardOverviewModel> mockWorkOrderRuncards() {
        String json = "["
                + "{\"rc\":\"2512246180\",\"type\":\"ASSY\",\"assy\":\"AL-88121\",\"qty\":\"16800\",\"status\":\"Active\"},"
                + "{\"rc\":\"2512246181\",\"type\":\"ASSY\",\"assy\":\"AL-88122\",\"qty\":\"16800\",\"status\":\"Hold\"},"
                + "{\"rc\":\"2512246182\",\"type\":\"SPLIT\",\"assy\":\"AL-88121-1\",\"qty\":\"8400\",\"status\":\"Active\"}"
                + "]";
        java.lang.reflect.Type type =
                new com.google.gson.reflect.TypeToken<java.util.List<RuncardOverviewModel>>() {
                }.getType();
        return new com.google.gson.Gson().fromJson(json, type);
    }

    // ============================================================
    // 2 + 3) LOADING STATE + API FETCH
    // ============================================================

    private void fetchRuncard(String scannedId) {
        // Ignore taps while a request is already in flight.
        if (isFetching) {
            return;
        }
        isFetching = true;
        showLoading(true);

        if (USE_MOCK) {
            loadMockupData();
            return;
        }

        activeCall = RetrofitProvider.productionApi().getRuncardFull(scannedId);
        activeCall.enqueue(new Callback<RuncardLoadResult>() {
            @Override
            public void onResponse(@NonNull Call<RuncardLoadResult> call,
                                   @NonNull Response<RuncardLoadResult> response) {
                isFetching = false;
                showLoading(false);

                if (response.isSuccessful() && response.body() != null) {
                    populateAndUnlock(response.body());
                } else if (response.code() == 404) {
                    showError("Runcard not found. Please try again.");
                } else {
                    showError("Server error (" + response.code() + "). Please try again.");
                }
            }

            @Override
            public void onFailure(@NonNull Call<RuncardLoadResult> call, @NonNull Throwable t) {
                isFetching = false;
                if (call.isCanceled()) {
                    return;
                }
                showLoading(false);
                showError("Network error. Check your connection and try again.");
            }
        });
    }

    /**
     * TEMPORARY (UI testing only): fakes a successful scan without hitting the
     * backend. Simulates a 1.5s network delay, then populates the UI and unlocks
     * the dashboard exactly like a real successful API response would.
     *
     * The mock mirrors the real G2 data shape: full ProductionDetail, an
     * ACTIVE status, and 4 OPER rows where row "0050" is the one waiting to
     * be confirmed (Receive != 0, Yield empty → auto-selected).
     *
     * Delete this method (and re-enable the real call in {@link #fetchRuncard})
     * once the backend endpoint is live.
     */
    private void loadMockupData() {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            // Guard against the Activity being torn down during the fake delay.
            if (isFinishing() || isDestroyed()) {
                return;
            }

            RuncardLoadResult mock = new RuncardLoadResult();
            mock.detail = new ProductionDetail(
                    "2512246180",                        // runcardNo
                    "FG SOIC 8L CAT24C256WI-GT3",        // description (product)
                    "90IONS250223-T",                    // material
                    "16800",                             // rcQuantity
                    "16800",                             // qtyRc
                    "50400",                             // qtyWo
                    "2521",                              // dateCode
                    "110100051908",                      // workOrder
                    "",                                  // mpq
                    "AL-88121",                          // assyLot
                    "WF-4471",                           // waferLot
                    "ZP01",                              // orderType
                    "PC",                                // uom
                    "PROD",                              // lotType
                    ""                                   // reelNumber
            );
            mock.routingNo = "136756";
            mock.status = "ACTIVE";
            mock.operRows = Arrays.asList(
                    new OperTrackingRow("0010", "ICS01100", "DIE ATTACH", "DIE ATTACH LINE",
                            "16800", "16800", "0", "16800", "100",
                            "20251220 08:12", "20251220 10:40", "8149"),
                    new OperTrackingRow("0020", "ICS02210", "WIRE BOND", "WIRE BOND LINE",
                            "16800", "16750", "50", "16750", "99.7",
                            "20251221 07:55", "20251221 12:05", "8149"),
                    new OperTrackingRow("0050", "ICS06163", "2ND OPT INSPECTION", "2ND OPT INSPECTION",
                            "16750", null, null, null, null,
                            "20251222 09:30", null, null),
                    new OperTrackingRow("0060", "ICS07120", "PACKING", "PACKING LINE",
                            "0", null, null, null, null,
                            null, null, null)
            );

            isFetching = false;
            showLoading(false);      // hide spinner, restore button/FAB
            populateAndUnlock(mock); // fill fields + make dashboard VISIBLE
        }, 1500L);
    }

    /**
     * Toggle the loading indicator inside the overlay. The overlay stays
     * visible the whole time so the dashboard remains locked until success.
     */
    private void showLoading(boolean loading) {
        pbLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnScanToStart.setVisibility(loading ? View.GONE : View.VISIBLE);

        // Block re-triggering a scan while one request is already running.
        // NOTE: do NOT call fabScan.setEnabled(false) — a Material FAB's internal
        // state animator drops elevation/translationZ to 0 in the disabled state,
        // which makes it sink behind the bottom bar. setClickable() blocks taps
        // without touching the drawable state, so the FAB stays put. Re-taps are
        // also guarded by isFetching.
        btnScanToStart.setEnabled(!loading);
        fabScan.setClickable(!loading);
    }

    // ============================================================
    // 4 + 5) POPULATE UI + UNLOCK
    // ============================================================

    private void populateAndUnlock(RuncardLoadResult data) {
        currentRuncard = data; // remember for action payloads
        ProductionDetail d = data.detail;

        // Header
        tvRuncardNo.setText(safe(d == null ? null : d.runcardNo));
        tvWorkOrderNo.setText(safe(d == null ? null : d.workOrder));
        tvWorkCenter.setText(safe(data.activeWorkCenter()));
        tvStatusPill.setText(statusLabel(data.runcardStatus()));

        // Detail grid
        tvProduct.setText(safe(d == null ? null : d.description));
        tvMaterial.setText(safe(d == null ? null : d.material));
        tvAssyLot.setText(safe(d == null ? null : d.assyLot));
        tvDateCode.setText(safe(d == null ? null : d.dateCode));
        tvLotType.setText(safe(d == null ? null : d.lotType));

        // Active OPER context + confirm inputs
        OperTrackingRow active = data.activeOperRow();
        tvActiveOper.setText(active == null ? "—"
                : safe(active.oper) + " • " + safe(active.description));
        int receiveQty = data.activeReceiveQty();
        NumberFormat fmt = NumberFormat.getInstance(Locale.US);
        tvReceiveQtyValue.setText(fmt.format(receiveQty));
        // Pre-fill Good = full receive (operator adjusts down via Scrap).
        updatingGoodFromScrap = true;
        etGoodQty.setText(String.valueOf(receiveQty));
        etScrapQty.setText("0");
        etDowntime.setText("0");
        updatingGoodFromScrap = false;

        String today = new SimpleDateFormat("yyyyMMdd HH:mm", Locale.US).format(new Date());
        tvConfirmDates.setText("Start: " + today + "   Finish: " + today
                + "   Posting: " + today.substring(0, 8));

        // OPER transaction table — highlight the active (to-confirm) row.
        renderOperTable(data, active);

        unlockDashboard();

        // Gate the action set by runcard state (HOLD / DONE / ACTIVE).
        currentStatus = data.runcardStatus();
        applyRuncardStatus(currentStatus);

        // >>> INTEGRATION POINT (Step 4): only an ACTIVE runcard runs the
        // Special Process Verification; HOLD/DONE keep SAVE CONFIRM locked via
        // applyRuncardStatus() and must not be re-enabled by the check.
        if (currentStatus == RuncardStatus.ACTIVE) {
            checkSpecialProcessConditions(
                    d == null ? "" : d.runcardNo, data.activeWorkCenter());
        }
    }

    // ============================================================
    // RUNCARD STATE MACHINE (ACTIVE / HOLD / DONE)
    // ============================================================

    /**
     * Enables/disables actions based on the runcard's lifecycle state, per the
     * G2 flow:
     *   ACTIVE — full confirm workflow; Hold card holds.
     *   HOLD   — everything locked except Release (Hold card → Release).
     *   DONE   — confirmed, view-only; Split still allowed (re-split a lot).
     */
    private void applyRuncardStatus(RuncardStatus status) {
        boolean active = status == RuncardStatus.ACTIVE;
        boolean hold = status == RuncardStatus.HOLD;
        boolean done = status == RuncardStatus.DONE;

        // Confirm inputs + Reject + Submit are editable only while ACTIVE.
        setConfirmControlsEnabled(active);

        // Quick actions per state.
        setCardEnabled(cardMerge, active);
        setCardEnabled(cardCombine, active);
        setCardEnabled(cardSplit, active || done); // re-split allowed after confirm
        setCardEnabled(cardHold, active || hold);  // Hold (active) or Release (hold)

        // State banner (reuses the StepConf banner slot when not ACTIVE).
        // Resolve buttons (FIFO / IC Test) only make sense for an ACTIVE card.
        if (hold || done) {
            layoutStepActions.setVisibility(View.GONE);
        }
        if (hold) {
            tvStepConfError.setText("This runcard is ON HOLD. Tap HOLD to release and resume.");
            tvStepConfError.setVisibility(View.VISIBLE);
        } else if (done) {
            tvStepConfError.setText("This runcard is already CONFIRMED. View only.");
            tvStepConfError.setVisibility(View.VISIBLE);
        }
        // ACTIVE: leave the banner to the StepConf verification logic.
    }

    /** Toggle the confirm inputs (Good/Scrap/Downtime) + Reject + Submit. */
    private void setConfirmControlsEnabled(boolean enabled) {
        for (View v : new View[]{etGoodQty, etScrapQty, etDowntime, btnReject, btnSubmit}) {
            v.setEnabled(enabled);
            v.setAlpha(enabled ? 1f : 0.5f);
        }
        for (EditText field : new EditText[]{etGoodQty, etScrapQty, etDowntime}) {
            field.setFocusable(enabled);
            field.setFocusableInTouchMode(enabled);
        }
    }

    /** Enable/dim a quick-action card. */
    private void setCardEnabled(MaterialCardView card, boolean enabled) {
        card.setEnabled(enabled);
        card.setClickable(enabled);
        card.setAlpha(enabled ? 1f : 0.5f);
    }

    /**
     * Populates the OPER transaction table and its "done / total" progress
     * header, or shows the empty placeholder when there are no rows.
     */
    private void renderOperTable(RuncardLoadResult data, OperTrackingRow active) {
        operAdapter.submit(data.operRows, active);
        int total = operAdapter.getItemCount();
        if (total == 0) {
            rvOperRows.setVisibility(View.GONE);
            tvOperEmpty.setVisibility(View.VISIBLE);
            tvOperProgress.setText("—");
        } else {
            rvOperRows.setVisibility(View.VISIBLE);
            tvOperEmpty.setVisibility(View.GONE);
            tvOperProgress.setText(operAdapter.doneCount() + "/" + total + " Done");
        }
    }

    /** Display label for the status pill in the blue header. */
    private String statusLabel(RuncardStatus status) {
        switch (status) {
            case HOLD:
                return "On Hold";
            case DONE:
                return "Confirmed";
            case ACTIVE:
            default:
                return "In Progress";
        }
    }

    /** Reveal the dashboard and enable every action. */
    private void unlockDashboard() {
        lockedOverlay.setVisibility(View.GONE);
        dashboardContent.setVisibility(View.VISIBLE);
        setActionsEnabled(true);
    }

    // ============================================================
    // STEP 4) SPECIAL PROCESS VERIFICATION (LoadStepConf)
    // ============================================================

    /**
     * Queries the CIM backend (/api/cim/check-step) for the machine/quality setup
     * conditions of this runcard. SAVE CONFIRM (btnSubmit) is locked immediately and
     * only re-enabled if every condition passes.
     *
     * For now this SIMULATES the network round-trip. Flip {@link #simulateStepConfPass}
     * to false to see the failing/locked state. Swap the simulated block for a real
     * Retrofit call returning {@link CimStepConfigResponse} when the endpoint is live.
     */
    private void checkSpecialProcessConditions(String runcardId, String workCenterId) {
        // Lock the primary action up-front while verification is pending.
        setSaveConfirmEnabled(false);
        tvStepConfError.setVisibility(View.GONE);
        layoutStepActions.setVisibility(View.GONE);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            // Ignore a stale result if the operator has already returned to scan.
            if (lockedOverlay.getVisibility() == View.VISIBLE) {
                return;
            }

            // ---- SIMULATED RESPONSE (replace with real API result) ----
            CimStepConfigResponse result = new CimStepConfigResponse();
            if (simulateStepConfPass) {
                result.recipeDownloaded = true;
                result.qaParameterApproved = true;
                result.irrOk = true;
                result.fifoOk = true;
                result.icTestRequired = false;
                result.icTestOk = true;
            } else {
                // Example failing setup: recipe OK, but QA pending, FIFO out of
                // order, and this WC needs an IC Test that hasn't been entered.
                result.recipeDownloaded = true;
                result.qaParameterApproved = false;
                result.irrOk = true;
                result.fifoOk = false;
                result.icTestRequired = true;
                result.icTestOk = false;
            }
            // -----------------------------------------------------------

            lastStepConf = result;
            applyStepCondition(result);
        }, 1000L);
    }

    /**
     * StepCondition state machine: gates SAVE CONFIRM on the CIM flags and shows a
     * precise error banner listing exactly what is missing.
     */
    private void applyStepCondition(CimStepConfigResponse condition) {
        if (condition != null && condition.isAllPassed()) {
            // All checks passed → unlock the action, hide the banner + resolves.
            tvStepConfError.setVisibility(View.GONE);
            layoutStepActions.setVisibility(View.GONE);
            btnFifo.setVisibility(View.GONE);
            btnIcTest.setVisibility(View.GONE);
            setSaveConfirmEnabled(true);
            return;
        }

        // At least one check failed → keep the action locked and explain why.
        setSaveConfirmEnabled(false);
        tvStepConfError.setText(buildStepConfMessage(condition));
        tvStepConfError.setVisibility(View.VISIBLE);

        // Surface resolve buttons for the conditions the operator can act on.
        boolean showFifo = condition != null && !condition.fifoOk;
        boolean showIcTest = condition != null && !condition.isIcTestSatisfied();
        btnFifo.setVisibility(showFifo ? View.VISIBLE : View.GONE);
        btnIcTest.setVisibility(showIcTest ? View.VISIBLE : View.GONE);
        layoutStepActions.setVisibility(showFifo || showIcTest ? View.VISIBLE : View.GONE);
    }

    /** Builds a human-readable "what's missing" message from the failing flags. */
    private String buildStepConfMessage(CimStepConfigResponse c) {
        if (c == null) {
            return "Cannot Confirm: verification unavailable. Please retry.";
        }
        // Prefer a server-provided message when present.
        if (!TextUtils.isEmpty(c.message)) {
            return "Cannot Confirm: " + c.message;
        }
        java.util.List<String> missing = c.missingConditions();
        return "Cannot Confirm: "
                + (missing.isEmpty() ? "verification failed" : TextUtils.join("; ", missing));
    }

    /**
     * FIFO resolve. The precise behaviour (open the pending-lot list, call an
     * API, or acknowledge) is a pending business decision — for now it records
     * the acknowledgement and re-gates SAVE CONFIRM so the flow can proceed.
     * TODO(Phase 5): wire to the real FIFO check/list once defined.
     */
    private void resolveFifo() {
        new AlertDialog.Builder(this)
                .setTitle("FIFO Check")
                .setMessage("Confirm this lot follows FIFO order and may proceed?")
                .setPositiveButton("Acknowledge", (d, w) -> {
                    if (lastStepConf != null) {
                        lastStepConf.fifoOk = true;
                        applyStepCondition(lastStepConf);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * MDrIC — IC Test entry (TEST Program / BIN / FT Yield). On confirm the
     * result is recorded locally so SAVE CONFIRM unlocks.
     * TODO(Phase 5): POST the IC Test result to the backend once the endpoint
     * exists, then refresh from the server instead of flipping the flag locally.
     */
    private void showIcTestDialog() {
        BottomSheetDialog dialog = buildSheet(R.layout.dialog_ic_test);

        TextInputLayout tilProgram = dialog.findViewById(R.id.tilIcProgram);
        TextInputEditText etProgram = dialog.findViewById(R.id.etIcProgram);
        TextInputEditText etBin = dialog.findViewById(R.id.etIcBin);
        TextInputEditText etFtYield = dialog.findViewById(R.id.etIcFtYield);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnDialogConfirm);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnDialogCancel);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            String program = etProgram == null || etProgram.getText() == null
                    ? "" : etProgram.getText().toString().trim();
            String bin = etBin == null || etBin.getText() == null
                    ? "" : etBin.getText().toString().trim();
            String ftYield = etFtYield == null || etFtYield.getText() == null
                    ? "" : etFtYield.getText().toString().trim();

            if (TextUtils.isEmpty(program) || TextUtils.isEmpty(bin) || TextUtils.isEmpty(ftYield)) {
                tilProgram.setError("Enter TEST Program, BIN and FT Yield");
                return;
            }
            tilProgram.setError(null);

            // TODO(Phase 5): submit (program, bin, ftYield) to backend.
            if (lastStepConf != null) {
                lastStepConf.icTestOk = true;
                applyStepCondition(lastStepConf);
            }
            Toast.makeText(this, "IC Test recorded (" + program + ")", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.show();
    }

    /** Enable/disable the SAVE CONFIRM (Submit) button with a matching dimmed state. */
    private void setSaveConfirmEnabled(boolean enabled) {
        btnSubmit.setEnabled(enabled);
        btnSubmit.setAlpha(enabled ? 1f : 0.5f);
    }

    // ============================================================
    // 6) ERROR HANDLING
    // ============================================================

    private void showError(String message) {
        // Overlay stays up so the operator can scan again.
        new AlertDialog.Builder(this)
                .setTitle("Scan Failed")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    // ============================================================
    // LOCKED STATE (initial) + helpers
    // ============================================================

    private void showLockedState() {
        isFetching = false;
        isSubmittingAction = false;
        currentRuncard = null;
        currentStatus = RuncardStatus.ACTIVE;
        btnSubmit.setText("Submit");
        lockedOverlay.setVisibility(View.VISIBLE);
        dashboardContent.setVisibility(View.INVISIBLE);
        pbLoading.setVisibility(View.GONE);
        fabScan.setClickable(true);
        setActionsEnabled(false);

        etManualRuncard.setText("");
        tilManualRuncard.setError(null);

        // Clear any prior verification banner/state.
        tvStepConfError.setVisibility(View.GONE);
        layoutStepActions.setVisibility(View.GONE);
        lastStepConf = null;

        tvRuncardNo.setText("—");
        tvWorkOrderNo.setText("—");
        tvWorkCenter.setText("—");
        tvStatusPill.setText("—");
        tvProduct.setText("—");
        tvMaterial.setText("—");
        tvAssyLot.setText("—");
        tvDateCode.setText("—");
        tvLotType.setText("—");
        tvActiveOper.setText("—");
        tvReceiveQtyValue.setText("0");
        tvConfirmDates.setText("Start: —   Finish: —   Posting: —");
        operAdapter.clear();
        if (tvOperProgress != null) {
            tvOperProgress.setText("—");
        }
        updatingGoodFromScrap = true;
        etGoodQty.setText("");
        etScrapQty.setText("");
        etDowntime.setText("");
        updatingGoodFromScrap = false;
    }

    private void setActionsEnabled(boolean enabled) {
        float alpha = enabled ? 1f : 0.5f;

        for (View v : new View[]{cardSplit, cardMerge, cardCombine, cardHold,
                btnReject, btnSubmit, etGoodQty, etScrapQty, etDowntime}) {
            v.setEnabled(enabled);
            v.setAlpha(alpha);
        }
        for (EditText field : new EditText[]{etGoodQty, etScrapQty, etDowntime}) {
            field.setFocusable(enabled);
            field.setFocusableInTouchMode(enabled);
        }
    }

    private static String safe(String value) {
        return TextUtils.isEmpty(value) ? "—" : value;
    }

    @Override
    protected void onDestroy() {
        if (activeCall != null) {
            activeCall.cancel();
        }
        try {
            unregisterReceiver(dataWedgeReceiver);
        } catch (IllegalArgumentException ignored) {
            // Receiver was never registered — safe to ignore.
        }
        super.onDestroy();
    }

    // ============================================================
    // ZEBRA DATAWEDGE (hardware scanner)
    // ============================================================

    private void registerDataWedge() {
        ContextCompat.registerReceiver(this, dataWedgeReceiver,
                new IntentFilter(DATAWEDGE_ACTION), ContextCompat.RECEIVER_EXPORTED);
    }

    /** Extracts a barcode from a DataWedge broadcast/launch intent and scans it. */
    private void handleScannerIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        String scanned = intent.getStringExtra(DATAWEDGE_EXTRA);
        if (scanned == null) {
            scanned = intent.getStringExtra(DATAWEDGE_EXTRA_LEGACY);
        }
        if (!TextUtils.isEmpty(scanned)) {
            onScanSuccess(scanned.replace("\r", "").replace("\n", "").trim());
        }
    }

    // ============================================================
    // REASON MASTER (Reject / Hold dropdowns)
    // ============================================================

    /**
     * Fills the Reject/Hold reason dropdowns from REASON_MASTER. The hardcoded
     * defaults stay in place until (and unless) the backend returns a list, so
     * the dropdowns always work — even offline or on failure.
     */
    private void loadReasonLists() {
        if (USE_MOCK) {
            return; // keep the hardcoded defaults
        }
        ProductionRetrofitApi api = RetrofitProvider.productionApi();

        api.getRejectReasons().enqueue(new Callback<List<RejectReason>>() {
            @Override
            public void onResponse(@NonNull Call<List<RejectReason>> call,
                                   @NonNull Response<List<RejectReason>> resp) {
                if (resp.isSuccessful() && resp.body() != null && !resp.body().isEmpty()) {
                    rejectReasonLabels.clear();
                    for (RejectReason r : resp.body()) {
                        rejectReasonLabels.add(r.label());
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<RejectReason>> call, @NonNull Throwable t) {
                // Keep the defaults.
            }
        });

        api.getHoldReasons().enqueue(new Callback<List<HoldReason>>() {
            @Override
            public void onResponse(@NonNull Call<List<HoldReason>> call,
                                   @NonNull Response<List<HoldReason>> resp) {
                if (resp.isSuccessful() && resp.body() != null && !resp.body().isEmpty()) {
                    holdReasonLabels.clear();
                    for (HoldReason r : resp.body()) {
                        holdReasonLabels.add(r.label());
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<HoldReason>> call, @NonNull Throwable t) {
                // Keep the defaults.
            }
        });
    }
}
