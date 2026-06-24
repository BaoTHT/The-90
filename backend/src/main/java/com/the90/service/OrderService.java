package com.the90.service;

import com.the90.dto.OrderRequest;
import com.the90.dto.OrderResponse;
import com.the90.dto.OrderDto;
import com.the90.dto.TableDto;
import com.the90.dto.ItemStatusDto;
import com.the90.dto.StaffOrderRequest;
import com.the90.dto.KitchenTableQueueDto;
import com.the90.entity.*;
import com.the90.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final TableSessionRepository tableSessionRepository;
    private final ProductRepository productRepository;
    private final NotificationService notificationService;

    @Transactional
    public OrderResponse createOrder(OrderRequest request, String sessionToken) {
        TableSession session = tableSessionRepository.findBySessionToken(sessionToken)
                .orElseThrow(() -> new IllegalArgumentException("Invalid session token"));

        if (session.getStatus() != SessionStatus.ACTIVE) {
            throw new IllegalStateException("Session is not active");
        }
        if (session.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalStateException("Session has expired");
        }

        // Create Order
        Order order = Order.builder()
                .session(session)
                .status(OrderStatus.PENDING)
                .totalAmount(0L)
                .note(request.getNote())
                .build();

        Order savedOrder = orderRepository.save(order);

        List<OrderDetail> details = new ArrayList<>();
        long totalAmount = 0L;

        for (OrderRequest.OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found"));

            long itemPrice = product.getPrice();
            if (itemReq.getToppings() != null) {
                long toppingsPrice = itemReq.getToppings().stream()
                        .mapToLong(ToppingOption::getPrice)
                        .sum();
                itemPrice += toppingsPrice;
            }

            long itemSubtotal = itemPrice * itemReq.getQuantity();
            totalAmount += itemSubtotal;

            OrderDetail detail = OrderDetail.builder()
                    .order(savedOrder)
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .unitPrice(product.getPrice())
                    .toppings(itemReq.getToppings())
                    .status(ItemStatus.PENDING)
                    .note(itemReq.getNote())
                    .build();

            details.add(orderDetailRepository.save(detail));
        }

        savedOrder.setTotalAmount(totalAmount);
        orderRepository.save(savedOrder);

        // Notify Kitchen
        OrderResponse response = mapToResponse(savedOrder, details);
        OrderDto orderDto = mapToDto(savedOrder, details);
        notificationService.notifyKitchenNewOrder(orderDto);

        // Notify Staff
        RestaurantTable table = session.getTable();
        TableDto tableDto = TableDto.builder()
                .id(table.getId())
                .tableNumber(table.getTableNumber())
                .status(table.getStatus())
                .capacity(table.getCapacity())
                .build();
        notificationService.notifyStaffTableUpdate(tableDto);

        log.info("Created new order {} for table {}", savedOrder.getId(), session.getTable().getTableNumber());
        return response;
    }

    /**
     * Updates an order detail quantity concurrently using a Pessimistic Write Lock.
     */
    @Transactional
    public OrderResponse updateOrderDetailQuantity(UUID detailId, int newQuantity) {
        log.info("Acquiring pessimistic write lock for order detail {}", detailId);
        
        // Acquire Pessimistic Write Lock on the OrderDetail row
        OrderDetail detail = orderDetailRepository.findByIdForUpdate(detailId)
                .orElseThrow(() -> new IllegalArgumentException("Order detail not found"));

        Order order = detail.getOrder();
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Cannot update items of a paid/cancelled order");
        }

        int oldQuantity = detail.getQuantity();
        detail.setQuantity(newQuantity);
        orderDetailRepository.save(detail);

        // Re-calculate order total amount
        List<OrderDetail> details = orderDetailRepository.findByOrderId(order.getId());
        long newTotalAmount = 0L;
        for (OrderDetail od : details) {
            long itemPrice = od.getUnitPrice();
            if (od.getToppings() != null) {
                long toppingsPrice = od.getToppings().stream()
                        .mapToLong(ToppingOption::getPrice)
                        .sum();
                itemPrice += toppingsPrice;
            }
            newTotalAmount += itemPrice * od.getQuantity();
        }

        order.setTotalAmount(newTotalAmount);
        orderRepository.save(order);

        OrderResponse response = mapToResponse(order, details);
        
        // Notify kitchen & customer
        OrderDto orderDto = mapToDto(order, details);
        notificationService.notifyKitchenNewOrder(orderDto);

        ItemStatusDto itemStatusDto = ItemStatusDto.builder()
                .orderDetailId(detail.getId())
                .orderId(order.getId())
                .productName(detail.getProduct().getName())
                .status(detail.getStatus())
                .build();
        notificationService.notifyCustomerItemStatus(order.getSession().getSessionToken(), itemStatusDto);
        
        log.info("Updated order detail quantity from {} to {} under pessimistic lock. New order total: {}", 
                oldQuantity, newQuantity, newTotalAmount);
        
        return response;
    }

    @Transactional
    public OrderResponse updateOrderDetailStatus(UUID detailId, ItemStatus status) {
        OrderDetail detail = orderDetailRepository.findById(detailId)
                .orElseThrow(() -> new IllegalArgumentException("Order detail not found"));

        detail.setStatus(status);
        orderDetailRepository.save(detail);

        List<OrderDetail> details = orderDetailRepository.findByOrderId(detail.getOrder().getId());
        OrderResponse response = mapToResponse(detail.getOrder(), details);

        // Notify client privately about their order progress
        ItemStatusDto itemStatusDto = ItemStatusDto.builder()
                .orderDetailId(detail.getId())
                .orderId(detail.getOrder().getId())
                .productName(detail.getProduct().getName())
                .status(detail.getStatus())
                .build();
        
        String sessionToken = detail.getOrder().getSession().getSessionToken();
        notificationService.notifyCustomerItemStatus(sessionToken, itemStatusDto);

        // If all items are served or cancelled -> notify Staff
        boolean allServed = details.stream()
                .allMatch(d -> d.getStatus() == ItemStatus.SERVED || d.getStatus() == ItemStatus.CANCELLED);
        if (allServed) {
            RestaurantTable table = detail.getOrder().getSession().getTable();
            TableDto tableDto = TableDto.builder()
                    .id(table.getId())
                    .tableNumber(table.getTableNumber())
                    .status(table.getStatus())
                    .capacity(table.getCapacity())
                    .build();
            notificationService.notifyStaffTableUpdate(tableDto);
            log.info("All items in order {} are served/cancelled. Notifying staff.", detail.getOrder().getId());
        }

        log.info("Updated order detail {} status to {}", detailId, status);
        return response;
    }

    public List<OrderResponse> getOrdersBySession(String sessionToken) {
        List<Order> orders = orderRepository.findBySessionSessionTokenOrderByCreatedAtDesc(sessionToken);
        return orders.stream()
                .map(o -> mapToResponse(o, orderDetailRepository.findByOrderId(o.getId())))
                .collect(Collectors.toList());
    }

    public List<OrderResponse.OrderDetailResponse> getKitchenQueue() {
        List<OrderDetail> items = orderDetailRepository.findByStatusIn(List.of(ItemStatus.PENDING, ItemStatus.COOKING));
        return items.stream()
                .filter(d -> d.getOrder().getStatus() == OrderStatus.PENDING)
                .map(d -> OrderResponse.OrderDetailResponse.builder()
                        .id(d.getId())
                        .productId(d.getProduct().getId())
                        .productName(d.getProduct().getName())
                        .productImageUrl(d.getProduct().getImageUrl())
                        .quantity(d.getQuantity())
                        .unitPrice(d.getUnitPrice())
                        .toppings(d.getToppings())
                        .status(d.getStatus())
                        .note(d.getNote())
                        .build())
                .collect(Collectors.toList());
    }

    private OrderResponse mapToResponse(Order order, List<OrderDetail> details) {
        List<OrderResponse.OrderDetailResponse> detailResponses = details.stream()
                .map(d -> OrderResponse.OrderDetailResponse.builder()
                        .id(d.getId())
                        .productId(d.getProduct().getId())
                        .productName(d.getProduct().getName())
                        .productImageUrl(d.getProduct().getImageUrl())
                        .quantity(d.getQuantity())
                        .unitPrice(d.getUnitPrice())
                        .toppings(d.getToppings())
                        .status(d.getStatus())
                        .note(d.getNote())
                        .build())
                .collect(Collectors.toList());

        return OrderResponse.builder()
                .id(order.getId())
                .sessionId(order.getSession().getId())
                .tableNumber(order.getSession().getTable().getTableNumber())
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus())
                .paymentMethod(order.getPaymentMethod())
                .note(order.getNote())
                .createdAt(order.getCreatedAt())
                .details(detailResponses)
                .build();
    }

    private OrderDto mapToDto(Order order, List<OrderDetail> details) {
        List<OrderDto.OrderDetailDto> detailDtos = details.stream()
                .map(d -> OrderDto.OrderDetailDto.builder()
                        .id(d.getId())
                        .productId(d.getProduct().getId())
                        .productName(d.getProduct().getName())
                        .productImageUrl(d.getProduct().getImageUrl())
                        .quantity(d.getQuantity())
                        .unitPrice(d.getUnitPrice())
                        .status(d.getStatus())
                        .note(d.getNote())
                        .build())
                .collect(Collectors.toList());

        return OrderDto.builder()
                .id(order.getId())
                .sessionId(order.getSession().getId())
                .tableNumber(order.getSession().getTable().getTableNumber())
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus())
                .note(order.getNote())
                .createdAt(order.getCreatedAt())
                .details(detailDtos)
                .build();
    }

    public List<OrderResponse> getActiveOrders() {
        List<Order> orders = orderRepository.findAll().stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING)
                .sorted(java.util.Comparator.comparing(Order::getCreatedAt))
                .toList();

        return orders.stream()
                .map(o -> mapToResponse(o, orderDetailRepository.findByOrderId(o.getId())))
                .collect(Collectors.toList());
    }

    @Transactional
    public OrderResponse createOrderOnBehalf(StaffOrderRequest request) {
        TableSession session = tableSessionRepository.findById(request.getSessionId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid session ID"));

        if (session.getStatus() != SessionStatus.ACTIVE) {
            throw new IllegalStateException("Session is not active");
        }
        if (session.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalStateException("Session has expired");
        }

        OrderRequest orderRequest = OrderRequest.builder()
                .items(request.getItems())
                .note(request.getNote())
                .build();

        return createOrder(orderRequest, session.getSessionToken());
    }

    @Transactional
    public void deleteOrderDetail(UUID detailId) {
        OrderDetail detail = orderDetailRepository.findById(detailId)
                .orElseThrow(() -> new IllegalArgumentException("Order detail not found"));

        if (detail.getStatus() != ItemStatus.PENDING) {
            throw new IllegalStateException("Only pending items can be deleted");
        }

        Order order = detail.getOrder();
        orderDetailRepository.delete(detail);

        List<OrderDetail> details = orderDetailRepository.findByOrderId(order.getId());
        if (details.isEmpty()) {
            orderRepository.delete(order);
            log.info("Deleted empty order {}", order.getId());
        } else {
            long newTotalAmount = 0L;
            for (OrderDetail od : details) {
                long itemPrice = od.getUnitPrice();
                if (od.getToppings() != null) {
                    long toppingsPrice = od.getToppings().stream()
                            .mapToLong(ToppingOption::getPrice)
                            .sum();
                    itemPrice += toppingsPrice;
                }
                newTotalAmount += itemPrice * od.getQuantity();
            }
            order.setTotalAmount(newTotalAmount);
            orderRepository.save(order);

            // Notify kitchen
            OrderDto orderDto = mapToDto(order, details);
            notificationService.notifyKitchenNewOrder(orderDto);
        }
        log.info("Deleted order detail {} successfully.", detailId);
    }

    public List<KitchenTableQueueDto> getKitchenQueueGrouped() {
        List<OrderDetail> allDetails = orderDetailRepository.findByStatusIn(List.of(ItemStatus.PENDING, ItemStatus.COOKING));
        
        List<OrderDetail> details = allDetails.stream()
                .filter(d -> d.getOrder().getStatus() == OrderStatus.PENDING)
                .collect(Collectors.toList());
        
        java.util.Map<RestaurantTable, List<OrderDetail>> groupedByTable = details.stream()
                .collect(Collectors.groupingBy(d -> d.getOrder().getSession().getTable()));

        return groupedByTable.entrySet().stream()
                .map(entry -> {
                    RestaurantTable table = entry.getKey();
                    List<OrderDetail> tableDetails = entry.getValue();
                    
                    // Sort items by order creation time
                    tableDetails.sort(java.util.Comparator.comparing(d -> d.getOrder().getCreatedAt()));

                    List<OrderResponse.OrderDetailResponse> itemResponses = tableDetails.stream()
                            .map(d -> OrderResponse.OrderDetailResponse.builder()
                                    .id(d.getId())
                                    .productId(d.getProduct().getId())
                                    .productName(d.getProduct().getName())
                                    .productImageUrl(d.getProduct().getImageUrl())
                                    .quantity(d.getQuantity())
                                    .unitPrice(d.getUnitPrice())
                                    .toppings(d.getToppings())
                                    .status(d.getStatus())
                                    .note(d.getNote())
                                    .build())
                            .toList();

                    return KitchenTableQueueDto.builder()
                            .tableId(table.getId())
                            .tableNumber(table.getTableNumber())
                            .items(itemResponses)
                            .build();
                })
                .sorted(java.util.Comparator.comparing(dto -> dto.getItems().isEmpty() ? Instant.MAX : 
                        details.stream()
                               .filter(d -> d.getId().equals(dto.getItems().get(0).getId()))
                               .map(d -> d.getOrder().getCreatedAt())
                               .findFirst()
                               .orElse(Instant.MAX)))
                .toList();
    }
}
