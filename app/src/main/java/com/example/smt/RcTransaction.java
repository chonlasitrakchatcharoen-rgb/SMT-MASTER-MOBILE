package com.example.smt;

import com.google.gson.annotations.SerializedName;

public class RcTransaction {
    @SerializedName("ID")
    private int id;

    @SerializedName("PLANT")
    private String plant;

    @SerializedName("ORDERID")
    private String orderId;

    @SerializedName("ROUTING_NO")
    private String routingNo;

    @SerializedName("MATERIAL")
    private String material;

    @SerializedName("MATERIAL_DESC")
    private String materialDesc;

    @SerializedName("RUNCARD")
    private String runcard;

    @SerializedName("WORK_CENTER")
    private String workCenter;

    @SerializedName("RECEIVE_QTY")
    private float receiveQty;

    @SerializedName("YIELD")
    private float yieldQty;

    @SerializedName("SCRAP")
    private float scrap;

    @SerializedName("POSTG_DATE")
    private String postgDate;

    public RcTransaction() {
        // Required for Retrofit/Gson serialization and deserialization.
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

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getRoutingNo() {
        return routingNo;
    }

    public void setRoutingNo(String routingNo) {
        this.routingNo = routingNo;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public String getMaterialDesc() {
        return materialDesc;
    }

    public void setMaterialDesc(String materialDesc) {
        this.materialDesc = materialDesc;
    }

    public String getRuncard() {
        return runcard;
    }

    public void setRuncard(String runcard) {
        this.runcard = runcard;
    }

    public String getWorkCenter() {
        return workCenter;
    }

    public void setWorkCenter(String workCenter) {
        this.workCenter = workCenter;
    }

    public float getReceiveQty() {
        return receiveQty;
    }

    public void setReceiveQty(float receiveQty) {
        this.receiveQty = receiveQty;
    }

    public float getYieldQty() {
        return yieldQty;
    }

    public void setYieldQty(float yieldQty) {
        this.yieldQty = yieldQty;
    }

    public float getScrap() {
        return scrap;
    }

    public void setScrap(float scrap) {
        this.scrap = scrap;
    }

    public String getPostgDate() {
        return postgDate;
    }

    public void setPostgDate(String postgDate) {
        this.postgDate = postgDate;
    }
}
