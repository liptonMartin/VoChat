package com.lipton.rabbit;

import com.lipton.chat.app.ChatHandle;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@Component
public class RabbitMqConsumer {
    private final ChatHandle chatHandle;

    @RabbitListener(queues = "#{messageQueueNames}")
    public void consume(
            byte[] message,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) UUID roomId,
            @Header(AmqpHeaders.CONSUMER_QUEUE) String queue
    ) {
        log.info("[{}] Handle roomID: {}, message: {}", queue, roomId, message);

        try {
            chatHandle.sendMessage(roomId, message);
        } catch (IOException e) {
            // TODO: надо не забыть доделать!
            log.error("PLEASE HANDLE THIS BRANCH! ERROR WHILE SEND MESSAGE");
        }

    }

}
