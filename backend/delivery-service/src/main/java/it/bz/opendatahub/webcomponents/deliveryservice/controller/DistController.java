// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.controller;

import it.bz.opendatahub.webcomponents.deliveryservice.data.DistFile;
import it.bz.opendatahub.webcomponents.deliveryservice.service.DistService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dist")
public class DistController {
    // a published version never changes its bytes, see the data-service
    static final String CACHE_IMMUTABLE = "public, max-age=31536000, immutable";
    // "latest" and unversioned paths move with every release
    static final String CACHE_LATEST = "public, max-age=300, must-revalidate";

    private static final String LATEST = "latest";

    private final DistService distService;

    @Autowired
    public DistController(final DistService distService) {
        this.distService = distService;
    }

    @GetMapping(value = {"/{webcomponentId}/{file}", "/{webcomponentId}/latest/{file}"})
    public ResponseEntity<byte[]> getDistLatest(@PathVariable String webcomponentId,
                                                @PathVariable String file) {

        DistFile distFile = getDist(webcomponentId, file, null);

        HttpHeaders responseHeaders = createResponseHeaders(distFile, CACHE_LATEST);

        return new ResponseEntity<>(distFile.getPayload(), responseHeaders, HttpStatus.OK);
    }

    @GetMapping(value = "/{webcomponentId}/{version}/{file}")
    public ResponseEntity<byte[]> getDistVersioned(@PathVariable String webcomponentId,
                                                   @PathVariable String version,
                                                   @PathVariable String file) {

        // the route for "latest" can be bypassed by an encoded spelling, which must not get the immutable lifetime
        if (LATEST.equalsIgnoreCase(version)) {
            return getDistLatest(webcomponentId, file);
        }

        DistFile distFile = getDist(webcomponentId, file, version);

        HttpHeaders responseHeaders = createResponseHeaders(distFile, CACHE_IMMUTABLE);

        return new ResponseEntity<>(distFile.getPayload(), responseHeaders, HttpStatus.OK);
    }

    private DistFile getDist(String webcomponentId,
                             String file,
                             String version) {

        return distService.getDistFile(webcomponentId, file, version);
    }

    private HttpHeaders createResponseHeaders(DistFile distFile, String cacheControl) {
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.setContentType(MediaType.parseMediaType(distFile.getMimetype()));
        responseHeaders.setCacheControl(cacheControl);
        responseHeaders.setETag(distFile.getEtag());
        responseHeaders.set("X-Content-Type-Options", "nosniff");
        responseHeaders.set("Cross-Origin-Resource-Policy", "cross-origin");

        return responseHeaders;
    }
}
