// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorsFilter implements Filter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CorsFilter.class);
    private static final String OPTIONS = "OPTIONS";

    private static final String DIST_PREFIX = "/dist/";

    private final String allowedFrontendUrl;

    public CorsFilter(@Value("${frontend.url-allowed}") String allowedFrontendUrl) {
        this.allowedFrontendUrl = allowedFrontendUrl;
    }

    @Override
    public void init(FilterConfig filterConfig) {

    }

    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {

        HttpServletResponse response = (HttpServletResponse) servletResponse;
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        if (isDistRequest(request)) {
            // public files: any page may load them as module scripts with crossorigin=anonymous, which sends no credentials
            response.setHeader("Access-Control-Allow-Origin", "*");
            response.setHeader("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS");
            response.setHeader("Access-Control-Allow-Headers", "Origin, Accept, Content-Type, If-None-Match, Range");
            response.setHeader("Access-Control-Max-Age", "86400");
        } else {
            response.setHeader("Access-Control-Allow-Origin", allowedFrontendUrl);
            response.setHeader("Access-Control-Allow-Credentials", "true");
            response.setHeader("Access-Control-Allow-Methods", "GET, PUT, POST, DELETE, HEAD, OPTIONS");
            response.setHeader("Access-Control-Allow-Headers", "Origin, Accept, X-Requested-With, Content-Type, Access-Control-Request-Method, Access-Control-Request-Headers, Authorization");
        }

        LOGGER.trace("Request-Method: {}", request.getMethod());


        /*
         * The browser (following CORS specs) adds an extra step to the request:
         * It first sends a particular request with method "OPTIONS" to the URL, if the server respond approving the actual request, then the real request will start.
         * Without the check:
         * spring returns 401 (unauthorized) to the OPTIONS request because Authorization is not present in the request,
         * consequently the real request will never start
         */
        if (request.getMethod().equals(OPTIONS)) {
            response.setStatus(HttpServletResponse.SC_OK);
            return;
        }
        // Forward real request
        filterChain.doFilter(servletRequest, servletResponse);
    }

    private static boolean isDistRequest(HttpServletRequest request) {
        // the container's decoded path without parameters, the one the routes are matched on
        String path = request.getServletPath() + (request.getPathInfo() == null ? "" : request.getPathInfo());
        return path.startsWith(DIST_PREFIX);
    }

    @Override
    public void destroy() {

    }
}
