package kz.tms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

@ConfigurationProperties("tms")
public record TmsProperties(ZoneId zone, String city, String adminLogin, String adminPassword) {
}
