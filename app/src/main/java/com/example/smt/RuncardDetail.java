package com.example.smt;

import com.google.gson.annotations.SerializedName;

public class RuncardDetail {
    @SerializedName("ID")
    private int id;

    @SerializedName("PLANT")
    private String plant;

    @SerializedName("WO")
    private String wo;

    @SerializedName("MATERIAL")
    private String material;

    @SerializedName("RC_TYPE")
    private String rcType;

    @SerializedName("RUNCARD")
    private String runcard;

    @SerializedName("ASSY_LOT")
    private String assyLot;

    @SerializedName("DATE_CODE")
    private String dateCode;

    @SerializedName("QTY")
    private int qty;

    @SerializedName("FLAG")
    private String flag;

    @SerializedName("START_WC")
    private String startWc;

    @SerializedName("CONFIRM_DONE")
    private String confirmDone;

    public RuncardDetail() {
        // Required for Retrofit/Gson deserialization.
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getPlant() {
        return plant;
    }

    public void setPlant(String plant) {
        this.plant = plant;
    }

    public String getWo() {
        return wo;
    }

    public void setWo(String wo) {
        this.wo = wo;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public String getRcType() {
        return rcType;
    }

    public void setRcType(String rcType) {
        this.rcType = rcType;
    }

    public String getRuncard() {
        return runcard;
    }

    public void setRuncard(String runcard) {
        this.runcard = runcard;
    }

    public String getAssyLot() {
        return assyLot;
    }

    public void setAssyLot(String assyLot) {
        this.assyLot = assyLot;
    }

    public String getDateCode() {
        return dateCode;
    }

    public void setDateCode(String dateCode) {
        this.dateCode = dateCode;
    }

    public int getQty() {
        return qty;
    }

    public void setQty(int qty) {
        this.qty = qty;
    }

    public String getFlag() {
        return flag;
    }

    public void setFlag(String flag) {
        this.flag = flag;
    }

    public String getStartWc() {
        return startWc;
    }

    public void setStartWc(String startWc) {
        this.startWc = startWc;
    }

    public String getConfirmDone() {
        return confirmDone;
    }

    public void setConfirmDone(String confirmDone) {
        this.confirmDone = confirmDone;
    }
}
