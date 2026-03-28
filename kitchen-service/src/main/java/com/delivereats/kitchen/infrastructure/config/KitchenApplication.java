package com.delivereats.kitchen.infrastructure.config;

import com.delivereats.kitchen.application.service.KitchenApplicationService;
import com.delivereats.kitchen.domain.port.in.ConfirmOrderUseCase;
import com.delivereats.kitchen.domain.port.out.KitchenOrderRepositoryPort;
import com.delivereats.kitchen.domain.port.out.PaymentPort;
import com.delivereats.kitchen.infrastructure.adapter.in.event.OrderCreatedEventSubscriber;
import com.delivereats.kitchen.infrastructure.adapter.in.rest.KitchenResource;
import com.delivereats.kitchen.infrastructure.adapter.out.event.EventBusPaymentAdapter;
import com.delivereats.kitchen.infrastructure.adapter.out.persistence.InMemoryKitchenOrderRepository;
import com.delivereats.kitchen.infrastructure.adapter.out.rest.HttpPaymentAdapter;
import com.delivereats.shared.infrastructure.messaging.EventBus;
import com.delivereats.shared.infrastructure.messaging.KafkaEventBus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.server.ResourceConfig;

import java.net.URI;

public class KitchenApplication {

    private static final String BASE_URI = "http://0.0.0.0:8080/";

    public static void main(String[] args) {
        String broker = System.getenv().getOrDefault("BROKER", "none");
        String nextServiceUrl = System.getenv().getOrDefault("NEXT_SERVICE_URL", "http://localhost:8082");

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        KitchenOrderRepositoryPort repository = new InMemoryKitchenOrderRepository();

        PaymentPort paymentPort;
        EventBus eventBus = null;

        if ("kafka".equalsIgnoreCase(broker)) {
            eventBus = new KafkaEventBus();
            paymentPort = new EventBusPaymentAdapter(eventBus);
            System.out.println("[KitchenService] Using async Kafka EventBus adapter");
        } else {
            paymentPort = new HttpPaymentAdapter(nextServiceUrl, objectMapper);
            System.out.println("[KitchenService] Using sync HTTP adapter (BROKER=none)");
        }

        ConfirmOrderUseCase confirmOrderUseCase = new KitchenApplicationService(repository, paymentPort);

        if ("kafka".equalsIgnoreCase(broker)) {
            new OrderCreatedEventSubscriber(eventBus, confirmOrderUseCase).subscribe();
        }

        KitchenResource kitchenResource = new KitchenResource(confirmOrderUseCase, repository);

        ResourceConfig config = new ResourceConfig();
        config.register(kitchenResource);
        config.register(JacksonFeature.class);
        config.register(new JacksonConfig());

        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(URI.create(BASE_URI), config);

        final EventBus busToClose = eventBus;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.shutdownNow();
            if (busToClose != null) busToClose.close();
        }));

        System.out.println("===========================================");
        System.out.println("  Kitchen Service started at " + BASE_URI);
        System.out.println("  Broker: " + broker);
        System.out.println("===========================================");
    }
}
