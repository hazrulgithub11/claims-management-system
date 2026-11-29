package com.claimsplatform.shared.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
		Jwt jwt,
		Cors cors,
		Storage storage,
		String marketsRaw,
		Seed seed
) {

	public record Jwt(String secret, long ttlMinutes, String issuer) {
		public Jwt {
			if (ttlMinutes <= 0) {
				ttlMinutes = 30;
			}
			if (issuer == null || issuer.isBlank()) {
				issuer = "claims-platform";
			}
		}
	}

	public record Cors(String allowedOrigins) {
		public List<String> allowedOriginList() {
			if (allowedOrigins == null || allowedOrigins.isBlank()) {
				return List.of();
			}
			return Arrays.stream(allowedOrigins.split(","))
					.map(String::trim)
					.filter(s -> !s.isEmpty())
					.toList();
		}
	}

	public record Storage(String dir) {
		public Storage {
			if (dir == null || dir.isBlank()) {
				dir = "./data/uploads";
			}
		}
	}

	public record Seed(
			String managerEmail,
			String managerPassword,
			String officer1Email,
			String officer1Password,
			String officer2Email,
			String officer2Password,
			boolean demoData,
			String demoClaimantEmail,
			String demoClaimantPassword
	) {
	}

	public Map<String, String> markets() {
		if (marketsRaw == null || marketsRaw.isBlank()) {
			return Map.of();
		}
		Map<String, String> parsed = new LinkedHashMap<>();
		for (String entry : marketsRaw.split(",")) {
			String trimmed = entry.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			String[] parts = trimmed.split(":");
			if (parts.length != 2) {
				throw new IllegalStateException("Invalid APP_MARKETS entry (expected CODE:CURRENCY): " + trimmed);
			}
			String code = parts[0].trim().toUpperCase(Locale.ROOT);
			String currency = parts[1].trim().toUpperCase(Locale.ROOT);
			if (code.isEmpty() || currency.length() != 3) {
				throw new IllegalStateException("Invalid APP_MARKETS entry (expected CODE:ISO3): " + trimmed);
			}
			parsed.put(code, currency);
		}
		return Collections.unmodifiableMap(parsed);
	}
}
