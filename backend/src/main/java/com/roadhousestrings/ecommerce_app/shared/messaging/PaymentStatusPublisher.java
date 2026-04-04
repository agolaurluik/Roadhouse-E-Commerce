package com.roadhousestrings.ecommerce_app.shared.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class PaymentStatusPublisher {
    private static final Logger logger = Logger.getLogger(PaymentStatusPublisher.class.getName());

    private final RabbitTemplate rabbitTemplate;

    public PaymentStatusPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(PaymentStatusEvent event) {
        try {
            rabbitTemplate.convertAndSend(
                    PaymentMessagingConfig.PAYMENT_EXCHANGE,
                    PaymentMessagingConfig.PAYMENT_ROUTING_KEY,
                    event);
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Failed to publish payment event", ex);
            throw new IllegalStateException("Unable to publish payment status event", ex);
        }
    }
}
