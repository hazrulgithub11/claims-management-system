package com.claimsplatform.auth.api;

import com.claimsplatform.auth.api.dto.LoginRequest;
import com.claimsplatform.auth.api.dto.LoginResponse;
import com.claimsplatform.auth.api.dto.RegisterRequest;
import com.claimsplatform.auth.api.dto.UserResponse;
import com.claimsplatform.auth.application.AuthService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private static final URI ME_LOCATION = URI.create("/api/auth/me");

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
		UserResponse created = authService.register(request);
		return ResponseEntity.created(ME_LOCATION).body(created);
	}

	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
		return ResponseEntity.ok(authService.login(request));
	}

	@GetMapping("/me")
	public ResponseEntity<UserResponse> me() {
		return ResponseEntity.ok(authService.me());
	}
}
