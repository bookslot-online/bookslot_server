package com.panasiuk.pidkati.common.utils;

import com.panasiuk.pidkati.common.utils.impl.DeviceUtilsImpl;
import com.panasiuk.pidkati.config.security.ClientIpProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class DeviceUtilsImplTest {

    @Autowired
    private DeviceUtilsImpl deviceUtils;

    @TestFactory
    Stream<DynamicTest> testGenerateDeviceId() {
        return Stream.of(
            dynamicTest("generate device ID from User-Agent and Accept-Language", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                when(request.getHeader("Accept-Language")).thenReturn("en-US");
                
                String deviceId = deviceUtils.generateDeviceId(request);
                assertNotNull(deviceId);
                assertFalse(deviceId.isEmpty());
            }),
            dynamicTest("generate device ID when User-Agent is null", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn(null);
                when(request.getHeader("Accept-Language")).thenReturn("en-US");
                
                String deviceId = deviceUtils.generateDeviceId(request);
                assertNotNull(deviceId);
            }),
            dynamicTest("generate device ID when Accept-Language is null", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                when(request.getHeader("Accept-Language")).thenReturn(null);
                
                String deviceId = deviceUtils.generateDeviceId(request);
                assertNotNull(deviceId);
            }),
            dynamicTest("generate consistent device ID for same inputs", () -> {
                HttpServletRequest request1 = mock(HttpServletRequest.class);
                when(request1.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                when(request1.getHeader("Accept-Language")).thenReturn("en-US");
                
                HttpServletRequest request2 = mock(HttpServletRequest.class);
                when(request2.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                when(request2.getHeader("Accept-Language")).thenReturn("en-US");
                
                String deviceId1 = deviceUtils.generateDeviceId(request1);
                String deviceId2 = deviceUtils.generateDeviceId(request2);
                assertEquals(deviceId1, deviceId2);
            }),
            dynamicTest("generate different device IDs for different inputs", () -> {
                HttpServletRequest request1 = mock(HttpServletRequest.class);
                when(request1.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                when(request1.getHeader("Accept-Language")).thenReturn("en-US");
                
                HttpServletRequest request2 = mock(HttpServletRequest.class);
                when(request2.getHeader("User-Agent")).thenReturn("Chrome/120");
                when(request2.getHeader("Accept-Language")).thenReturn("en-US");
                
                String deviceId1 = deviceUtils.generateDeviceId(request1);
                String deviceId2 = deviceUtils.generateDeviceId(request2);
                assertNotEquals(deviceId1, deviceId2);
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testParseDeviceInfo() {
        return Stream.of(
            dynamicTest("parse Chrome browser info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0.0.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("Chrome"));
            }),
            dynamicTest("parse Firefox browser info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:121.0) Gecko/20100101 Firefox/121.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("Firefox"));
            }),
            dynamicTest("parse Safari browser info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 Safari/605.1.15");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("Safari"));
            }),
            dynamicTest("parse Edge browser info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Edg/120.0.0.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("Edge"));
            }),
            dynamicTest("parse Windows OS info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0.0.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("Windows"));
            }),
            dynamicTest("parse macOS info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Chrome/120.0.0.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("macOS"));
            }),
            dynamicTest("parse Linux info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (X11; Linux x86_64) Chrome/120.0.0.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("Linux"));
            }),
            dynamicTest("parse Android info", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent"))
                    .thenReturn("Mozilla/5.0 (Linux; Android 13) Chrome/120.0.0.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertNotNull(deviceInfo);
                assertTrue(deviceInfo.contains("Android"));
            }),
            dynamicTest("return Unknown Device for null User-Agent", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn(null);
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertEquals("Unknown Device", deviceInfo);
            }),
            dynamicTest("return Unknown Device for empty User-Agent", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertEquals("Unknown Device", deviceInfo);
            }),
            dynamicTest("return Unknown Device for unrecognized User-Agent", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("UnknownBrowser/1.0");
                
                String deviceInfo = deviceUtils.parseDeviceInfo(request);
                assertEquals("Unknown Device", deviceInfo);
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testGetClientIpAddress() {
        DeviceUtilsImpl untrusted = ipUtils(false);
        DeviceUtilsImpl trusted = ipUtils(true);
        return Stream.of(
            dynamicTest("return X-Forwarded-For header value", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");
                
                String ip = untrusted.getClientIpAddress(request);
                assertEquals("192.168.1.1", ip);
            }),
            dynamicTest("prefer CF-Connecting-IP over spoofed X-Forwarded-For when trusted", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("CF-Connecting-IP")).thenReturn("203.0.113.9");
                when(request.getHeader("X-Forwarded-For")).thenReturn("1.1.1.1, 203.0.113.9");
                assertEquals("203.0.113.9", trusted.getClientIpAddress(request));
            }),
            dynamicTest("prefer X-Real-IP over spoofed first X-Forwarded-For hop when trusted", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("CF-Connecting-IP")).thenReturn(null);
                when(request.getHeader("X-Real-IP")).thenReturn("198.51.100.20");
                when(request.getHeader("X-Forwarded-For")).thenReturn("1.1.1.1, 198.51.100.20");
                assertEquals("198.51.100.20", trusted.getClientIpAddress(request));
            }),
            dynamicTest("use rightmost X-Forwarded-For hop when no CF or X-Real-IP", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("CF-Connecting-IP")).thenReturn(null);
                when(request.getHeader("X-Real-IP")).thenReturn(null);
                when(request.getHeader("X-Forwarded-For")).thenReturn("1.1.1.1, 198.51.100.7");
                assertEquals("198.51.100.7", untrusted.getClientIpAddress(request));
            }),
            dynamicTest("ignore spoofed CF-Connecting-IP when trustCloudflareHeaders is false", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("CF-Connecting-IP")).thenReturn("203.0.113.9");
                when(request.getHeader("X-Forwarded-For")).thenReturn("1.1.1.1, 198.51.100.7");
                assertEquals("198.51.100.7", untrusted.getClientIpAddress(request));
            }),
            dynamicTest("return X-Real-IP when X-Forwarded-For is not present and trusted", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("X-Forwarded-For")).thenReturn(null);
                when(request.getHeader("X-Real-IP")).thenReturn("10.0.0.1");
                
                String ip = trusted.getClientIpAddress(request);
                assertEquals("10.0.0.1", ip);
            }),
            dynamicTest("return remote address when headers are not present", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("X-Forwarded-For")).thenReturn(null);
                when(request.getHeader("X-Real-IP")).thenReturn(null);
                when(request.getRemoteAddr()).thenReturn("127.0.0.1");
                
                String ip = untrusted.getClientIpAddress(request);
                assertEquals("127.0.0.1", ip);
            }),
            dynamicTest("trim whitespace from X-Forwarded-For", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("X-Forwarded-For")).thenReturn("  192.168.1.1  ");
                
                String ip = untrusted.getClientIpAddress(request);
                assertEquals("192.168.1.1", ip);
            })
        );
    }

    private static DeviceUtilsImpl ipUtils(boolean trustCloudflareHeaders) {
        ClientIpProperties props = new ClientIpProperties();
        props.setTrustCloudflareHeaders(trustCloudflareHeaders);
        return new DeviceUtilsImpl(props);
    }
}

