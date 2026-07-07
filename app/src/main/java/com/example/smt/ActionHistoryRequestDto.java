package com.example.smt;

import com.google.gson.annotations.SerializedName;

/**
 * Action/History request → RUNCARD_HISTORY (HIS sheet) for SPLIT / MERGE /
 * COMBINE / HOLD. Sent to POST api/production/history.
 *
 * Qty rules (computed client- or server-side):
 *  - SPLIT   : sumQty = motherQty - childQty
 *  - MERGE   : sumQty = motherQty + childQty
 *  - COMBINE : sumQty = motherQty + childQty
 *  - HOLD    : holdRemark carries the Reason_Code; child/qty fields unused.
 */
final class ActionHistoryRequestDto {

    /** RCTYPE enum values. */
    static final String TYPE_SPLIT = "SPLIT";
    static final String TYPE_MERGE = "MERGE";
    static final String TYPE_COMBINE = "COMBINE";
    static final String TYPE_HOLD = "HOLD";
    static final String TYPE_RELEASE = "RELEASE";

    @SerializedName("rcType")         // RCTYPE: SPLIT | MERGE | COMBINE | HOLD
    String rcType;

    @SerializedName("workCenter")     // WORKCENTER e.g. "ICSXXXX"
    String workCenter;

    @SerializedName("operation")      // OPERATION e.g. "0050"
    String operation;

    // ----- Mother (original runcard) -----
    @SerializedName("motherRuncard")  // MOTHERRUNCARD
    String motherRuncard;

    @SerializedName("motherWo")       // MOTHERWO
    String motherWo;

    @SerializedName("motherQty")      // MOTHERQTY
    int motherQty;

    // ----- Child (target runcard for split/merge) -----
    @SerializedName("childRuncard")   // CHILDRUNCARD
    String childRuncard;

    @SerializedName("childWo")        // CHILDWO
    String childWo;

    @SerializedName("childQty")       // CHILDQTY
    int childQty;

    @SerializedName("sumQty")         // SUMQTY (see qty rules above)
    int sumQty;

    @SerializedName("holdRemark")     // HOLDREMARK (Reason_Code for HOLD)
    String holdRemark;

    @SerializedName("cby")            // CBY (User EN / Created by)
    String cby;

    ActionHistoryRequestDto(String rcType, String workCenter, String operation,
                            String motherRuncard, String motherWo, int motherQty,
                            String childRuncard, String childWo, int childQty,
                            int sumQty, String holdRemark, String cby) {
        this.rcType = rcType;
        this.workCenter = workCenter;
        this.operation = operation;
        this.motherRuncard = motherRuncard;
        this.motherWo = motherWo;
        this.motherQty = motherQty;
        this.childRuncard = childRuncard;
        this.childWo = childWo;
        this.childQty = childQty;
        this.sumQty = sumQty;
        this.holdRemark = holdRemark;
        this.cby = cby;
    }
}
