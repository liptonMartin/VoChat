package com.lipton.common.configs;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class RabbitMqConfig {
    private final String queueName = "vochat.messages.queue";


    @Value("${spring.rabbitmq.exchangeName}")
    private String exchangeName;

    @Value("${spring.rabbitmq.queues}")
    private int queues;

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter(
                "com.lipton.rabbit.payloads"
        );
    }

    @Bean
    public CustomExchange messagesExchange() {
        return new CustomExchange(exchangeName, "x-modulus-hash", true, false);
    }

    @Bean
    public Declarables messageTopology(CustomExchange messagesExchange) {
        List<Declarable> declarables = new ArrayList<>();

        for (int i = 0; i < queues; ++i) {
            var queue = QueueBuilder.durable(queueName + "." + i).singleActiveConsumer().build();
            var binding = BindingBuilder.bind(queue).to(messagesExchange).with("queue." + i).noargs();

            declarables.add(queue);
            declarables.add(binding);
        }

        return new Declarables(declarables);
    }

    @Bean
    public String[] messageQueueNames(Declarables messageTopology) {
        return messageTopology.getDeclarablesByType(Queue.class)
                .stream()
                .map(Queue::getName)
                .toArray(String[]::new);
    }

}
