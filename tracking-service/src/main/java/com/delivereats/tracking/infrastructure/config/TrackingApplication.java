package com.delivereats.tracking.infrastructure.config;

import com.delivereats.shared.infrastructure.messaging.EventBus;
import com.delivereats.shared.infrastructure.messaging.KafkaEventBus;
import com.delivereats.tracking.application.service.TrackingApplicationService;
import com.delivereats.tracking.domain.port.in.CreateTrackingUseCase;
import com.delivereats.tracking.domain.port.in.GetTrackingUseCase;
import com.delivereats.tracking.domain.port.out.TrackingEventPublisherPort;
import com.delivereats.tracking.domain.port.out.TrackingRepositoryPort;
import com.delivereats.tracking.infrastructure.adapter.in.event.NotificationSentEventSubscriber;
import com.delivereats.tracking.infrastructure.adapter.in.rest.TrackingResource;
import com.delivereats.tracking.infrastructure.adapter.out.event.EventBusTrackingPublisherAdapter;
import com.delivereats.tracking.infrastructure.adapter.out.persistence.InMemoryTrackingRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.server.ResourceConfig;

import java.net.URI;

public class TrackingApplication {

    private static final String BASE_URI = "http://0.0.0.0:8080/";

    public static void main(String[] args) {
        String broker = System.getenv().getOrDefault("BROKER", "none");

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        TrackingRepositoryPort repository = new InMemoryTrackingRepository();

        TrackingEventPublisherPort eventPublisher = null;
        EventBus eventBus = null;

        if ("kafka".equalsIgnoreCase(broker)) {
            eventBus = new KafkaEventBus();
            eventPublisher = new EventBusTrackingPublisherAdapter(eventBus);
            System.out.println("[TrackingService] Using async Kafka EventBus adapter");
        }

        TrackingApplicationService trackingService = new TrackingApplicationService(repository, eventPublisher);

        if ("kafka".equalsIgnoreCase(broker)) {
            new NotificationSentEventSubscriber(eventBus, trackingService).subscribe();
        }

        TrackingResource trackingResource = new TrackingResource(trackingService, trackingService);

        ResourceConfig config = new ResourceConfig();
        config.register(trackingResource);
        config.register(JacksonFeature.class);
        config.register(new JacksonConfig());

        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(URI.create(BASE_URI), config);

        final EventBus busToClose = eventBus;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.shutdownNow();
            if (busToClose != null) busToClose.close();
        }));

        System.out.println("===========================================");
        System.out.println("  Tracking Service started at " + BASE_URI);
        System.out.println("  Broker: " + broker);
        System.out.println("===========================================");
    }
}
