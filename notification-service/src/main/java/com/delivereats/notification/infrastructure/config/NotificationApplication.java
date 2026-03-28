package com.delivereats.notification.infrastructure.config;

import com.delivereats.notification.application.service.NotificationApplicationService;
import com.delivereats.notification.domain.port.in.SendNotificationUseCase;
import com.delivereats.notification.domain.port.out.NotificationRepositoryPort;
import com.delivereats.notification.domain.port.out.TrackingPort;
import com.delivereats.notification.infrastructure.adapter.in.event.OrderFailedEventSubscriber;
import com.delivereats.notification.infrastructure.adapter.in.event.RiderAssignedEventSubscriber;
import com.delivereats.notification.infrastructure.adapter.in.rest.NotificationResource;
import com.delivereats.notification.infrastructure.adapter.out.event.EventBusTrackingAdapter;
import com.delivereats.notification.infrastructure.adapter.out.persistence.InMemoryNotificationRepository;
import com.delivereats.notification.infrastructure.adapter.out.rest.HttpTrackingAdapter;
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

public class NotificationApplication {

    private static final String BASE_URI = "http://0.0.0.0:8080/";

    public static void main(String[] args) {
        String broker = System.getenv().getOrDefault("BROKER", "none");
        String nextServiceUrl = System.getenv().getOrDefault("NEXT_SERVICE_URL", "http://localhost:8085");

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        NotificationRepositoryPort repository = new InMemoryNotificationRepository();

        TrackingPort trackingPort;
        EventBus eventBus = null;

        if ("kafka".equalsIgnoreCase(broker)) {
            eventBus = new KafkaEventBus();
            trackingPort = new EventBusTrackingAdapter(eventBus);
            System.out.println("[NotificationService] Using async Kafka EventBus adapter");
        } else {
            trackingPort = new HttpTrackingAdapter(nextServiceUrl, objectMapper);
            System.out.println("[NotificationService] Using sync HTTP adapter (BROKER=none)");
        }

        SendNotificationUseCase sendNotificationUseCase = new NotificationApplicationService(repository, trackingPort);

        if ("kafka".equalsIgnoreCase(broker)) {
            new RiderAssignedEventSubscriber(eventBus, sendNotificationUseCase).subscribe();
            new OrderFailedEventSubscriber(eventBus, sendNotificationUseCase).subscribe();
        }

        NotificationResource notificationResource = new NotificationResource(sendNotificationUseCase);

        ResourceConfig config = new ResourceConfig();
        config.register(notificationResource);
        config.register(JacksonFeature.class);
        config.register(new JacksonConfig());

        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(URI.create(BASE_URI), config);

        final EventBus busToClose = eventBus;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.shutdownNow();
            if (busToClose != null) busToClose.close();
        }));

        System.out.println("===========================================");
        System.out.println("  Notification Service started at " + BASE_URI);
        System.out.println("  Broker: " + broker);
        System.out.println("===========================================");
    }
}
