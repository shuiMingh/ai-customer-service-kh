package com.example.aicustomerservice.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("orders")
public class OrderEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("order_no")
    private String orderNo;

    @TableField("user_id")
    private Long userId;

    @TableField("product_id")
    private Long productId;

    @TableField("product_name")
    private String productName;

    private Integer quantity;

    @TableField("pay_amount")
    private BigDecimal payAmount;

    @TableField("order_status")
    private String orderStatus;

    @TableField("delivery_status")
    private String deliveryStatus;

    @TableField("logistics_no")
    private String logisticsNo;

    @TableField("estimated_delivery_time")
    private LocalDateTime estimatedDeliveryTime;

    @TableField("refund_status")
    private String refundStatus;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
