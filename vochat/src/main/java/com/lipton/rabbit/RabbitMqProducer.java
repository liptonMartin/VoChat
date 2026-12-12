package com.lipton.rabbit;

import com.lipton.rabbit.payloads.RabbitPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class RabbitMqProducer {
    private final RabbitTemplate rabbitTemplate;

    @Value("${spring.rabbitmq.exchangeName}")
    private String exchangeName;

    public void send(UUID roomId, RabbitPayload payload) {
        log.info("Successfully push message to rabbit");
        rabbitTemplate.convertAndSend(exchangeName, roomId.toString(), payload);
    }

}
