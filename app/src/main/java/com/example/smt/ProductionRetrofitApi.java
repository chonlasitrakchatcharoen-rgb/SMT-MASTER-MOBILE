package com.example.smt;

import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

interface ProductionRetrofitApi {
    @GET("api/runcard/{scannedId}")
    Call<RuncardScanResult> getRuncardByScan(
            @Path("scannedId") String scannedId
    );

    /**
     * Aggregate scan for the new dashboard: detail + status + OPER rows in one
     * round-trip (see {@link RuncardLoadResult} for the contract).
     */
    @GET("api/runcard/{scannedId}/full")
    Call<RuncardLoadResult> getRuncardFull(
            @Path("scannedId") String scannedId
    );

    @GET("api/production/runcards/{runcardNo}")
    Call<ProductionDetail> getProductionDetail(
            @Path("runcardNo") String runcardNo
    );

    @GET("api/auth/verify/{empId}")
    Call<EmployeeProfile> verifyEmployee(
            @Path("empId") String empId
    );

    @GET("api/production/workorders/{workOrderNo}/runcards")
    Call<List<RuncardOverviewModel>> getRuncardsByWorkOrder(
            @Path("workOrderNo") String workOrderNo
    );

    @GET("api/production/reasons/hold")
    Call<List<HoldReason>> getHoldReasons();

    @GET("api/production/reasons/reject")
    Call<List<RejectReason>> getRejectReasons();

    @POST("api/production/hold")
    Call<ResponseBody> saveHoldAction(@Body HoldRequest request);

    @POST("api/production/release")
    Call<ResponseBody> releaseHoldAction(@Body HoldRequest request);

    @POST("api/production/split")
    Call<SplitResponse> splitRuncard(@Body SplitRequest request);

    @POST("api/production/merge")
    Call<MergeResponse> mergeRuncards(@Body MergeRequest request);

    @POST("api/production/reject")
    Call<RejectResponse> saveRejectDetails(@Body RejectRequest request);

    @GET("api/production/runcard/{runcardNo}/validate")
    Call<ValidationResponse> validateRuncard(
            @Path("runcardNo") String runcardNo,
            @Query("workCenter") String workCenter
    );

    @GET("api/production/runcard/{runcardNo}/split-history")
    Call<List<SplitHistoryItem>> getSplitHistory(
            @Path("runcardNo") String runcardNo
    );

    // ===== DB-schema-aligned action endpoints (Confirm / Reject / History) =====

    @POST("api/production/confirm")
    Call<ConfirmResponseDto> saveConfirm(@Body ConfirmRequestDto request);

    @POST("api/production/reject-detail")
    Call<ResponseBody> saveRejectDetail(@Body RejectRequestDto request);

    @POST("api/production/history")
    Call<ResponseBody> saveActionHistory(@Body ActionHistoryRequestDto request);
}
