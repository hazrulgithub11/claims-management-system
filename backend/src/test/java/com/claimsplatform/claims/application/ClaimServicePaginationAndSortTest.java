package com.claimsplatform.claims.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.shared.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class ClaimServicePaginationAndSortTest {

	@Test
	void parsesDefaultAndWhitelistedSortsAndRejectsUnknownFields() {
		Sort defaultSort = ClaimService.parseSort(null);
		assertThat(defaultSort.getOrderFor("createdAt")).isNotNull();
		assertThat(defaultSort.getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);

		Sort lossAsc = ClaimService.parseSort("estimatedLoss,asc");
		assertThat(lossAsc.getOrderFor("estimatedLoss")).isNotNull();
		assertThat(lossAsc.getOrderFor("estimatedLoss").getDirection()).isEqualTo(Sort.Direction.ASC);

		assertThatThrownBy(() -> ClaimService.parseSort("passwordHash,asc"))
				.isInstanceOf(BadRequestException.class)
				.satisfies(ex -> assertThat(((BadRequestException) ex).getCode()).isEqualTo("VALIDATION_FAILED"));

		assertThatThrownBy(() -> ClaimService.parseSort("createdAt,sideways"))
				.isInstanceOf(BadRequestException.class);
	}

	@Test
	void capsPageSizeAt100AndRejectsInvalidPageOrSize() {
		Pageable capped = ClaimService.buildPageable(0, 500, ClaimService.parseSort(null));
		assertThat(capped.getPageSize()).isEqualTo(100);

		assertThatThrownBy(() -> ClaimService.buildPageable(-1, 20, ClaimService.parseSort(null)))
				.isInstanceOf(BadRequestException.class);
		assertThatThrownBy(() -> ClaimService.buildPageable(0, 0, ClaimService.parseSort(null)))
				.isInstanceOf(BadRequestException.class);
	}
}
