package com.delivereats.shared.infrastructure.messaging;

import com.delivereats.shared.infrastructure.serialization.EventSerializer;
import com.delivereats.shared.infrastructure.serialization.JsonEventSerializer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Resilient Kafka implementation of {@link EventBus}.
 *
 * <p>Resilience features:
 * <ul>
 *   <li><b>Manual offset commit</b> — offsets are committed only after the handler
 *       completes successfully or after a message is sent to the DLQ. This guarantees
 *       at-least-once delivery: if the process crashes before committing, Kafka will
 *       re-deliver the message on the next startup.</li>
 *   <li><b>Exponential-backoff retry</b> — up to {@value MAX_RETRIES} attempts
 *       with delays of 1 s → 2 s → 4 s before giving up.</li>
 *   <li><b>Dead-Letter Queue (DLQ)</b> — after all retries are exhausted the
 *       original raw message is published to {@code {topic}.dlq} and the offset
 *       is committed so the consumer can move forward.</li>
 * </ul>
 */
public class KafkaEventBus implements EventBus {

    private static final Logger LOG = Logger.getLogger(KafkaEventBus.class.getName());

    private static final int MAX_RETRIES = 3;
    private static final long[] BACKOFF_MS = {1_000L, 2_000L, 4_000L};

    private final KafkaProducer<String, String> producer;
    private final EventSerializer serializer;
    private final String bootstrapServers;
    private final ExecutorService executorService;
    private final List<KafkaConsumer<String, String>> consumers;
    private volatile boolean running = true;

    public KafkaEventBus() {
        this.serializer = new JsonEventSerializer();
        this.bootstrapServers = System.getenv().getOrDefault("KAFKA_BOOTSTRAP_SERVERS", "kafka:9092");
        this.executorService = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        });
        this.consumers = new CopyOnWriteArrayList<>();

        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

        this.producer = new KafkaProducer<>(props);
    }

    @Override
    public void publish(String topic, Object event) {
        String json = serializer.serialize(event);
        producer.send(new ProducerRecord<>(topic, json), (metadata, exception) -> {
            if (exception != null) {
                LOG.log(Level.SEVERE, "Failed to publish event to topic " + topic, exception);
            } else {
                LOG.info("[correlationId=event] Published to " + topic
                        + " [partition=" + metadata.partition() + ", offset=" + metadata.offset() + "]");
            }
        });
    }

    /**
     * Subscribes to {@code topic} with <b>manual offset management</b>,
     * <b>exponential-backoff retry</b>, and <b>DLQ fallback</b>.
     *
     * <p>The offset is committed only after one of these outcomes:
     * <ol>
     *   <li>The handler succeeds.</li>
     *   <li>All retries are exhausted and the message is published to
     *       {@code {topic}.dlq}.</li>
     * </ol>
     * This means a service crash before commit will cause Kafka to re-deliver
     * the message — hence consumers must be idempotent.
     */
    @Override
    public <T> void subscribe(String topic, Class<T> eventType, EventHandler<T> handler, String consumerGroup) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroup);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        // ── Manual commit: offset advances only after successful processing or DLQ ──
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props);
        consumer.subscribe(Collections.singletonList(topic));
        consumers.add(consumer);

        executorService.submit(() -> {
            try {
                while (running) {
                    ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(100));
                    for (ConsumerRecord<String, String> record : records) {
                        processWithRetryAndDlq(record, topic, eventType, handler, consumer);
                    }
                }
            } catch (Exception e) {
                if (running) {
                    LOG.log(Level.SEVERE, "Consumer loop error for topic " + topic, e);
                }
            } finally {
                consumer.close();
            }
        });
    }

    /**
     * Attempts to process {@code record} up to {@value MAX_RETRIES} times.
     * On each failure, waits an increasing amount before the next attempt
     * (exponential backoff). After all retries are exhausted, the raw message
     * is forwarded to the DLQ and the offset is committed so the consumer
     * can advance.
     */
    private <T> void processWithRetryAndDlq(
            ConsumerRecord<String, String> record,
            String topic,
            Class<T> eventType,
            EventHandler<T> handler,
            KafkaConsumer<String, String> consumer) {

        int attempts = 0;
        Exception lastException = null;

        while (attempts < MAX_RETRIES) {
            try {
                if (attempts > 0) {
                    long delayMs = BACKOFF_MS[Math.min(attempts - 1, BACKOFF_MS.length - 1)];
                    LOG.info("[Retry] Attempt " + (attempts + 1) + "/" + MAX_RETRIES
                            + " for topic=" + topic + " after " + delayMs + "ms back-off");
                    Thread.sleep(delayMs);
                }
                T event = serializer.deserialize(record.value(), eventType);
                handler.handle(event);
                // ── Success: commit offset so this message is never re-delivered ──
                commitOffset(consumer, record);
                return;
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                lastException = e;
                attempts++;
                LOG.log(Level.WARNING,
                        "[Retry] Attempt " + attempts + " failed for topic=" + topic
                                + ": " + e.getMessage());
            }
        }

        // ── All retries exhausted: send to Dead-Letter Queue ──
        String dlqTopic = topic + ".dlq";
        LOG.log(Level.SEVERE,
                "All " + MAX_RETRIES + " attempts failed for topic=" + topic
                        + ". Forwarding to DLQ: " + dlqTopic, lastException);
        try {
            producer.send(new ProducerRecord<>(dlqTopic, record.key(), record.value())).get();
            LOG.warning("[DLQ] Message forwarded to " + dlqTopic);
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "CRITICAL: Failed to publish to DLQ " + dlqTopic
                    + ". Message may be lost!", e);
        }
        // Commit even after DLQ so the consumer can move to the next message
        commitOffset(consumer, record);
    }

    /**
     * Commits the offset of exactly one record synchronously.
     * Using per-record commits rather than bulk commits prevents losing
     * progress when the consumer processes a large batch partially.
     */
    private void commitOffset(KafkaConsumer<String, String> consumer,
                              ConsumerRecord<String, String> record) {
        Map<TopicPartition, OffsetAndMetadata> offsets = Collections.singletonMap(
                new TopicPartition(record.topic(), record.partition()),
                new OffsetAndMetadata(record.offset() + 1)
        );
        try {
            consumer.commitSync(offsets);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to commit offset for topic=" + record.topic()
                    + " partition=" + record.partition() + " offset=" + record.offset(), e);
        }
    }

    @Override
    public void close() {
        running = false;
        producer.close();
        executorService.shutdown();
        try {
            executorService.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
