package com.tracker.messaging.kafka;

import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.SslConfigs;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
@ConditionalOnProperty(name = "broker.type", havingValue = "kafka", matchIfMissing = true)
public class KafkaBrokerConfig {

    @Value("${broker.kafka.topic-prefix:}")
    private String topicPrefix;

    public String getTopicPrefix() {
        return topicPrefix;
    }

    /**
     * Parses KAFKA_URL (Heroku format: kafka+ssl://host1:9096,kafka+ssl://host2:9096)
     * into a plain bootstrap-servers string (host1:9096,host2:9096).
     * Falls back to localhost:9092 when KAFKA_URL is empty (local dev).
     */
    static String parseBootstrapServers(String kafkaUrl) {
        if (kafkaUrl == null || kafkaUrl.isBlank()) {
            return "localhost:9092";
        }
        return kafkaUrl
                .replace("kafka+ssl://", "")
                .replace("kafka://", "");
    }

    /**
     * Detects whether the KAFKA_URL indicates SSL (kafka+ssl:// scheme).
     */
    static boolean isSsl(String kafkaUrl) {
        return kafkaUrl != null && kafkaUrl.contains("kafka+ssl://");
    }

    @Bean
    ProducerFactory<String, Object> kafkaProducerFactory(
            @Value("${broker.kafka.url:}") String kafkaUrl,
            @Value("${broker.kafka.ssl.trusted-cert:}") String trustedCert,
            @Value("${broker.kafka.ssl.client-cert:}") String clientCert,
            @Value("${broker.kafka.ssl.client-key:}") String clientKey) {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, parseBootstrapServers(kafkaUrl));
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        if (isSsl(kafkaUrl)) {
            applySsl(props, trustedCert, clientCert, clientKey);
        }
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> kafkaProducerFactory) {
        return new KafkaTemplate<>(kafkaProducerFactory);
    }

    @Bean
    ConsumerFactory<String, Map<String, Object>> kafkaConsumerFactory(
            @Value("${broker.kafka.url:}") String kafkaUrl,
            @Value("${broker.kafka.group-id:footystats-tracker}") String groupId,
            @Value("${broker.kafka.ssl.trusted-cert:}") String trustedCert,
            @Value("${broker.kafka.ssl.client-cert:}") String clientCert,
            @Value("${broker.kafka.ssl.client-key:}") String clientKey) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, parseBootstrapServers(kafkaUrl));
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JsonDeserializer.class);
        props.put(JsonDeserializer.TRUSTED_PACKAGES, "*");
        props.put(JsonDeserializer.VALUE_DEFAULT_TYPE, "java.util.HashMap");
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        if (isSsl(kafkaUrl)) {
            applySsl(props, trustedCert, clientCert, clientKey);
        }
        return new DefaultKafkaConsumerFactory<>(props);
    }

    @Bean
    ConcurrentKafkaListenerContainerFactory<String, Map<String, Object>> kafkaListenerContainerFactory(
            ConsumerFactory<String, Map<String, Object>> kafkaConsumerFactory) {
        ConcurrentKafkaListenerContainerFactory<String, Map<String, Object>> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(kafkaConsumerFactory);
        return factory;
    }

    private void applySsl(Map<String, Object> props,
                           String trustedCert, String clientCert, String clientKey) {
        props.put(CommonClientConfigs.SECURITY_PROTOCOL_CONFIG, "SSL");
        props.put(SslConfigs.SSL_TRUSTSTORE_TYPE_CONFIG, "PEM");
        props.put(SslConfigs.SSL_TRUSTSTORE_CERTIFICATES_CONFIG, trustedCert);
        props.put(SslConfigs.SSL_KEYSTORE_TYPE_CONFIG, "PEM");
        props.put(SslConfigs.SSL_KEYSTORE_CERTIFICATE_CHAIN_CONFIG, clientCert);
        props.put(SslConfigs.SSL_KEYSTORE_KEY_CONFIG, clientKey);
        props.put(SslConfigs.SSL_ENDPOINT_IDENTIFICATION_ALGORITHM_CONFIG, "");
    }
}
