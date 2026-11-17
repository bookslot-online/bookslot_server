package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.BookingIndexInitializer;
import com.panasiuk.pidkati.model.shop.BookingStatus;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderTotals;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import com.panasiuk.pidkati.model.shop.ShopPaymentStatus;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for the booking flow against real MongoDB (unique partial index, repository queries) and
 * real Redis (cache-aside, write-through, eviction). Requires Docker to be available.
 *
 * <p>Containers are started manually in a static block guarded by a Docker availability check so the test is
 * skipped (not failed) when Docker is absent. Uses a minimal Spring context (no full application bootstrap) so
 * external services (iiko, SMTP, Twilio, OpenAI) are not started.</p>
 */
@EnabledIf("dockerAvailable")
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = BookingIntegrationTest.TestConfig.class)
class BookingIntegrationTest {

    static final boolean DOCKER_AVAILABLE = DockerClientFactory.instance().isDockerAvailable();
    static final MongoDBContainer MONGO;
    static final GenericContainer<?> REDIS;
    static {
        if (DOCKER_AVAILABLE) {
            MONGO = new MongoDBContainer(DockerImageName.parse("mongo:7"));
            MONGO.start();
            REDIS = new GenericContainer<>(DockerImageName.parse("redis:7")).withExposedPorts(6379);
            REDIS.start();
        } else {
            MONGO = null;
            REDIS = null;
        }
    }

    static boolean dockerAvailable() {
        return DOCKER_AVAILABLE;
    }

    @Configuration
    @EnableMongoRepositories(basePackages = "com.panasiuk.pidkati.repository.shop")
    @Import({BookingCache.class, BookingIdempotencyService.class, BookingIndexInitializer.class})
    static class TestConfig {
        @org.springframework.context.annotation.Bean(destroyMethod = "close")
        com.mongodb.client.MongoClient mongoClient() {
            return com.mongodb.client.MongoClients.create(MONGO.getReplicaSetUrl());
        }

        @org.springframework.context.annotation.Bean
        MongoTemplate mongoTemplate(com.mongodb.client.MongoClient mongoClient) {
            return new MongoTemplate(mongoClient, "sushiboss_it");
        }

        @org.springframework.context.annotation.Bean
        RedisTemplate<String, String> redisTemplate() {
            RedisStandaloneConfiguration cfg = new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379));
            LettuceConnectionFactory factory = new LettuceConnectionFactory(cfg);
            factory.afterPropertiesSet();
            RedisTemplate<String, String> template = new RedisTemplate<>();
            template.setConnectionFactory(factory);
            template.setKeySerializer(new StringRedisSerializer());
            template.setValueSerializer(new StringRedisSerializer());
            template.afterPropertiesSet();
            return template;
        }

        @org.springframework.context.annotation.Bean
        com.fasterxml.jackson.databind.ObjectMapper objectMapper() {
            return new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
        }
    }

    @Autowired private ShopOrderRepository shopOrderRepository;
    @Autowired private MongoTemplate mongoTemplate;
    @Autowired private BookingCache bookingCache;
    @Autowired private BookingIdempotencyService idempotencyService;
    @Autowired private BookingIndexInitializer indexInitializer;

    @BeforeEach
    void ensureIndex() {
        indexInitializer.ensureActivePendingBookingIndex();
    }

    @AfterEach
    void cleanup() {
        mongoTemplate.dropCollection(BookingIndexInitializer.COLLECTION);
    }

    @Test
    void uniquePartialIndex_preventsTwoActivePendingBookingsForSameUser() {
        savePending("b-1", "user@example.com", LocalDateTime.now().plusMinutes(20));
        assertThatThrownBy(() -> savePending("b-2", "user@example.com", LocalDateTime.now().plusMinutes(20)))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    }

    @Test
    void uniquePartialIndex_allowsMultiplePaidBookingsForSameUser() {
        savePaid("b-1", "user@example.com");
        savePaid("b-2", "user@example.com");
        assertThat(shopOrderRepository.count()).isEqualTo(2);
    }

    @Test
    void uniquePartialIndex_allowsPendingAfterPreviousExpired() {
        savePending("b-1", "user@example.com", LocalDateTime.now().minusMinutes(1));
        ShopOrder expired = shopOrderRepository.findById("b-1").orElseThrow();
        expired.setBookingStatus(BookingStatus.EXPIRED);
        shopOrderRepository.save(expired);

        savePending("b-2", "user@example.com", LocalDateTime.now().plusMinutes(20));
        assertThat(shopOrderRepository.count()).isEqualTo(2);
    }

    @Test
    void repository_findsActivePendingBooking() {
        savePending("b-1", "user@example.com", LocalDateTime.now().plusMinutes(15));
        Optional<ShopOrder> found = shopOrderRepository
                .findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        "user@example.com", BookingStatus.PENDING, LocalDateTime.now());
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo("b-1");
    }

    @Test
    void repository_doesNotReturnExpiredPending() {
        savePending("b-1", "user@example.com", LocalDateTime.now().minusMinutes(5));
        Optional<ShopOrder> found = shopOrderRepository
                .findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        "user@example.com", BookingStatus.PENDING, LocalDateTime.now());
        assertThat(found).isEmpty();
    }

    @Test
    void ordersMe_returnsPaidBookingsNewestFirst() {
        savePaid("b-old", "user@example.com");
        savePaid("b-new", "user@example.com");
        List<ShopOrder> mine = shopOrderRepository
                .findByCustomerUserLoginAndDraftNotTrueOrderByCreatedAtDesc(
                        "user@example.com", org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        assertThat(mine).hasSize(2);
        assertThat(mine.get(0).getId()).isEqualTo("b-new");
    }

    @Test
    void expirySweeper_flipsStalePendingToExpiredAndEvictsRedis() {
        BookingService bookingService = new BookingService(
                shopOrderRepository,
                org.mockito.Mockito.mock(ShopOrderLineBuilder.class),
                org.mockito.Mockito.mock(ShopCheckoutStripeService.class),
                org.mockito.Mockito.mock(ShopOrderService.class),
                org.mockito.Mockito.mock(com.panasiuk.pidkati.repository.users.UserRepository.class),
                bookingCache,
                idempotencyService,
                new com.panasiuk.pidkati.config.shop.BookingProperties(),
                org.mockito.Mockito.mock(ShopPromoCodeService.class),
                org.mockito.Mockito.mock(ShopFulfillmentScheduleService.class));
        BookingExpirySweeper sweeper = new BookingExpirySweeper(shopOrderRepository, bookingService);
        savePending("b-1", "user@example.com", LocalDateTime.now().minusMinutes(5));
        bookingCache.cacheActiveBooking("user@example.com", "b-1", Duration.ofMinutes(30));

        sweeper.sweepExpiredBookings();

        ShopOrder after = shopOrderRepository.findById("b-1").orElseThrow();
        assertThat(after.getBookingStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(bookingCache.findActiveBookingId("user@example.com")).isEmpty();
    }

    @Test
    void redisCache_writeThroughAndReadBack() {
        ShopOrder booking = savePending("b-1", "user@example.com", LocalDateTime.now().plusMinutes(20));
        bookingCache.cacheBooking(booking, Duration.ofMinutes(20));

        Optional<ShopOrder> hit = bookingCache.findBookingById("b-1");
        assertThat(hit).isPresent();
        assertThat(hit.get().getId()).isEqualTo("b-1");
    }

    @Test
    void idempotencyStore_firstWriteWinsSecondIsNoop() {
        assertThat(idempotencyService.storeIfAbsent("key-1", "b-1", Duration.ofMinutes(30))).isTrue();
        assertThat(idempotencyService.storeIfAbsent("key-1", "b-2", Duration.ofMinutes(30))).isFalse();
        assertThat(idempotencyService.findBookingIdByKey("key-1")).contains("b-1");
    }

    private ShopOrder savePending(String id, String login, LocalDateTime expiresAt) {
        ShopOrder order = baseOrder(id, login)
                .setBookingStatus(BookingStatus.PENDING)
                .setExpiresAt(expiresAt);
        return shopOrderRepository.save(order);
    }

    private ShopOrder savePaid(String id, String login) {
        ShopOrder order = baseOrder(id, login)
                .setBookingStatus(BookingStatus.PAID)
                .setPaymentStatus(ShopPaymentStatus.PAID)
                .setDraft(false);
        return shopOrderRepository.save(order);
    }

    private ShopOrder baseOrder(String id, String login) {
        LocalDateTime now = LocalDateTime.now();
        return new ShopOrder()
                .setId(id)
                .setVersion(0L)
                .setCustomerUserLogin(login)
                .setPaymentMethod(ShopPaymentMethod.CARD)
                .setPaymentStatus(ShopPaymentStatus.UNPAID)
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setDraft(true)
                .setTotals(new ShopOrderTotals().setSubtotalCents(1000L).setDeliveryFeeCents(0L).setTotalCents(1000L))
                .setCreatedAt(now)
                .setUpdatedAt(now);
    }
}
