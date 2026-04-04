package com.roadhousestrings.ecommerce_app.modules.order;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentMessagingConfig;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusEvent;

@Component
public class OrderPaymentListener {

    private final OrderService orderService;

    public OrderPaymentListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @RabbitListener(queues = PaymentMessagingConfig.PAYMENT_QUEUE)
    public void handlePaymentStatus(PaymentStatusEvent event) {
        orderService.handlePaymentStatusEvent(event);
    }
}
