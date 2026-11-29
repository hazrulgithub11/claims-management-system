package com.claimsplatform.shared.config;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles({"test", "dev"})
@TestPropertySource(properties = {
		"app.seed.manager-email=",
		"app.seed.officer1-email=",
		"app.seed.officer2-email=",
		"app.seed.demo-data=false"
})
class OpenApiDevIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void devProfileExposesValidOpenApiSpecWithCoreEndpointsAndBearerScheme() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.openapi").value(startsWith("3.")))
				.andExpect(jsonPath("$.info.title").value("Claims Management Platform API"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
				.andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
				.andExpect(jsonPath("$.paths['/api/auth/register'].post").exists())
				.andExpect(jsonPath("$.paths['/api/claims'].get").exists())
				.andExpect(jsonPath("$.paths['/api/claims'].post").exists())
				.andExpect(jsonPath("$.paths['/api/claims/{id}'].get").exists())
				.andExpect(jsonPath("$.paths['/api/assignments/queue'].get").exists())
				.andExpect(jsonPath("$.paths['/api/claims/{id}/assign'].post").exists())
				.andExpect(jsonPath("$.paths['/api/claims/{claimId}/approve'].post").exists())
				.andExpect(jsonPath("$.paths['/api/claims/{claimId}/documents'].post").exists())
				.andExpect(jsonPath("$.paths['/api/management/dashboard'].get").exists())
				.andExpect(jsonPath("$.paths['/api/management/liability-exposure'].get").exists());
	}

	@Test
	void devProfileExposesSwaggerUi() throws Exception {
		mockMvc.perform(get("/swagger-ui.html"))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(get("/swagger-ui/index.html"))
				.andExpect(status().isOk());
	}
}
