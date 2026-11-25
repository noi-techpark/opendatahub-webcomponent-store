// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.service.impl;

import it.bz.opendatahub.webcomponents.deliveryservice.data.DistFile;
import it.bz.opendatahub.webcomponents.deliveryservice.exception.impl.NotFoundException;
import it.bz.opendatahub.webcomponents.deliveryservice.repository.WebcomponentRepository;
import it.bz.opendatahub.webcomponents.deliveryservice.repository.WorkspaceRepository;
import it.bz.opendatahub.webcomponents.deliveryservice.service.DistService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

@Service
public class DistServiceImpl implements DistService {
    private final WorkspaceRepository workspaceRepository;
    private final WebcomponentRepository webcomponentRepository;

    @Autowired
    public DistServiceImpl(final WorkspaceRepository workspaceRepository,
            final WebcomponentRepository webcomponentRepository) {
        this.workspaceRepository = workspaceRepository;
        this.webcomponentRepository = webcomponentRepository;
    }

    @Override
    public DistFile getDistFile(String webcomponentId, String file, String version) {
        checkSegment(webcomponentId);
        checkSegment(file);
        if (version != null) {
            checkSegment(version);
        }

        if (version == null) {
            version = webcomponentRepository.getLatestVersionOfWebcomponent(webcomponentId);
        }

        Path filePath = Paths.get(webcomponentId, version, "dist", file);

        byte[] data = workspaceRepository.readFile(filePath);

        String mimetype = detectMimetype(file);

        return DistFile.of(file, mimetype, data);
    }

    // path variables arrive decoded, so "%2e%2e" is ".." here
    private static void checkSegment(String segment) {
        if (segment.isEmpty() || segment.equals(".") || segment.equals("..")
                || segment.indexOf('/') >= 0 || segment.indexOf('\\') >= 0 || segment.indexOf('\0') >= 0) {
            throw new NotFoundException("requested file is unavailable");
        }
    }

    private String detectMimetype(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        // the platform's mime table disagrees on these (application/javascript, no charset), and nosniff makes a wrong type fatal
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) {
            return "text/javascript; charset=utf-8";
        }
        if (lower.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (lower.endsWith(".json") || lower.endsWith(".map")) {
            return "application/json; charset=utf-8";
        }
        if (lower.endsWith(".wasm")) {
            return "application/wasm";
        }
        if (lower.endsWith(".svg")) {
            return "image/svg+xml";
        }
        Path path = new File(filename).toPath();
        try {
            String result = Files.probeContentType(path);
            if (result == null) {
                String result2 = URLConnection.guessContentTypeFromName(filename);
                if (result2 == null) {
                    return "text/javascript";
                }

                return result2;
            }
            return result;
        } catch (IOException e) {
            return "text/plain";
        }
    }
}
