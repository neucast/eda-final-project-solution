package com.delivereats.rider.infrastructure.config;

import com.delivereats.rider.application.service.RiderApplicationService;
import com.delivereats.rider.domain.port.in.AssignRiderUseCase;
import com.delivereats.rider.domain.port.in.GetRiderStatusUseCase;
import com.delivereats.rider.domain.port.out.NotificationPort;
import com.delivereats.rider.infrastructure.adapter.in.event.PaymentCompletedEventSubscriber;
import com.delivereats.rider.infrastructure.adapter.in.rest.RiderResource;
import com.delivereats.rider.infrastructure.adapter.out.event.EventBusNotificationAdapter;
import com.delivereats.rider.infrastructure.adapter.out.persistence.InMemoryAssignmentRepository;
import com.delivereats.rider.infrastructure.adapter.out.persistence.InMemoryRiderRepository;
import com.delivereats.rider.infrastructure.adapter.out.rest.HttpNotificationAdapter;
import com.delivereats.shared.infrastructure.messaging.EventBus;
import com.delivereats.shared.infrastructure.messaging.KafkaEventBus;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.internal.inject.AbstractBinder;
import org.glassfish.jersey.server.ResourceConfig;

import java.net.URI;

public class RiderApplication {

    public static void main(String[] args) throws Exception {
        String broker = System.getenv().getOrDefault("BROKER", "none");

        InMemoryRiderRepository riderRepository = new InMemoryRiderRepository();
        InMemoryAssignmentRepository assignmentRepository = new InMemoryAssignmentRepository();

        NotificationPort notificationPort;
        EventBus eventBus = null;

        if ("kafka".equalsIgnoreCase(broker)) {
            eventBus = new KafkaEventBus();
            notificationPort = new EventBusNotificationAdapter(eventBus);
            System.out.println("[RiderService] Using async Kafka EventBus adapter");
        } else {
            notificationPort = new HttpNotificationAdapter();
            System.out.println("[RiderService] Using sync HTTP adapter (BROKER=none)");
        }

        RiderApplicationService riderService = new RiderApplicationService(
                riderRepository, assignmentRepository, notificationPort);

        if ("kafka".equalsIgnoreCase(broker)) {
            new PaymentCompletedEventSubscriber(eventBus, riderService).subscribe();
        }

        ResourceConfig config = new ResourceConfig();
        config.register(RiderResource.class);
        config.register(JacksonFeature.class);
        config.register(new JacksonConfig());
        config.register(new AbstractBinder() {
            @Override
            protected void configure() {
                bind(riderService).to(AssignRiderUseCase.class);
                bind(riderService).to(GetRiderStatusUseCase.class);
            }
        });

        URI uri = URI.create("http://0.0.0.0:8080/");
        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(uri, config);

        final EventBus busToClose = eventBus;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.shutdownNow();
            if (busToClose != null) busToClose.close();
        }));

        System.out.println("Rider Service started at " + uri + " (Broker: " + broker + ")");
        Thread.currentThread().join();
    }
}
