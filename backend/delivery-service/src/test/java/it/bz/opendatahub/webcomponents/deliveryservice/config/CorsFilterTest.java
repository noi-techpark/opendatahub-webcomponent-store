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
	private static MockHttpServletRequest request(String method, String requestUri, String servletPath) {
		var request = new MockHttpServletRequest(method, requestUri);
		request.setServletPath(servletPath);
		return request;
	}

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
		var request = request("GET", "/dist/my-widget/abc12345/widget.js", "/dist/my-widget/abc12345/widget.js");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("*");
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isNull();
		verify(chain).doFilter(request, response);
	}

	@Test
	void distPreflightIsAnsweredWithoutReachingTheChain() throws Exception {
		var request = request("OPTIONS", "/dist/my-widget/latest/widget.js", "/dist/my-widget/latest/widget.js");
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
		var request = request("GET", "/cdn/dist/my-widget/widget.js", "/dist/my-widget/widget.js");
		request.setContextPath("/cdn");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("*");
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isNull();
	}

	@Test
	void otherRoutesKeepTheFrontendOriginWithCredentials() throws Exception {
		var request = request("GET", "/swagger-ui.html", "/swagger-ui.html");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo(FRONTEND);
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
		assertThat(response.getHeader("Access-Control-Allow-Methods")).contains("PUT", "DELETE");
		verify(chain).doFilter(request, response);
	}

	@Test
	void aPathThatOnlyStartsLikeDistIsNotOpen() throws Exception {
		var request = request("GET", "/distribution/x", "/distribution/x");
		var response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo(FRONTEND);
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
	}

	@Test
	void theCorsBranchFollowsTheDecodedPathTheRoutesMatchOn() throws Exception {
		var spellings = new String[][]{
			{"/dist;x=1/my-widget/widget.js", "/dist/my-widget/widget.js"},
			{"/%64ist/my-widget/widget.js", "/dist/my-widget/widget.js"},
			{"/dist/my-widget;jsessionid=1/widget.js", "/dist/my-widget/widget.js"},
		};

		for (var spelling : spellings) {
			var response = new MockHttpServletResponse();

			filter.doFilter(request("GET", spelling[0], spelling[1]), response, chain);

			assertThat(response.getHeader("Access-Control-Allow-Origin")).as(spelling[0]).isEqualTo("*");
			assertThat(response.getHeader("Access-Control-Allow-Credentials")).as(spelling[0]).isNull();
		}
	}

	@Test
	void aRawUriThatLooksLikeDistButRoutesElsewhereKeepsTheCredentialsBranch() throws Exception {
		var response = new MockHttpServletResponse();

		filter.doFilter(request("GET", "/dist/../admin", "/admin"), response, chain);

		assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo(FRONTEND);
		assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
	}
}
