package com.example.smt;

import com.google.gson.annotations.SerializedName;

public class RuncardHistory {
    @SerializedName("ID")
    private int id;

    @SerializedName("RCTYPE")
    private String rcType;

    @SerializedName("CHILDWO")
    private String childWo;

    @SerializedName("CHILDRUNCARD")
    private String childRuncard;

    @SerializedName("CHILDQTY")
    private float childQty;

    @SerializedName("MOTHERWO")
    private String motherWo;

    @SerializedName("MOTHERRUNCARD")
    private String motherRuncard;

    @SerializedName("MOTHERQTY")
    private float motherQty;

    public RuncardHistory() {
        // Required for Retrofit/Gson serialization and deserialization.
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getRcType() {
        return rcType;
    }

    public void setRcType(String rcType) {
        this.rcType = rcType;
    }

    public String getChildWo() {
        return childWo;
    }

    public void setChildWo(String childWo) {
        this.childWo = childWo;
    }

    public String getChildRuncard() {
        return childRuncard;
    }

    public void setChildRuncard(String childRuncard) {
        this.childRuncard = childRuncard;
    }

    public float getChildQty() {
        return childQty;
    }

    public void setChildQty(float childQty) {
        this.childQty = childQty;
    }

    public String getMotherWo() {
        return motherWo;
    }

    public void setMotherWo(String motherWo) {
        this.motherWo = motherWo;
    }

    public String getMotherRuncard() {
        return motherRuncard;
    }

    public void setMotherRuncard(String motherRuncard) {
        this.motherRuncard = motherRuncard;
    }

    public float getMotherQty() {
        return motherQty;
    }

    public void setMotherQty(float motherQty) {
        this.motherQty = motherQty;
    }
}
