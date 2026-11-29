package com.claimsplatform.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class PageResponseTest {

	@Test
	void mapsSpringPageDirectly() {
		Page<String> page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5);

		PageResponse<String> response = PageResponse.from(page);

		assertThat(response.content()).containsExactly("a", "b");
		assertThat(response.page()).isEqualTo(1);
		assertThat(response.size()).isEqualTo(2);
		assertThat(response.totalElements()).isEqualTo(5);
		assertThat(response.totalPages()).isEqualTo(3);
	}

	@Test
	void mapsSpringPageWithElementMapper() {
		Page<Integer> page = new PageImpl<>(List.of(10, 20), PageRequest.of(0, 20), 2);

		PageResponse<String> response = PageResponse.from(page, n -> "item-" + n);

		assertThat(response.content()).containsExactly("item-10", "item-20");
		assertThat(response.page()).isEqualTo(0);
		assertThat(response.size()).isEqualTo(20);
		assertThat(response.totalElements()).isEqualTo(2);
		assertThat(response.totalPages()).isEqualTo(1);
	}
}
