// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.common.data.struct;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public class Dist {
    private String basePath;

	private List<String> files = new ArrayList<>();
	private List<DistSource> scripts = new ArrayList<>();

	/** Subresource integrity (sha384-...) by file name, computed by the store when the files are published. */
	private Map<String, String> integrity = new LinkedHashMap<>();

    public static Dist of(String basePath, List<String> files, List<DistSource> scripts) {
        return of(basePath, files, scripts, Map.of());
    }

    public static Dist of(String basePath, List<String> files, List<DistSource> scripts, Map<String, String> integrity) {
        Dist newDist = new Dist();

        newDist.setBasePath(basePath);
		newDist.setFiles(new ArrayList<>(files));
		newDist.setScripts(new ArrayList<>(scripts));
		newDist.setIntegrity(integrity == null ? new LinkedHashMap<>() : new LinkedHashMap<>(integrity));

        return newDist;
    }
}
