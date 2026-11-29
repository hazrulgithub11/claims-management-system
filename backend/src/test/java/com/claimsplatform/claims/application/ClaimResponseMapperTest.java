package com.claimsplatform.claims.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.domain.AllowedActionsCalculator;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimInformationRequest;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.domain.InformationRequestStatus;
import com.claimsplatform.claims.infrastructure.ClaimInformationRequestRepository;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ClaimResponseMapperTest {

	@Test
	void masksAssignedOfficerForClaimantAndShowsRealOfficerForStaff() {
		UserService userService = mock(UserService.class);
		ClaimInformationRequestRepository infoRequestRepo = mock(ClaimInformationRequestRepository.class);
		ClaimResponseMapper mapper = new ClaimResponseMapper(userService, infoRequestRepo);

		Instant now = Instant.parse("2026-11-29T10:00:00Z");
		User claimantUser = new User("Aisha Rahman", "aisha@example.test", "hash", UserRole.CLAIMANT, now);
		ReflectionTestUtils.setField(claimantUser, "id", 10L);
		User officerUser = new User("Officer One", "officer1@example.test", "hash", UserRole.OFFICER, now);
		ReflectionTestUtils.setField(officerUser, "id", 20L);

		Claim claim = new Claim(
				"CLM-2026-000001",
				10L,
				ClaimType.MOTOR,
				"XA",
				"USD",
				LocalDate.of(2026, 11, 20),
				"Rear-ended at traffic lights.",
				new BigDecimal("4500"),
				now
		);
		ReflectionTestUtils.setField(claim, "id", 42L);
		claim.assignTo(20L, now.plusSeconds(60));

		when(userService.findAllByIds(Set.of(10L))).thenReturn(Map.of(10L, claimantUser));
		when(userService.findAllByIds(Set.of(10L, 20L))).thenReturn(Map.of(10L, claimantUser, 20L, officerUser));

		CurrentUser claimantViewer = new CurrentUser(10L, "aisha@example.test", "Aisha Rahman", UserRole.CLAIMANT);
		ClaimDetailResponse claimantView = mapper.toDetail(claim, claimantViewer);
		assertThat(claimantView.estimatedLoss()).isEqualTo("4500.00");
		assertThat(claimantView.currentOfficer()).isNotNull();
		assertThat(claimantView.currentOfficer().id()).isNull();
		assertThat(claimantView.currentOfficer().name()).isEqualTo("Claims officer");
		assertThat(claimantView.openInformationRequest()).isNull();
		assertThat(claimantView.allowedActions()).containsExactly(AllowedActionsCalculator.UPLOAD_DOCUMENT);

		CurrentUser officerViewer = new CurrentUser(20L, "officer1@example.test", "Officer One", UserRole.OFFICER);
		ClaimDetailResponse officerView = mapper.toDetail(claim, officerViewer);
		assertThat(officerView.currentOfficer()).isNotNull();
		assertThat(officerView.currentOfficer().id()).isEqualTo(20L);
		assertThat(officerView.currentOfficer().name()).isEqualTo("Officer One");
		assertThat(officerView.allowedActions()).containsExactlyInAnyOrder(
				AllowedActionsCalculator.REQUEST_INFORMATION,
				AllowedActionsCalculator.APPROVE,
				AllowedActionsCalculator.REJECT,
				AllowedActionsCalculator.RELEASE
		);
	}

	@Test
	void populatesOpenInformationRequestWithClaimantMasking() {
		UserService userService = mock(UserService.class);
		ClaimInformationRequestRepository infoRequestRepo = mock(ClaimInformationRequestRepository.class);
		ClaimResponseMapper mapper = new ClaimResponseMapper(userService, infoRequestRepo);

		Instant now = Instant.parse("2026-11-29T10:00:00Z");
		User claimantUser = new User("Aisha Rahman", "aisha@example.test", "hash", UserRole.CLAIMANT, now);
		ReflectionTestUtils.setField(claimantUser, "id", 10L);
		User officerUser = new User("Officer One", "officer1@example.test", "hash", UserRole.OFFICER, now);
		ReflectionTestUtils.setField(officerUser, "id", 20L);

		Claim claim = new Claim(
				"CLM-2026-000002",
				10L,
				ClaimType.MOTOR,
				"XA",
				"USD",
				LocalDate.of(2026, 11, 20),
				"Side mirror smashed while parked.",
				new BigDecimal("1200.00"),
				now
		);
		ReflectionTestUtils.setField(claim, "id", 43L);
		claim.assignTo(20L, now.plusSeconds(30));
		claim.requestInformation(now.plusSeconds(60));

		ClaimInformationRequest openReq = new ClaimInformationRequest(43L, 20L, "Please upload repair quote.", now.plusSeconds(60));
		ReflectionTestUtils.setField(openReq, "id", 5L);

		when(infoRequestRepo.findByClaimIdAndStatus(43L, InformationRequestStatus.OPEN)).thenReturn(Optional.of(openReq));
		when(userService.findAllByIds(Set.of(10L))).thenReturn(Map.of(10L, claimantUser));
		when(userService.findAllByIds(Set.of(10L, 20L))).thenReturn(Map.of(10L, claimantUser, 20L, officerUser));

		CurrentUser claimantViewer = new CurrentUser(10L, "aisha@example.test", "Aisha Rahman", UserRole.CLAIMANT);
		ClaimDetailResponse claimantView = mapper.toDetail(claim, claimantViewer);
		assertThat(claimantView.openInformationRequest()).isNotNull();
		assertThat(claimantView.openInformationRequest().id()).isEqualTo(5L);
		assertThat(claimantView.openInformationRequest().requestMessage()).isEqualTo("Please upload repair quote.");
		assertThat(claimantView.openInformationRequest().requestedBy().id()).isNull();
		assertThat(claimantView.openInformationRequest().requestedBy().name()).isEqualTo("Claims officer");

		CurrentUser officerViewer = new CurrentUser(20L, "officer1@example.test", "Officer One", UserRole.OFFICER);
		ClaimDetailResponse officerView = mapper.toDetail(claim, officerViewer);
		assertThat(officerView.openInformationRequest()).isNotNull();
		assertThat(officerView.openInformationRequest().requestedBy().id()).isEqualTo(20L);
		assertThat(officerView.openInformationRequest().requestedBy().name()).isEqualTo("Officer One");
	}
}
