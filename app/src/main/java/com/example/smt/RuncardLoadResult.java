package com.example.smt;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Aggregate scan result for the mobile dashboard — one call returns everything
 * the G2 confirm flow needs (LoadKeyData + ShowDetailRuncard + loadviewtran
 * combined, to avoid three round-trips from the shop floor):
 *
 * <pre>
 * GET api/runcard/{scannedId}/full →
 * {
 *   "detail":    { ...ProductionDetail fields... },
 *   "routingNo": "136756",                  // WORKORDER.ROUTING_NO (for Confirm)
 *   "status":    "ACTIVE" | "HOLD" | "DONE",// derived from ConfFin/Flag
 *   "operRows":  [ ...OperTrackingRow... ]  // full transaction table
 * }
 * </pre>
 */
final class RuncardLoadResult {

    @SerializedName("detail")
    ProductionDetail detail;

    @SerializedName("routingNo")
    String routingNo;

    @SerializedName("status")
    String status;

    @SerializedName("operRows")
    List<OperTrackingRow> operRows;

    RuncardStatus runcardStatus() {
        return RuncardStatus.from(status);
    }

    /**
     * The transaction row waiting to be confirmed, per the G2 auto-select rule:
     * ReceiveQty != 0 AND Yield is empty. Falls back to the last non-summary
     * row (mirrors the legacy MainActivity behaviour), or null when no rows.
     */
    OperTrackingRow activeOperRow() {
        if (operRows == null || operRows.isEmpty()) {
            return null;
        }
        for (OperTrackingRow row : operRows) {
            if (isSummaryRow(row)) {
                continue;
            }
            if (parseQty(row.receive) > 0 && isBlankQty(row.yield)) {
                return row;
            }
        }
        for (int i = operRows.size() - 1; i >= 0; i--) {
            OperTrackingRow row = operRows.get(i);
            if (!isSummaryRow(row)) {
                return row;
            }
        }
        return null;
    }

    /** Receive qty of the active row — the max quantity confirmable right now. */
    int activeReceiveQty() {
        OperTrackingRow row = activeOperRow();
        if (row != null && parseQty(row.receive) > 0) {
            return parseQty(row.receive);
        }
        // Fall back to the runcard header quantity.
        if (detail != null) {
            int rc = parseQty(detail.qtyRc);
            return rc > 0 ? rc : parseQty(detail.rcQuantity);
        }
        return 0;
    }

    /** OPER code (e.g. "0050") of the active row, or "" when unknown. */
    String activeOperation() {
        OperTrackingRow row = activeOperRow();
        return row == null || row.oper == null ? "" : row.oper.trim();
    }

    /** Work center (e.g. "ICS06163") of the active row, or "" when unknown. */
    String activeWorkCenter() {
        OperTrackingRow row = activeOperRow();
        if (row == null) {
            return "";
        }
        if (row.wc != null && !row.wc.trim().isEmpty()) {
            return row.wc.trim();
        }
        return row.workCenter == null ? "" : row.workCenter.trim();
    }

    static boolean isSummaryRow(OperTrackingRow row) {
        String oper = row.oper == null ? "" : row.oper.trim();
        String desc = row.description == null ? "" : row.description.toUpperCase();
        return oper.equals("999") || desc.contains("SUMMARY");
    }

    private static boolean isBlankQty(String value) {
        return value == null || value.trim().isEmpty() || value.trim().equals("-");
    }

    /** Lenient qty parse: strips commas, treats "-"/null/garbage as 0. */
    static int parseQty(String value) {
        if (value == null) {
            return 0;
        }
        String normalized = value.replace(",", "").trim();
        if (normalized.isEmpty() || normalized.equals("-")) {
            return 0;
        }
        try {
            return Math.round(Float.parseFloat(normalized));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
