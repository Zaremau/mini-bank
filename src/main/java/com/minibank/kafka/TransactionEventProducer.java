package com.minibank.kafka;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class TransactionEventProducer {
    public static final Logger log = LoggerFactory.getLogger(TransactionEventProducer.class);

    private final KafkaProducer<String,String> producer;
    private final ObjectMapper objectMapper;
    private final  String topic;


    public TransactionEventProducer(
            KafkaProducer<String, String> producer,
            ObjectMapper objectMapper,
            @Value("${kafka.topic}") String topic) {
        this.producer = producer;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    public void sendTransferEvent(TransactionEvent event){
        String key = String.valueOf(event.fromAccountId());
        String payload = objectMapper.writeValueAsString(event);

        ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, payload);

        producer.send(record, (metadata, exception) -> {
            log.info("Событие перевода отправлено в топик {} [partition={}, offset={}]",
                    metadata.topic(), metadata.partition(), metadata.offset());
        });

        producer.send(record, (metadata, exception) -> {
            log.info("Событие перевода отправлено в топик {} [partition={}, offset={}]",
                    metadata.topic(), metadata.partition(), metadata.offset());
        });
    }
}
