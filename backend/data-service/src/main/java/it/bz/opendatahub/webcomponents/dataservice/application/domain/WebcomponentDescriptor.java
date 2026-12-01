// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.domain;

import it.bz.opendatahub.webcomponents.common.data.struct.Author;
import it.bz.opendatahub.webcomponents.common.data.struct.Configuration;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;
import java.util.List;

/** What a host page needs to load one version of a webcomponent: its element, scripts with integrity and options. */
@Getter
@Setter
public class WebcomponentDescriptor {
	private String uuid;

	private String shortName;

	private String title;

	private Boolean hidden;

	private List<Author> authors;

	private String versionTag;

	private Date releaseTimestamp;

	private Integer distSizeTotalKb;

	private String tagName;

	private List<Script> scripts;

	private List<Configuration.Options> options;

	/** Every script has its integrity, so a host can pin this version's files. */
	public boolean hasCompleteIntegrity() {
		return scripts != null && scripts.stream().allMatch(script -> script.getIntegrity() != null);
	}

	@Getter
	@Setter
	public static class Script {
		private String file;

		private String url;

		/** {@code sha384-...}, null if the file is missing in the store, not a regular file, too large or invalidly named. */
		private String integrity;

		/** The attributes the store adds to the script tag, verbatim (for example {@code type="module"}), or null. */
		private String parameter;
	}
}
