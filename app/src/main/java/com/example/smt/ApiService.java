package com.example.smt;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface ApiService {
    @GET("api/runcard/{runcardId}")
    Call<RuncardDetail> getRuncardDetail(@Path("runcardId") String runcardId);

    @GET("api/auth/verify/{empId}")
    Call<EmployeeProfile> verifyEmployee(@Path("empId") String empId);

    @POST("api/production/confirm")
    Call<RcTransaction> confirmProduction(@Body RcTransaction transaction);

    @POST("api/production/split")
    Call<RuncardHistory> splitLot(@Body RuncardHistory history);

    @POST("api/production/split")
    Call<SplitResponse> splitRuncard(@Body SplitRequest request);

    @POST("api/production/merge")
    Call<MergeResponse> mergeRuncards(@Body MergeRequest request);

    @POST("api/production/hold")
    Call<Void> holdOrReleaseRuncard(@Body HoldRequest request);

    @POST("api/production/reject")
    Call<RejectResponse> saveRejectDetails(@Body RejectRequest request);
}
