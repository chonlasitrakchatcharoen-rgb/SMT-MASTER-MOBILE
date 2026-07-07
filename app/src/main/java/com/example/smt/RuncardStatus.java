package com.example.smt;

import java.util.Locale;

/**
 * Runcard lifecycle state, derived from RC_Transaction ConfFin/Flag on the
 * backend (per the G2 flow: H = Hold, X = Done/Confirmed, otherwise Active).
 * Drives which action buttons are available on the dashboard.
 */
enum RuncardStatus {
    /** Normal in-progress runcard — all actions available. */
    ACTIVE,
    /** On hold — only RELEASE is allowed until the hold is lifted. */
    HOLD,
    /** Already confirmed — view-only (GR / Split per business rules). */
    DONE;

    /** Lenient parse of the backend status string; unknown values map to ACTIVE. */
    static RuncardStatus from(String raw) {
        if (raw == null) {
            return ACTIVE;
        }
        switch (raw.trim().toUpperCase(Locale.US)) {
            case "HOLD":
            case "H":
                return HOLD;
            case "DONE":
            case "CONFIRMED":
            case "X":
                return DONE;
            default:
                return ACTIVE;
        }
    }
}
