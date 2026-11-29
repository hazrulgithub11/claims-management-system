package com.claimsplatform.claims.application;

import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.api.dto.TimelineActorResponse;
import com.claimsplatform.claims.api.dto.TimelineEventResponse;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Maps {@link AuditLog} entries to {@link TimelineEventResponse} DTOs with backend-built summaries and strict
 * OQ-10 claimant filtering/masking (feature-specs/audit-log.md §3 & §6).
 */
@Component
public class ClaimTimelineMapper {

	private static final String SYSTEM_ACTOR_NAME = "System";
	private static final String UNKNOWN_USER_NAME = "Unknown user";

	/**
	 * Maps an audit entry for the given viewer, returning {@code null} when the event is hidden from claimants.
	 */
	public TimelineEventResponse toEvent(
			AuditLog entry,
			String claimCurrency,
			CurrentUser viewer,
			Map<Long, User> usersById
	) {
		Objects.requireNonNull(entry, "entry must not be null");
		Objects.requireNonNull(viewer, "viewer must not be null");

		AuditAction action = parseAction(entry.getAction());
		if (viewer.isClaimant() && !isVisibleToClaimant(action)) {
			return null;
		}

		TimelineActorResponse actor = mapActor(entry, viewer, usersById);
		String summary = buildSummary(action, entry, claimCurrency, viewer, actor, usersById);
		Map<String, Object> details = viewer.isClaimant()
				? filterDetailsForClaimant(action, entry.getDetails())
				: copyUnmodifiable(entry.getDetails());

		return new TimelineEventResponse(
				entry.getId(),
				entry.getAction(),
				entry.getCreatedAt(),
				actor,
				summary,
				details
		);
	}

	static boolean isVisibleToClaimant(AuditAction action) {
		if (action == null) {
			return false;
		}
		return switch (action) {
			case CLAIM_SUBMITTED,
					DOCUMENT_UPLOADED,
					CLAIM_ASSIGNED,
					CLAIM_RELEASED,
					INFORMATION_REQUESTED,
					INFORMATION_PROVIDED,
					CLAIM_APPROVED,
					CLAIM_REJECTED,
					CLAIM_SETTLED,
					CLAIM_WITHDRAWN -> true;
			case CLAIM_REASSIGNED, USER_REGISTERED -> false;
		};
	}

	private TimelineActorResponse mapActor(AuditLog entry, CurrentUser viewer, Map<Long, User> usersById) {
		String role = entry.getActorRole() != null ? entry.getActorRole() : "SYSTEM";
		if (entry.getActorId() == null || "SYSTEM".equals(role)) {
			return new TimelineActorResponse(null, SYSTEM_ACTOR_NAME, role);
		}
		if (viewer.isClaimant() && isStaffRole(role)) {
			return new TimelineActorResponse(null, ClaimResponseMapper.MASKED_OFFICER_NAME, role);
		}
		User user = usersById.get(entry.getActorId());
		String name = user != null ? user.getName() : UNKNOWN_USER_NAME;
		return new TimelineActorResponse(entry.getActorId(), name, role);
	}

	private String buildSummary(
			AuditAction action,
			AuditLog entry,
			String claimCurrency,
			CurrentUser viewer,
			TimelineActorResponse actor,
			Map<Long, User> usersById
	) {
		if (action == null) {
			return entry.getAction();
		}
		Map<String, Object> details = entry.getDetails();
		if (viewer.isClaimant()) {
			return switch (action) {
				case CLAIM_SUBMITTED -> "Claim submitted";
				case DOCUMENT_UPLOADED -> formatDocumentUploadedSummary(details);
				case CLAIM_ASSIGNED -> "A claims officer started reviewing your claim";
				case CLAIM_RELEASED -> "Your claim is waiting for an officer";
				case INFORMATION_REQUESTED -> "Additional information requested";
				case INFORMATION_PROVIDED -> "Additional information provided";
				case CLAIM_APPROVED -> formatApprovedSummary(details, claimCurrency, false);
				case CLAIM_REJECTED -> "Claim rejected";
				case CLAIM_SETTLED -> formatSettledSummary(details, claimCurrency);
				case CLAIM_WITHDRAWN -> "Claim withdrawn";
				case CLAIM_REASSIGNED, USER_REGISTERED -> entry.getAction();
			};
		}

		boolean managerOverride = Boolean.TRUE.equals(details.get("override"));
		return switch (action) {
			case CLAIM_SUBMITTED -> "Claim submitted";
			case DOCUMENT_UPLOADED -> formatDocumentUploadedSummary(details);
			case CLAIM_ASSIGNED -> "Claim picked up by " + actor.name();
			case CLAIM_RELEASED -> "Claim released back to queue by " + actor.name();
			case CLAIM_REASSIGNED -> formatReassignedSummary(details, usersById);
			case INFORMATION_REQUESTED -> "Additional information requested";
			case INFORMATION_PROVIDED -> "Additional information provided";
			case CLAIM_APPROVED -> formatApprovedSummary(details, claimCurrency, managerOverride);
			case CLAIM_REJECTED -> managerOverride ? "Claim rejected (manager override)" : "Claim rejected";
			case CLAIM_SETTLED -> formatSettledSummary(details, claimCurrency);
			case CLAIM_WITHDRAWN -> "Claim withdrawn";
			case USER_REGISTERED -> "User registered";
		};
	}

	private Map<String, Object> filterDetailsForClaimant(AuditAction action, Map<String, Object> rawDetails) {
		if (action == null || rawDetails == null || rawDetails.isEmpty()) {
			return Map.of();
		}
		List<String> allowedKeys = switch (action) {
			case CLAIM_SUBMITTED -> List.of("toStatus", "claimType", "estimatedLoss");
			case DOCUMENT_UPLOADED -> List.of("documentId", "fileName");
			case CLAIM_ASSIGNED, CLAIM_RELEASED -> List.of("fromStatus", "toStatus");
			case INFORMATION_REQUESTED -> List.of("fromStatus", "toStatus", "requestId", "message");
			case INFORMATION_PROVIDED -> List.of("fromStatus", "toStatus", "requestId", "documentIds");
			case CLAIM_APPROVED -> List.of("fromStatus", "toStatus", "settlementAmount", "note");
			case CLAIM_REJECTED -> List.of("fromStatus", "toStatus", "reason");
			case CLAIM_SETTLED -> List.of("fromStatus", "toStatus", "settlementAmount", "currency", "note");
			case CLAIM_WITHDRAWN -> List.of("fromStatus", "toStatus", "reason");
			case CLAIM_REASSIGNED, USER_REGISTERED -> List.of();
		};
		Map<String, Object> filtered = new LinkedHashMap<>();
		for (String key : allowedKeys) {
			if (rawDetails.containsKey(key) && rawDetails.get(key) != null) {
				filtered.put(key, rawDetails.get(key));
			}
		}
		return Collections.unmodifiableMap(filtered);
	}

	private static String formatDocumentUploadedSummary(Map<String, Object> details) {
		String fileName = stringDetail(details, "fileName");
		return fileName != null ? "Document uploaded: " + fileName : "Document uploaded";
	}

	private static String formatReassignedSummary(Map<String, Object> details, Map<Long, User> usersById) {
		Long toOfficerId = longDetail(details, "toOfficerId");
		if (toOfficerId != null) {
			User target = usersById.get(toOfficerId);
			if (target != null) {
				return "Claim reassigned to " + target.getName();
			}
		}
		return "Claim reassigned";
	}

	private static String formatApprovedSummary(
			Map<String, Object> details,
			String claimCurrency,
			boolean managerOverride
	) {
		String amount = stringDetail(details, "settlementAmount");
		String base = amount != null
				? "Claim approved for " + formatAmountWithCurrency(amount, claimCurrency)
				: "Claim approved";
		return managerOverride ? base + " (manager override)" : base;
	}

	private static String formatSettledSummary(Map<String, Object> details, String claimCurrency) {
		String amount = stringDetail(details, "settlementAmount");
		String currency = stringDetail(details, "currency");
		String effectiveCurrency = currency != null ? currency : claimCurrency;
		return amount != null
				? "Claim settled for " + formatAmountWithCurrency(amount, effectiveCurrency)
				: "Claim settled";
	}

	private static String formatAmountWithCurrency(String amount, String currency) {
		if (currency != null && !currency.isBlank()) {
			return currency.trim() + " " + amount;
		}
		return amount;
	}

	private static Map<String, Object> copyUnmodifiable(Map<String, Object> rawDetails) {
		if (rawDetails == null || rawDetails.isEmpty()) {
			return Map.of();
		}
		return Collections.unmodifiableMap(new LinkedHashMap<>(rawDetails));
	}

	private static boolean isStaffRole(String role) {
		return UserRole.OFFICER.name().equals(role) || UserRole.MANAGER.name().equals(role);
	}

	private static AuditAction parseAction(String actionName) {
		if (actionName == null) {
			return null;
		}
		try {
			return AuditAction.valueOf(actionName);
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static String stringDetail(Map<String, Object> details, String key) {
		Object value = details != null ? details.get(key) : null;
		if (value == null) {
			return null;
		}
		String str = value.toString();
		return str.isBlank() ? null : str;
	}

	static Long longDetail(Map<String, Object> details, String key) {
		Object value = details != null ? details.get(key) : null;
		if (value instanceof Number number) {
			return number.longValue();
		}
		if (value instanceof String str) {
			try {
				return Long.parseLong(str.trim());
			} catch (NumberFormatException ignored) {
				return null;
			}
		}
		return null;
	}
}
