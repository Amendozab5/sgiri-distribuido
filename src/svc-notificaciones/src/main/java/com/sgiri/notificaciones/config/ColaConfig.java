package com.sgiri.notificaciones.config;

import com.sgiri.comun.config.RabbitConfig;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ColaConfig {

    public static final String COLA = "notificaciones.q";

    @Bean
    public Queue colaNotificaciones() {
        return QueueBuilder.durable(COLA)
                .withArgument("x-dead-letter-exchange", RabbitConfig.DLX)
                .build();
    }

    @Bean
    public Declarables enlaces(Queue colaNotificaciones, TopicExchange eventosExchange) {
        Binding tickets = BindingBuilder.bind(colaNotificaciones).to(eventosExchange).with("ticket.*");
        Binding visitas = BindingBuilder.bind(colaNotificaciones).to(eventosExchange).with("visita.*");
        Binding documentos = BindingBuilder.bind(colaNotificaciones).to(eventosExchange).with("documento.*");
        return new Declarables(tickets, visitas, documentos);
    }
}
