package com.lipton.rabbit;

import com.lipton.rabbit.payloads.RabbitPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RabbitMqProducer {
    private final RabbitTemplate rabbitTemplate;

    @Value("${spring.rabbitmq.exchangeName}")
    private String exchangeName;

    public void send(UUID roomId, RabbitPayload payload) {
        rabbitTemplate.convertAndSend(exchangeName, roomId.toString(), payload);
    }

}
