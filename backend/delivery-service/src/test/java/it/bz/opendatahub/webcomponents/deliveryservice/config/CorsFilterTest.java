// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class CorsFilterTest {
	private static final String FRONTEND = "https://webcomponents.opendatahub.com";

	private CorsFilter filter;
	private FilterChain chain;

	@BeforeEach
	void setUp() {
		filter = new CorsFilter(FRONTEND);
		chain = mock(FilterChain.class);
	}

	@Test
	void distIsOpenToAnyOriginWithoutCredentials() throws Exception {
		var request = new MockHttpServletRequest("GET", "/dist/my-widget/abc12345/widget.js");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("*");
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isNull();
		verify(chain).doFilter(request, response);
	}

	@Test
	void distPreflightIsAnsweredWithoutReachingTheChain() throws Exception {
		var request = new MockHttpServletRequest("OPTIONS", "/dist/my-widget/latest/widget.js");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("*");
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isNull();
		assertThat(response.getHeader("Access-Control-Allow-Methods")).isEqualTo("GET, HEAD, OPTIONS");
		verify(chain, never()).doFilter(request, response);
	}

	@Test
	void distBehindAContextPathIsStillOpen() throws Exception {
		var request = new MockHttpServletRequest("GET", "/cdn/dist/my-widget/widget.js");
		request.setContextPath("/cdn");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("*");
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isNull();
	}

	@Test
	void otherRoutesKeepTheFrontendOriginWithCredentials() throws Exception {
		var request = new MockHttpServletRequest("GET", "/swagger-ui.html");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo(FRONTEND);
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
		assertThat(response.getHeader("Access-Control-Allow-Methods")).contains("PUT", "DELETE");
		verify(chain).doFilter(request, response);
	}

	@Test
	void aPathThatOnlyStartsLikeDistIsNotOpen() throws Exception {
		var request = new MockHttpServletRequest("GET", "/distribution/x");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo(FRONTEND);
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
	}
}
