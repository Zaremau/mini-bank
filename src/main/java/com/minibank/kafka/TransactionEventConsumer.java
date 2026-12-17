package com.minibank.kafka;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class TransactionEventConsumer {

    public static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private final KafkaConsumer<String, String> consumer;
    private final String topic;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();


    public TransactionEventConsumer(
            KafkaConsumer<String, String> consumer,
            @Value("${kafka.topic}") String topic) {
        this.consumer = consumer;
        this.topic = topic;
    }

    @PostConstruct
    public void start(){
        executorService.submit(this::pollingLoop);
    }

    private void pollingLoop(){
        consumer.subscribe(Collections.singletonList(topic));
        log.info("Kafka-консьюмер подписан на топик {}", topic);

        try {
            while (!Thread.currentThread().isInterrupted()) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(1000));

                for (ConsumerRecord<String, String> record : records) {
                    log.info("Уведомление отправлено: key={}, value={}",
                            record.key(), record.value());
                }
            }
        } catch (WakeupException ignored) {

        } finally {
            consumer.close();
        }
    }

    @PreDestroy
    public void stop(){
        consumer.wakeup();
        executorService.shutdown();
    }
}
