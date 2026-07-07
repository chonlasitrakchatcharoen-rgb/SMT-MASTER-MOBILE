package com.example.smt;

import com.google.gson.annotations.SerializedName;

/**
 * Reject request → REJECT_DETAIL (Reject sheet).
 * Sent to POST api/production/reject-detail.
 *
 * ReasonCode / ReasonDesc are resolved from REJECT_REASON (REASON_MASTER).
 * Distinct from the legacy {@link RejectRequest} (which batches items); this
 * DTO mirrors the DB columns 1:1 for the new dashboard flow.
 */
final class RejectRequestDto {

    @SerializedName("wo")          // Wo (Workorder)
    String wo;

    @SerializedName("runcard")     // Runcard
    String runcard;

    @SerializedName("wcNo")        // WcNo — work center e.g. "ICSXXXX"
    String wcNo;

    @SerializedName("operation")   // Operation e.g. "0050"
    String operation;

    @SerializedName("rejectQty")   // RejectQty
    int rejectQty;

    @SerializedName("reasonCode")  // ReasonCode (mapped from REASON_MASTER)
    String reasonCode;

    @SerializedName("reasonDesc")  // ReasonDesc
    String reasonDesc;

    @SerializedName("cby")         // Cby (User ID / Created by)
    String cby;

    RejectRequestDto(String wo, String runcard, String wcNo, String operation,
                     int rejectQty, String reasonCode, String reasonDesc, String cby) {
        this.wo = wo;
        this.runcard = runcard;
        this.wcNo = wcNo;
        this.operation = operation;
        this.rejectQty = rejectQty;
        this.reasonCode = reasonCode;
        this.reasonDesc = reasonDesc;
        this.cby = cby;
    }
}
