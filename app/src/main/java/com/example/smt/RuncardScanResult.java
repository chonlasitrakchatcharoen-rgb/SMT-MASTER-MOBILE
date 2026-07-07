package com.example.smt;

import com.google.gson.annotations.SerializedName;

/**
 * Maps the JSON returned by GET api/runcard/{scannedId}
 * from the ASP.NET Core backend.
 */
final class RuncardScanResult {

    @SerializedName("runcardId")
    String runcardId;

    @SerializedName("workOrder")
    String workOrder;

    @SerializedName("workCenter")
    String workCenter;

    @SerializedName("productName")
    String productName;

    @SerializedName("goodQty")
    long goodQty;
}
