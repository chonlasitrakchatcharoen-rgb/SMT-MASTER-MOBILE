package com.example.smt;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the OPER transaction table (Section 4) of the dashboard.
 *
 * Each row shows OPER / WC / description and a Receive·Yield·Scrap summary,
 * plus a status chip. The active row (the one waiting to be confirmed, per the
 * G2 auto-select rule) is highlighted and labelled "Confirm".
 *
 * Summary rows (OPER 999 / "SUMMARY") are filtered out before binding.
 */
class OperRowAdapter extends RecyclerView.Adapter<OperRowAdapter.RowHolder> {

    // Status chip palette (background, text).
    private static final int DONE_BG = Color.parseColor("#DCFCE7");
    private static final int DONE_FG = Color.parseColor("#16A34A");
    private static final int ACTIVE_BG = Color.parseColor("#DBEAFE");
    private static final int ACTIVE_FG = Color.parseColor("#1D4ED8");
    private static final int PENDING_BG = Color.parseColor("#EEF2F7");
    private static final int PENDING_FG = Color.parseColor("#64748B");

    private final List<OperTrackingRow> rows = new ArrayList<>();
    private OperTrackingRow activeRow;

    /** Replace the table contents. activeRow may be null. */
    void submit(List<OperTrackingRow> newRows, OperTrackingRow active) {
        rows.clear();
        if (newRows != null) {
            for (OperTrackingRow row : newRows) {
                if (!RuncardLoadResult.isSummaryRow(row)) {
                    rows.add(row);
                }
            }
        }
        this.activeRow = active;
        notifyDataSetChanged();
    }

    void clear() {
        rows.clear();
        activeRow = null;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_oper_row, parent, false);
        return new RowHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RowHolder h, int position) {
        OperTrackingRow row = rows.get(position);
        boolean isActive = row == activeRow;

        h.oper.setText(dash(row.oper));
        h.wc.setText(dash(firstNonBlank(row.wc, row.workCenter)));
        h.desc.setText(dash(row.description));
        h.qty.setText("Rcv " + dash(row.receive)
                + " · Yld " + dash(row.yield)
                + " · Scr " + dash(row.scrap));

        h.container.setBackgroundResource(
                isActive ? R.drawable.bg_oper_row_active : R.drawable.bg_oper_row);

        String label;
        int bg, fg;
        if (isActive) {
            label = "Confirm";
            bg = ACTIVE_BG;
            fg = ACTIVE_FG;
        } else if (!isBlank(row.yield)) {
            label = "Done";
            bg = DONE_BG;
            fg = DONE_FG;
        } else {
            label = "Pending";
            bg = PENDING_BG;
            fg = PENDING_FG;
        }
        h.status.setText(label);
        h.status.getBackground().mutate().setTint(bg);
        h.status.setTextColor(fg);
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    /** Count of rows already confirmed (have a Yield) — for the "x/y" header. */
    int doneCount() {
        int done = 0;
        for (OperTrackingRow row : rows) {
            if (!isBlank(row.yield)) {
                done++;
            }
        }
        return done;
    }

    static class RowHolder extends RecyclerView.ViewHolder {
        final View container;
        final TextView oper, wc, desc, qty, status;

        RowHolder(@NonNull View v) {
            super(v);
            container = v.findViewById(R.id.rowContainer);
            oper = v.findViewById(R.id.tvRowOper);
            wc = v.findViewById(R.id.tvRowWc);
            desc = v.findViewById(R.id.tvRowDesc);
            qty = v.findViewById(R.id.tvRowQty);
            status = v.findViewById(R.id.tvRowStatus);
        }
    }

    private static boolean isBlank(String v) {
        return v == null || v.trim().isEmpty() || v.trim().equals("-");
    }

    private static String dash(String v) {
        return isBlank(v) ? "—" : v.trim();
    }

    private static String firstNonBlank(String a, String b) {
        return !isBlank(a) ? a : b;
    }
}
