package com.tracker.messaging.rabbit;

import com.tracker.messaging.Topics;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "broker.type", havingValue = "rabbit")
public class RabbitBrokerConfig {

    public static final String EXCHANGE = "footystats.events";
    public static final String MATCH_UPDATED_QUEUE = Topics.MATCH_UPDATED + ".queue";
    public static final String ALERT_TRIGGER_QUEUE = Topics.ALERT_TRIGGER + ".queue";

    @Bean
    CachingConnectionFactory rabbitConnectionFactory(
            @Value("${CLOUDAMQP_URL:amqp://tracker:tracker@localhost:5673}") String addresses) throws Exception {
        com.rabbitmq.client.ConnectionFactory rabbitCf = new com.rabbitmq.client.ConnectionFactory();
        rabbitCf.setUri(addresses);
        return new CachingConnectionFactory(rabbitCf);
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    RabbitTemplate rabbitTemplate(CachingConnectionFactory rabbitConnectionFactory,
                                  MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(rabbitConnectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        return template;
    }

    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            CachingConnectionFactory rabbitConnectionFactory,
            MessageConverter jsonMessageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(rabbitConnectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        return factory;
    }

    @Bean
    TopicExchange exchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    Queue matchUpdatedQueue() {
        return new Queue(MATCH_UPDATED_QUEUE, true);
    }

    @Bean
    Queue alertTriggerQueue() {
        return new Queue(ALERT_TRIGGER_QUEUE, true);
    }

    @Bean
    Binding matchUpdatedBinding(Queue matchUpdatedQueue, TopicExchange exchange) {
        return BindingBuilder.bind(matchUpdatedQueue).to(exchange).with(Topics.MATCH_UPDATED);
    }

    @Bean
    Binding alertTriggerBinding(Queue alertTriggerQueue, TopicExchange exchange) {
        return BindingBuilder.bind(alertTriggerQueue).to(exchange).with(Topics.ALERT_TRIGGER);
    }
}
