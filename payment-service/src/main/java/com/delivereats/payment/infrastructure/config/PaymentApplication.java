package com.delivereats.payment.infrastructure.config;

import com.delivereats.payment.application.service.PaymentApplicationService;
import com.delivereats.payment.domain.port.in.GetPaymentStatusUseCase;
import com.delivereats.payment.domain.port.in.ProcessPaymentUseCase;
import com.delivereats.payment.domain.port.in.RefundPaymentUseCase;
import com.delivereats.payment.domain.port.out.PaymentRepositoryPort;
import com.delivereats.payment.domain.port.out.RiderPort;
import com.delivereats.payment.infrastructure.adapter.in.event.KitchenConfirmedEventSubscriber;
import com.delivereats.payment.infrastructure.adapter.in.rest.PaymentResource;
import com.delivereats.payment.infrastructure.adapter.out.event.EventBusRiderAdapter;
import com.delivereats.payment.infrastructure.adapter.out.persistence.InMemoryPaymentRepository;
import com.delivereats.payment.infrastructure.adapter.out.rest.HttpRiderAdapter;
import com.delivereats.shared.infrastructure.messaging.EventBus;
import com.delivereats.shared.infrastructure.messaging.KafkaEventBus;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.server.ResourceConfig;

import java.net.URI;

public class PaymentApplication {

    public static void main(String[] args) throws Exception {
        String broker = System.getenv().getOrDefault("BROKER", "none");
        String nextServiceUrl = System.getenv().getOrDefault("NEXT_SERVICE_URL", "http://localhost:8083");

        PaymentRepositoryPort repository = new InMemoryPaymentRepository();

        RiderPort riderPort;
        EventBus eventBus = null;

        if ("kafka".equalsIgnoreCase(broker)) {
            eventBus = new KafkaEventBus();
            riderPort = new EventBusRiderAdapter(eventBus);
            System.out.println("[PaymentService] Using async Kafka EventBus adapter");
        } else {
            riderPort = new HttpRiderAdapter(nextServiceUrl);
            System.out.println("[PaymentService] Using sync HTTP adapter (BROKER=none)");
        }

        PaymentApplicationService service = new PaymentApplicationService(repository, riderPort);

        if ("kafka".equalsIgnoreCase(broker)) {
            new KitchenConfirmedEventSubscriber(eventBus, service).subscribe();
        }

        PaymentResource resource = new PaymentResource(service, service, service);

        ResourceConfig config = new ResourceConfig();
        config.register(resource);
        config.register(JacksonFeature.class);
        config.register(new JacksonConfig());

        String uri = "http://0.0.0.0:8080/";
        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(URI.create(uri), config);

        final EventBus busToClose = eventBus;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.shutdownNow();
            if (busToClose != null) busToClose.close();
        }));

        System.out.println("===========================================");
        System.out.println("  Payment Service started");
        System.out.println("  " + uri);
        System.out.println("  Broker: " + broker);
        System.out.println("===========================================");

        Thread.currentThread().join();
    }
}
