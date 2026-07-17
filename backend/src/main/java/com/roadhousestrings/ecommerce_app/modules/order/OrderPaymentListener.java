package com.roadhousestrings.ecommerce_app.modules.order;

import java.util.logging.Level;
import java.util.logging.Logger;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentMessagingConfig;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusEvent;

@Component
public class OrderPaymentListener {

    private static final Logger logger = Logger.getLogger(OrderPaymentListener.class.getName());
    private static final int MAX_RETRIES = 3;

    private final OrderService orderService;

    public OrderPaymentListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @RabbitListener(queues = PaymentMessagingConfig.PAYMENT_QUEUE)
    public void handlePaymentStatus(PaymentStatusEvent event) {
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                orderService.handlePaymentStatusEvent(event);
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == MAX_RETRIES) {
                    logger.log(Level.WARNING,
                            "Optimistic lock conflict while handling payment event after retries. orderId="
                                    + (event != null ? event.getOrderId() : null),
                            ex);
                    throw ex;
                }

                logger.log(Level.INFO,
                        "Optimistic lock conflict while handling payment event, retrying (attempt "
                                + attempt
                                + "/"
                                + MAX_RETRIES
                                + ") for orderId="
                                + (event != null ? event.getOrderId() : null));
            }
        }
    }
}
