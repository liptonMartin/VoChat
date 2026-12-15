package com.lipton.rabbit;

import com.lipton.chat.app.ChatHandle;
import com.lipton.rabbit.payloads.RabbitMessagePayload;
import com.lipton.rabbit.payloads.RabbitPayload;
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
            RabbitPayload payload,

            @Header(AmqpHeaders.CONSUMER_QUEUE) String queue
    ) throws IOException {
        if (payload instanceof RabbitMessagePayload(
                UUID roomId,
                byte[] message,
                UUID senderId,
                String senderUsername,
                String filename,
                long createdAt,
                byte[] accumulationHash,
                boolean isFile,
                int currentChunk,
                int chunkCount,
                byte[] initializationVector
        )) {

            log.debug("[{}] Handle roomID: {}, senderId: {}", queue, roomId, senderId);

            chatHandle.sendMessage(
                    roomId,
                    senderId,
                    senderUsername,
                    filename,
                    message,
                    createdAt,
                    accumulationHash,
                    isFile,
                    currentChunk,
                    chunkCount,
                    initializationVector
            );

            return;
        }

        log.error("Error consume message from rabbit. Invalid payload in queue {}!", queue);
    }
}
