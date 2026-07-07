package com.example.smt;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Compact adapter for the Multi-RC picker sheet: when a scanned Work Order
 * resolves to several runcards, each is shown as a selectable row.
 */
class RuncardPickAdapter extends RecyclerView.Adapter<RuncardPickAdapter.PickHolder> {

    interface OnPick {
        void onPicked(String runcardNo);
    }

    private final List<RuncardOverviewModel> rows = new ArrayList<>();
    private final OnPick onPick;

    RuncardPickAdapter(OnPick onPick) {
        this.onPick = onPick;
    }

    void submit(List<RuncardOverviewModel> newRows) {
        rows.clear();
        if (newRows != null) {
            rows.addAll(newRows);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PickHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_runcard_pick, parent, false);
        return new PickHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull PickHolder h, int position) {
        RuncardOverviewModel row = rows.get(position);
        h.rc.setText(display(row.getRuncardNo()));
        // Subtitle blends type / assy / qty so the operator can tell rows apart.
        h.sub.setText(joinNonBlank(row.getType(), row.getAssy(),
                blank(row.getQty()) ? "" : "Qty " + row.getQty()));
        h.status.setText(display(row.getStatus()));
        h.itemView.setOnClickListener(v -> {
            if (onPick != null) {
                onPick.onPicked(row.getRuncardNo());
            }
        });
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class PickHolder extends RecyclerView.ViewHolder {
        final TextView rc, sub, status;

        PickHolder(@NonNull View v) {
            super(v);
            rc = v.findViewById(R.id.tvPickRc);
            sub = v.findViewById(R.id.tvPickSub);
            status = v.findViewById(R.id.tvPickStatus);
        }
    }

    private static boolean blank(String v) {
        return v == null || v.trim().isEmpty();
    }

    private static String display(String v) {
        return blank(v) ? "—" : v.trim();
    }

    private static String joinNonBlank(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!blank(p)) {
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append(p.trim());
            }
        }
        return sb.length() == 0 ? "—" : sb.toString();
    }
}
