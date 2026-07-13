package com.example.aicustomerservice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.aicustomerservice.dto.OrderSummaryDTO;
import com.example.aicustomerservice.entity.OrderEntity;
import com.example.aicustomerservice.entity.Product;
import com.example.aicustomerservice.mapper.OrderMapper;
import com.example.aicustomerservice.service.OrderService;
import com.example.aicustomerservice.service.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class OrderServiceImpl implements OrderService {

    private final OrderMapper orderMapper;
    private final ProductService productService;

    public OrderServiceImpl(OrderMapper orderMapper, ProductService productService) {
        this.orderMapper = orderMapper;
        this.productService = productService;
    }

    @Override
    public List<OrderSummaryDTO> queryOrders(Long userId, String orderNo) {
        ensureUser(userId);
        LambdaQueryWrapper<OrderEntity> wrapper = new LambdaQueryWrapper<OrderEntity>()
                .eq(OrderEntity::getUserId, userId)
                .orderByDesc(OrderEntity::getCreateTime);

        if (orderNo != null && !orderNo.isBlank()) {
            wrapper.eq(OrderEntity::getOrderNo, orderNo.trim());
        }

        List<OrderEntity> orders = orderMapper.selectList(wrapper);
        if (!orders.isEmpty()) {
            return orders.stream().map(this::toSummary).toList();
        }

        return orderMapper.selectList(
                new LambdaQueryWrapper<OrderEntity>()
                        .eq(OrderEntity::getUserId, userId)
                        .orderByDesc(OrderEntity::getCreateTime)
                        .last("limit 3")
        ).stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional
    public OrderSummaryDTO createOrder(Long userId, Long productId, String productKeyword, Integer quantity) {
        ensureUser(userId);
        int resolvedQuantity = quantity == null || quantity <= 0 ? 1 : quantity;
        Product product = resolveProduct(productId, productKeyword);

        boolean stockUpdated = productService.decreaseStock(product.getId(), resolvedQuantity);
        if (!stockUpdated) {
            throw new IllegalArgumentException("库存不足，暂时无法下单");
        }

        LocalDateTime now = LocalDateTime.now();
        OrderEntity order = OrderEntity.builder()
                .orderNo(buildOrderNo())
                .userId(userId)
                .productId(product.getId())
                .productName(product.getName())
                .quantity(resolvedQuantity)
                .payAmount(product.getPrice().multiply(BigDecimal.valueOf(resolvedQuantity)))
                .orderStatus("PENDING_PAYMENT")
                .deliveryStatus("NOT_SHIPPED")
                .refundStatus("NONE")
                .createTime(now)
                .updateTime(now)
                .build();
        orderMapper.insert(order);
        return toSummary(order);
    }

    @Override
    @Transactional
    public OrderSummaryDTO payOrder(Long userId, String orderNo) {
        OrderEntity order = findUserOrder(userId, orderNo);
        if (!"PENDING_PAYMENT".equals(order.getOrderStatus())) {
            throw new IllegalArgumentException("当前订单不需要支付");
        }

        LocalDateTime now = LocalDateTime.now();
        orderMapper.update(
                null,
                new LambdaUpdateWrapper<OrderEntity>()
                        .eq(OrderEntity::getId, order.getId())
                        .set(OrderEntity::getOrderStatus, "PAID")
                        .set(OrderEntity::getDeliveryStatus, "NOT_SHIPPED")
                        .set(OrderEntity::getUpdateTime, now)
        );
        order.setOrderStatus("PAID");
        order.setDeliveryStatus("NOT_SHIPPED");
        order.setUpdateTime(now);
        return toSummary(order);
    }

    @Override
    @Transactional
    public OrderSummaryDTO cancelOrder(Long userId, String orderNo) {
        OrderEntity order = findUserOrder(userId, orderNo);
        if (!List.of("PENDING_PAYMENT", "PAID").contains(order.getOrderStatus())) {
            throw new IllegalArgumentException("当前订单状态不支持取消");
        }

        if (order.getProductId() != null && order.getQuantity() != null) {
            productService.increaseStock(order.getProductId(), order.getQuantity());
        }

        LocalDateTime now = LocalDateTime.now();
        orderMapper.update(
                null,
                new LambdaUpdateWrapper<OrderEntity>()
                        .eq(OrderEntity::getId, order.getId())
                        .set(OrderEntity::getOrderStatus, "CANCELLED")
                        .set(OrderEntity::getDeliveryStatus, "NOT_SHIPPED")
                        .set(OrderEntity::getUpdateTime, now)
        );
        order.setOrderStatus("CANCELLED");
        order.setDeliveryStatus("NOT_SHIPPED");
        order.setUpdateTime(now);
        return toSummary(order);
    }

    @Override
    @Transactional
    public OrderSummaryDTO requestRefund(Long userId, String orderNo, String reason) {
        OrderEntity order = findUserOrder(userId, orderNo);
        if (!List.of("PAID", "SHIPPED", "DELIVERED").contains(order.getOrderStatus())) {
            throw new IllegalArgumentException("当前订单状态不支持申请退款");
        }

        LocalDateTime now = LocalDateTime.now();
        orderMapper.update(
                null,
                new LambdaUpdateWrapper<OrderEntity>()
                        .eq(OrderEntity::getId, order.getId())
                        .set(OrderEntity::getRefundStatus, "REQUESTED")
                        .set(OrderEntity::getUpdateTime, now)
        );
        order.setRefundStatus("REQUESTED");
        order.setUpdateTime(now);
        return toSummary(order);
    }

    private OrderEntity findUserOrder(Long userId, String orderNo) {
        ensureUser(userId);
        if (orderNo == null || orderNo.isBlank()) {
            throw new IllegalArgumentException("orderNo 不能为空");
        }

        OrderEntity order = orderMapper.selectOne(
                new LambdaQueryWrapper<OrderEntity>()
                        .eq(OrderEntity::getUserId, userId)
                        .eq(OrderEntity::getOrderNo, orderNo.trim())
                        .last("limit 1")
        );

        if (order == null) {
            throw new IllegalArgumentException("未找到该订单，或该订单不属于当前用户");
        }
        return order;
    }

    private void ensureUser(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("请先登录后再查询订单");
        }
    }

    private Product resolveProduct(Long productId, String productKeyword) {
        Optional<Product> product = productId != null
                ? productService.getProductEntity(productId)
                : productService.findProductByKeyword(productKeyword);

        return product.orElseThrow(() -> new IllegalArgumentException("未找到要下单的商品"));
    }

    private String buildOrderNo() {
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }

    private OrderSummaryDTO toSummary(OrderEntity order) {
        return new OrderSummaryDTO(
                order.getId(),
                order.getOrderNo(),
                order.getProductId(),
                order.getProductName(),
                order.getQuantity(),
                order.getPayAmount(),
                order.getOrderStatus(),
                order.getDeliveryStatus(),
                order.getLogisticsNo(),
                order.getEstimatedDeliveryTime(),
                order.getRefundStatus()
        );
    }
}
