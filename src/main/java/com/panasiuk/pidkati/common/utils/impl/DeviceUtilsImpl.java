package com.panasiuk.pidkati.common.utils.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.ClientIpProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Implementation of device utils service.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Service
public class DeviceUtilsImpl implements DeviceUtils {

    private static final String UNKNOWN_DEVICE = "Unknown Device";
    private static final String UNKNOWN_BROWSER = "Unknown Browser";

    private ClientIpProperties clientIpProperties;

    public DeviceUtilsImpl() {
    }

    public DeviceUtilsImpl(ClientIpProperties clientIpProperties) {
        this.clientIpProperties = clientIpProperties;
    }

    @Autowired(required = false)
    void setClientIpProperties(ClientIpProperties clientIpProperties) {
        this.clientIpProperties = clientIpProperties;
    }

    @Override
    public String generateDeviceId(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        String acceptLanguage = request.getHeader("Accept-Language");
        String fingerprint = (userAgent != null ? userAgent : "") + "|" + (acceptLanguage != null ? acceptLanguage : "");
        
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(fingerprint.getBytes());
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            // Fallback to simple hash
            return String.valueOf(fingerprint.hashCode());
        }
    }

    @Override
    public String parseDeviceInfo(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        if (!StringUtils.hasText(userAgent)) {
            return UNKNOWN_DEVICE;
        }

        String browser = parseBrowser(userAgent);
        String os = parseOperatingSystem(userAgent);
        
        if (UNKNOWN_BROWSER.equals(browser) && UNKNOWN_DEVICE.equals(os)) {
            return UNKNOWN_DEVICE;
        }
        
        return browser + " on " + os;
    }

    @Override
    public String getClientIpAddress(HttpServletRequest request) {
        if (trustCloudflareHeaders()) {
            String cf = firstHeader(request, "CF-Connecting-IP");
            if (cf != null) {
                return cf;
            }
            String trueClient = firstHeader(request, "True-Client-IP");
            if (trueClient != null) {
                return trueClient;
            }
            String realIp = firstHeader(request, "X-Real-IP");
            if (realIp != null) {
                return realIp;
            }
        }
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xForwardedFor)) {
            String[] hops = xForwardedFor.split(",");
            return hops[hops.length - 1].trim();
        }
        return request.getRemoteAddr();
    }

    private boolean trustCloudflareHeaders() {
        return clientIpProperties != null && clientIpProperties.isTrustCloudflareHeaders();
    }

    private static String firstHeader(HttpServletRequest request, String name) {
        String value = request.getHeader(name);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.split(",")[0].trim();
    }

    /**
     * Parse browser name and version from User-Agent.
     */
    private String parseBrowser(String userAgent) {
        if (userAgent == null) return UNKNOWN_BROWSER;
        
        userAgent = userAgent.toLowerCase();
        
        if (userAgent.contains("edg/")) {
            return "Edge";
        } else if (userAgent.contains("chrome/") && !userAgent.contains("edg")) {
            String version = extractVersion(userAgent, "chrome/");
            return "Chrome" + (version != null ? " " + version : "");
        } else if (userAgent.contains("firefox/")) {
            String version = extractVersion(userAgent, "firefox/");
            return "Firefox" + (version != null ? " " + version : "");
        } else if (userAgent.contains("safari/") && !userAgent.contains("chrome")) {
            String version = extractVersion(userAgent, "version/");
            return "Safari" + (version != null ? " " + version : "");
        } else if (userAgent.contains("opera/") || userAgent.contains("opr/")) {
            return "Opera";
        }
        
        return UNKNOWN_BROWSER;
    }

    /**
     * Parse operating system from User-Agent.
     */
    private String parseOperatingSystem(String userAgent) {
        if (userAgent == null) return UNKNOWN_DEVICE;
        
        userAgent = userAgent.toLowerCase();
        
        if (userAgent.contains("windows nt 10.0")) {
            return "Windows 10/11";
        } else if (userAgent.contains("windows nt 6.3")) {
            return "Windows 8.1";
        } else if (userAgent.contains("windows nt 6.2")) {
            return "Windows 8";
        } else if (userAgent.contains("windows nt 6.1")) {
            return "Windows 7";
        } else if (userAgent.contains("windows")) {
            return "Windows";
        } else if (userAgent.contains("mac os x") || userAgent.contains("macintosh")) {
            return "macOS";
        } else if (userAgent.contains("android")) {
            String version = extractVersion(userAgent, "android ");
            return "Android" + (version != null ? " " + version : "");
        } else if (userAgent.contains("linux")) {
            return "Linux";
        } else if (userAgent.contains("iphone") || userAgent.contains("ipad")) {
            return "iOS";
        }
        
        return UNKNOWN_DEVICE;
    }

    /**
     * Extract version number from User-Agent string.
     */
    private String extractVersion(String userAgent, String prefix) {
        int index = userAgent.indexOf(prefix);
        if (index == -1) return null;
        
        int start = index + prefix.length();
        int end = start;
        while (end < userAgent.length() && (Character.isDigit(userAgent.charAt(end)) || userAgent.charAt(end) == '.')) {
            end++;
        }
        
        if (end > start) {
            return userAgent.substring(start, end);
        }
        return null;
    }
}

