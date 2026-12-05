package com.sgiri.comun.config;

import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Exchange de eventos y conversor JSON compartidos por productores y consumidores. */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "sgiri.eventos";
    public static final String DLX = "sgiri.dlx";

    @Bean
    public TopicExchange eventosExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public FanoutExchange eventosDlx() {
        return new FanoutExchange(DLX, true, false);
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
