package com.minibank.kafka;

import com.minibank.exception.InvalidEventFormatException;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.WakeupException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class TransactionEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private final KafkaConsumer<String, String> consumer;
    private final KafkaProducer<String, String> producer;
    private final ObjectMapper objectMapper;
    private final String topic;
    private final String dlqTopic;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    private final Set<UUID> processedEventIds = ConcurrentHashMap.newKeySet();

    public TransactionEventConsumer(
            KafkaConsumer<String, String> consumer,
            KafkaProducer<String, String> producer,
            ObjectMapper objectMapper,
            @Value("${kafka.topic}") String topic,
            @Value("${kafka.dlq-topic}") String dlqTopic) {
        this.consumer = consumer;
        this.producer = producer;
        this.objectMapper = objectMapper;
        this.topic = topic;
        this.dlqTopic = dlqTopic;
    }

    @PostConstruct
    public void start() {
        executorService.submit(this::pollingLoop);
    }

    private void pollingLoop() {
        consumer.subscribe(Collections.singletonList(topic));
        log.info("Kafka-консьюмер подписан на топик {}", topic);

        try {
            while (!Thread.currentThread().isInterrupted()) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(1000));

                for (ConsumerRecord<String, String> record : records) {
                    processRecord(record);
                }

                if (!records.isEmpty()) {
                    consumer.commitSync();
                }
            }
        } catch (WakeupException ignored) {
            // Штатный выход из poll() при остановке приложения
        } finally {
            consumer.close();
            log.info("Kafka-консьюмер корректно остановлен");
        }
    }

    private void processRecord(ConsumerRecord<String, String> record) {
        try {
            TransactionEvent event = parseEvent(record.value());

            if (!processedEventIds.add(event.id())) {
                log.warn("Дубликат события пропущен: eventId={}", event.id());
                return;
            }

            log.info("Уведомление отправлено: eventId={}, from={}, to={}, amount={}",
                    event.id(), event.fromAccountId(), event.toAccountId(), event.amount());

        } catch (InvalidEventFormatException e) {
            log.error("Некорректное сообщение (offset={}), перенаправляем в {}: {}",
                    record.offset(), dlqTopic, e.getMessage());
            sendToDlq(record);
        } catch (Exception e) {
            log.error("Непредвиденная ошибка при обработке сообщения (offset={}), перенаправляем в {}",
                    record.offset(), dlqTopic, e);
            sendToDlq(record);
        }
    }

    private TransactionEvent parseEvent(String rawValue) {
        try {
            TransactionEvent event = objectMapper.readValue(rawValue, TransactionEvent.class);
            if (event == null || event.id() == null) {
                throw new InvalidEventFormatException("Отсутствует обязательное поле eventId");
            }
            return event;
        } catch (InvalidEventFormatException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidEventFormatException("Ошибка десериализации JSON: " + rawValue, e);
        }
    }

    private void sendToDlq(ConsumerRecord<String, String> record) {
        producer.send(new ProducerRecord<>(dlqTopic, record.key(), record.value()), (metadata, ex) -> {
            if (ex != null) {
                log.error("Не удалось отправить сообщение в DLQ: offset={}", record.offset(), ex);
            } else {
                log.info("Битое сообщение успешно отправлено в {} [partition={}, offset={}]",
                        metadata.topic(), metadata.partition(), metadata.offset());
            }
        });
    }

    @PreDestroy
    public void stop() {
        consumer.wakeup();
        executorService.shutdown();
    }
}

