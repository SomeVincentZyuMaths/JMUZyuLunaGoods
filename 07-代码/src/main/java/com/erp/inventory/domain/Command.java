package com.erp.inventory.domain;

import java.math.BigDecimal;
import static com.erp.common.Problem.*;
import static com.erp.inventory.domain.Action.*;

// RTM: FR-01, FR-02, FR-06, G04, V07
public record Command(String documentNo, String sku, String warehouse, Integer quantity, BigDecimal unitPrice,
                      String supplier, String channel, String requestId, Long expectedVersion) {
    public Command(String doc,String sku,String wh,Integer qty,BigDecimal price,String supplier,String channel,String requestId){
        this(doc,sku,wh,qty,price,supplier,channel,requestId,null);
    }
    public Command(String doc,String sku,String wh,int qty,BigDecimal price) {
        this(doc,sku,wh,qty,price,null,null,null);
    }
    public Command normalized(Action a) {
        require(documentNo!=null && documentNo.matches("[A-Za-z0-9_-]{1,48}"),"单号需为 1–48 位字母、数字、短横线或下划线");
        require(requestId==null || ((a==OUTBOUND || a==RELEASE) && requestId.matches("[A-Za-z0-9_-]{1,48}")), "子操作标识无效");
        require(quantity!=null && quantity >= (a==COUNT ? 0:1) && quantity <= (a==COUNT ? StockRules.CAPACITY : 1000000),"数量超出范围");
        require(a==COUNT ? expectedVersion!=null && expectedVersion>=0 : expectedVersion==null,"盘点必须提供当前库存版本");
        Goods.find(sku);
        Goods.other(warehouse);
        boolean priced = a==INBOUND || a==RESERVE;
        if (priced) require(unitPrice!=null && unitPrice.signum()>=0 && unitPrice.scale()<=2
            && unitPrice.compareTo(new BigDecimal("10000000"))<0,"请填写非负单价，最多两位小数");
        require(supplier==null || supplier.matches("[^\\p{Cntrl}]{1,40}"),"供应商无效");
        require(channel==null || channel.matches("[^\\p{Cntrl}]{1,24}"),"渠道无效");
        return new Command(documentNo,sku,warehouse,quantity,priced?unitPrice.setScale(2):null,
            a==INBOUND?supplier:null,a==RESERVE?channel:null,requestId,expectedVersion);
    }
}
