package com.delivereats.order.infrastructure.config;

import com.delivereats.order.application.service.OrderApplicationService;
import com.delivereats.order.domain.port.in.CancelOrderUseCase;
import com.delivereats.order.domain.port.in.CreateOrderUseCase;
import com.delivereats.order.domain.port.in.GetOrderStatusUseCase;
import com.delivereats.order.domain.port.out.KitchenPort;
import com.delivereats.order.infrastructure.adapter.in.event.DlqFailureHandler;
import com.delivereats.order.infrastructure.adapter.in.rest.OrderResource;
import com.delivereats.order.infrastructure.adapter.out.event.EventBusKitchenAdapter;
import com.delivereats.order.infrastructure.adapter.out.persistence.InMemoryOrderRepository;
import com.delivereats.order.infrastructure.adapter.out.rest.HttpKitchenAdapter;
import com.delivereats.shared.infrastructure.messaging.EventBus;
import com.delivereats.shared.infrastructure.messaging.KafkaEventBus;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.internal.inject.AbstractBinder;
import org.glassfish.jersey.server.ResourceConfig;

import java.net.URI;

public class OrderApplication {

    private static final String BASE_URI = "http://0.0.0.0:8080/";

    public static void main(String[] args) throws Exception {
        String broker = System.getenv().getOrDefault("BROKER", "none");
        String kitchenUrl = System.getenv().getOrDefault("NEXT_SERVICE_URL", "http://kitchen-service:8080");

        InMemoryOrderRepository repository = new InMemoryOrderRepository();

        KitchenPort kitchenPort;
        EventBus eventBus = null;

        if ("kafka".equalsIgnoreCase(broker)) {
            eventBus = new KafkaEventBus();
            kitchenPort = new EventBusKitchenAdapter(eventBus);
            System.out.println("[OrderService] Using async Kafka EventBus adapter");
        } else {
            kitchenPort = new HttpKitchenAdapter(kitchenUrl);
            System.out.println("[OrderService] Using sync HTTP adapter (BROKER=none)");
        }

        OrderApplicationService applicationService = new OrderApplicationService(repository, kitchenPort);

        // ── DLQ handler: subscribes to all *.dlq topics, cancels orders, notifies customers ──
        if ("kafka".equalsIgnoreCase(broker)) {
            new DlqFailureHandler(eventBus, applicationService).subscribe();
        }

        ResourceConfig config = new ResourceConfig();
        config.register(OrderResource.class);
        config.register(JacksonFeature.class);
        config.register(JacksonConfig.class);
        config.register(new AbstractBinder() {
            @Override
            protected void configure() {
                bind(applicationService).to(CreateOrderUseCase.class);
                bind(applicationService).to(GetOrderStatusUseCase.class);
                bind(applicationService).to(CancelOrderUseCase.class);
            }
        });

        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(URI.create(BASE_URI), config);

        final EventBus busToClose = eventBus;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("[OrderService] Shutting down...");
            server.shutdownNow();
            if (busToClose != null) busToClose.close();
        }));

        System.out.println("========================================");
        System.out.println("  DeliverEats Order Service started");
        System.out.println("  " + BASE_URI);
        System.out.println("  Broker: " + broker);
        System.out.println("========================================");

        Thread.currentThread().join();
    }
}
