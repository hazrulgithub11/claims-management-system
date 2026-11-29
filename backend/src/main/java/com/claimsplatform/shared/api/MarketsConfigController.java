package com.claimsplatform.shared.api;

import com.claimsplatform.shared.config.AppProperties;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the configured market-to-currency mappings (OQ-05, OQ-06) to authenticated clients.
 */
@RestController
@RequestMapping("/api/config")
public class MarketsConfigController {

	private final AppProperties appProperties;

	public MarketsConfigController(AppProperties appProperties) {
		this.appProperties = appProperties;
	}

	@GetMapping("/markets")
	public ResponseEntity<List<MarketConfigResponse>> getMarkets() {
		List<MarketConfigResponse> markets = appProperties.markets().entrySet().stream()
				.map(entry -> new MarketConfigResponse(entry.getKey(), entry.getValue()))
				.toList();
		return ResponseEntity.ok(markets);
	}
}
