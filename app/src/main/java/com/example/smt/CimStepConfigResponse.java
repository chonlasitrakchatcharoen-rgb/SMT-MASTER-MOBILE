package com.example.smt;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps the JSON returned by the CIM "Special Process Verification" endpoint
 * (LoadStepConf; e.g. GET /api/cim/check-step?runcardId=..&workCenterId=..).
 *
 * Each boolean is TRUE when the condition is satisfied (or not required for
 * this work center). The runcard can only be confirmed when every required
 * condition passes. Mirrors the C# DTO:
 * <pre>
 * public class CimStepConfigResponse {
 *     public bool RecipeDownloaded { get; set; }    // Recipe DL (CIM download)
 *     public bool QaParameterApproved { get; set; } // Recipe PR QA
 *     public bool IrrOk { get; set; }               // IRR / HOLD-for-IRR clear
 *     public bool FifoOk { get; set; }              // FIFO sequence order
 *     public bool IcTestRequired { get; set; }      // does this WC need IC Test?
 *     public bool IcTestOk { get; set; }            // IC Test entered/passed
 *     public string Message { get; set; }
 * }
 * </pre>
 */
final class CimStepConfigResponse {

    /** Recipe DL Status — has the machine recipe been downloaded? */
    @SerializedName("recipeDownloaded")
    boolean recipeDownloaded;

    /** Recipe PR QA — have the QA parameters been approved? */
    @SerializedName("qaParameterApproved")
    boolean qaParameterApproved;

    /** IRR / HOLD-for-IRR — true when there is no active IRR inspection lock. */
    @SerializedName("irrOk")
    boolean irrOk;

    /** FIFO — true when this lot is in correct sequential (FIFO) order. */
    @SerializedName("fifoOk")
    boolean fifoOk;

    /** Whether this work center requires an IC Test entry before confirm. */
    @SerializedName("icTestRequired")
    boolean icTestRequired;

    /** IC Test — true when the IC Test activity (BIN/FT Yield) has been entered. */
    @SerializedName("icTestOk")
    boolean icTestOk;

    /** Optional server-provided detail message. */
    @SerializedName("message")
    String message;

    /** IC Test only blocks when it is both required and not yet done. */
    boolean isIcTestSatisfied() {
        return icTestOk || !icTestRequired;
    }

    /** The runcard passes only when every required condition is satisfied. */
    boolean isAllPassed() {
        return recipeDownloaded && qaParameterApproved && irrOk && fifoOk
                && isIcTestSatisfied();
    }

    /** Human-readable list of the conditions that are currently blocking. */
    List<String> missingConditions() {
        List<String> missing = new ArrayList<>();
        if (!recipeDownloaded) {
            missing.add("Recipe not downloaded");
        }
        if (!qaParameterApproved) {
            missing.add("QA parameters not approved");
        }
        if (!irrOk) {
            missing.add("Active IRR / inspection hold");
        }
        if (!fifoOk) {
            missing.add("FIFO sequence not satisfied");
        }
        if (!isIcTestSatisfied()) {
            missing.add("IC Test not completed");
        }
        return missing;
    }
}
