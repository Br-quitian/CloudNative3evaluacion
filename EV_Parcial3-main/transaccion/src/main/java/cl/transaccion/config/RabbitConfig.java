package cl.transaccion.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.*;

@Configuration(proxyBeanMethods = false)
public class RabbitConfig {
  @Bean
  Declarables rabbitTopology() {
    var events = new DirectExchange("tx.events", true, false);
    var errors = new DirectExchange("tx.dlx", true, false);
    var main =
        QueueBuilder.durable("tx.transactions")
            .quorum()
            .deadLetterExchange("tx.dlx")
            .deadLetterRoutingKey("transaction.failed")
            .withArgument("x-dead-letter-strategy", "at-least-once")
            .withArgument("x-overflow", "reject-publish")
            .build();
    var dlq = QueueBuilder.durable("tx.transactions.dlq").quorum().build();
    return new Declarables(
        events,
        errors,
        main,
        dlq,
        BindingBuilder.bind(main).to(events).with("transaction.created"),
        BindingBuilder.bind(dlq).to(errors).with("transaction.failed"));
  }
}
