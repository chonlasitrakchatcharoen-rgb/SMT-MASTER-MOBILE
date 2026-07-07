package com.example.smt;

import com.google.gson.annotations.SerializedName;

/**
 * Save Confirm request → RC_Transaction (Confirm sheet).
 * Sent to POST api/production/confirm.
 *
 * Wire names are pinned so this maps 1:1 to the C# ConfirmRequestDto.
 * Quantities are whole numbers; dates/times are pre-formatted strings
 * (EXEC_START_DATE = yyyyMMdd, EXEC_START_TIME = HH:mm:ss).
 */
final class ConfirmRequestDto {

    @SerializedName("orderId")       // ORDERID  (Runcard_detail.Workorder)
    String orderId;

    @SerializedName("routingNo")     // ROUTING_NO (WORKORDER.ROUTING_NO)
    String routingNo;

    @SerializedName("material")      // MATERIAL (WORKORDER.MATERIAL)
    String material;

    @SerializedName("runcard")       // RUNCARD
    String runcard;

    @SerializedName("operation")     // OPERATION e.g. "0050"
    String operation;

    @SerializedName("workCenter")    // WORK_CENTER e.g. "ICS06163"
    String workCenter;

    @SerializedName("yield")         // YIELD (Good Qty)
    int yieldQty;

    @SerializedName("scrap")         // SCRAP (Reject Qty)
    int scrapQty;

    @SerializedName("downtime")      // downtime minutes — backend maps to
    int downtimeMin;                 // BREAK_TIME / CONF_ACTIVITY per final rule

    @SerializedName("execStartDate") // EXEC_START_DATE yyyyMMdd
    String execStartDate;

    @SerializedName("execStartTime") // EXEC_START_TIME HH:mm:ss
    String execStartTime;

    @SerializedName("finConf")       // FIN_CONF flag
    String finConf;

    ConfirmRequestDto(String orderId, String routingNo, String material, String runcard,
                      String operation, String workCenter, int yieldQty, int scrapQty,
                      int downtimeMin, String execStartDate, String execStartTime,
                      String finConf) {
        this.orderId = orderId;
        this.routingNo = routingNo;
        this.material = material;
        this.runcard = runcard;
        this.operation = operation;
        this.workCenter = workCenter;
        this.yieldQty = yieldQty;
        this.scrapQty = scrapQty;
        this.downtimeMin = downtimeMin;
        this.execStartDate = execStartDate;
        this.execStartTime = execStartTime;
        this.finConf = finConf;
    }
}
