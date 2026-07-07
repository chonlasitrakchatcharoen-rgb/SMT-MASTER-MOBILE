package com.example.smt;

import com.google.gson.annotations.SerializedName;

/**
 * Result of POST /G2/PRDConfirm (SAP round-trip). Per the G2 flow the confirm
 * has three outcomes:
 *   "yes"      — confirmed OK
 *   "yes&hold" — confirmed but Auto-HOLD triggered (e.g. Low Yield)
 *   "error"    — validation / SAP error (see message)
 *
 * On success the backend also returns the Goods Receipt (GR) it created.
 *
 * C# DTO:
 * <pre>
 * public class ConfirmResponseDto {
 *     public string Result { get; set; }   // "yes" | "yes&hold" | "error"
 *     public string Message { get; set; }
 *     public string GrNo { get; set; }
 *     public int    GrQty { get; set; }
 *     public string HoldReason { get; set; } // set when Result == "yes&hold"
 * }
 * </pre>
 */
final class ConfirmResponseDto {

    static final String RESULT_OK = "yes";
    static final String RESULT_AUTO_HOLD = "yes&hold";
    static final String RESULT_ERROR = "error";

    @SerializedName("result")
    String result;

    @SerializedName("message")
    String message;

    @SerializedName("grNo")
    String grNo;

    @SerializedName("grQty")
    int grQty;

    @SerializedName("holdReason")
    String holdReason;

    boolean isOk() {
        return RESULT_OK.equalsIgnoreCase(result);
    }

    boolean isAutoHold() {
        return RESULT_AUTO_HOLD.equalsIgnoreCase(result);
    }
}
