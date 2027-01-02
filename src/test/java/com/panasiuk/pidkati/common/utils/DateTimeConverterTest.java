package com.panasiuk.pidkati.common.utils;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * Unit tests for {@link DateTimeConverter}.
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@SpringBootTest
class DateTimeConverterTest {

    @Autowired
    private DateTimeConverter dateTimeConverter;

    @TestFactory
    Stream<DynamicTest> testToLocalDateTime() {
        return Stream.of(
            dynamicTest("convert Unix timestamp to LocalDateTime", () -> {
                Long timestamp = 1704067200L; // 2024-01-01 00:00:00 UTC
                LocalDateTime result = dateTimeConverter.toLocalDateTime(timestamp);
                assertNotNull(result);
                assertTrue(result.getYear() >= 2023 && result.getYear() <= 2025);
            }),
            dynamicTest("return null for null timestamp", () -> {
                LocalDateTime result = dateTimeConverter.toLocalDateTime(null);
                assertNull(result);
            }),
            dynamicTest("handle zero timestamp", () -> {
                LocalDateTime result = dateTimeConverter.toLocalDateTime(0L);
                assertNotNull(result);
            }),
            dynamicTest("handle negative timestamp", () -> {
                LocalDateTime result = dateTimeConverter.toLocalDateTime(-1000L);
                assertNotNull(result);
            }),
            dynamicTest("handle future timestamp", () -> {
                Long futureTimestamp = System.currentTimeMillis() / 1000 + 86400; // 1 day in future
                LocalDateTime result = dateTimeConverter.toLocalDateTime(futureTimestamp);
                assertNotNull(result);
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testToUnixTimestamp() {
        return Stream.of(
            dynamicTest("convert LocalDateTime to Unix timestamp", () -> {
                LocalDateTime dateTime = LocalDateTime.of(2024, 1, 1, 0, 0, 0);
                Long result = dateTimeConverter.toUnixTimestamp(dateTime);
                assertNotNull(result);
                assertTrue(result > 0);
            }),
            dynamicTest("return null for null LocalDateTime", () -> {
                Long result = dateTimeConverter.toUnixTimestamp(null);
                assertNull(result);
            }),
            dynamicTest("handle past date", () -> {
                LocalDateTime pastDate = LocalDateTime.of(1970, 1, 1, 0, 0, 0);
                Long result = dateTimeConverter.toUnixTimestamp(pastDate);
                assertNotNull(result);
            }),
            dynamicTest("handle future date", () -> {
                LocalDateTime futureDate = LocalDateTime.of(2100, 1, 1, 0, 0, 0);
                Long result = dateTimeConverter.toUnixTimestamp(futureDate);
                assertNotNull(result);
                assertTrue(result > 0);
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testRoundTripConversion() {
        return Stream.of(
            dynamicTest("round-trip convert timestamp to LocalDateTime and back", () -> {
                Long originalTimestamp = 1704067200L;
                LocalDateTime dateTime = dateTimeConverter.toLocalDateTime(originalTimestamp);
                Long convertedBack = dateTimeConverter.toUnixTimestamp(dateTime);
                assertTrue(Math.abs(originalTimestamp - convertedBack) < 86400); // Within 24 hours
            }),
            dynamicTest("round-trip convert with current timestamp", () -> {
                Long currentTimestamp = System.currentTimeMillis() / 1000;
                LocalDateTime dateTime = dateTimeConverter.toLocalDateTime(currentTimestamp);
                Long convertedBack = dateTimeConverter.toUnixTimestamp(dateTime);
                assertTrue(Math.abs(currentTimestamp - convertedBack) < 86400);
            })
        );
    }
}

