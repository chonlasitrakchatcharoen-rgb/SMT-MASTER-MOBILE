package com.example.smt;

import java.util.List;

final class MergeRequest {
    final String mainRuncard;
    final List<String> sourceRuncards;
    final String workCenter;
    final String operation;
    final String cby;

    MergeRequest(String mainRuncard, List<String> sourceRuncards, String workCenter, String operation, String cby) {
        this.mainRuncard = mainRuncard;
        this.sourceRuncards = sourceRuncards;
        this.workCenter = workCenter;
        this.operation = operation;
        this.cby = cby;
    }
}
