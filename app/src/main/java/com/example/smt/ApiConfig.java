package com.example.smt;

final class ApiConfig {
    static final String[] BASE_URLS = {
            "http://172.17.19.22:5000/"
    };

    static String primaryBaseUrl() {
        return BASE_URLS[0].endsWith("/") ? BASE_URLS[0] : BASE_URLS[0] + "/";
    }

    private ApiConfig() {
    }
}
