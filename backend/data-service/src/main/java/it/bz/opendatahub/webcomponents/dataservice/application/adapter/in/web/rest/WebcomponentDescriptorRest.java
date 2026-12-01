// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.rest;

import it.bz.opendatahub.webcomponents.common.data.struct.Author;
import it.bz.opendatahub.webcomponents.common.data.struct.Configuration;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;
import java.util.List;

@Getter
@Setter
public class WebcomponentDescriptorRest {
	private String uuid;

	private String shortName;

	private String title;

	private Boolean hidden;

	private List<Author> authors;

	private String versionTag;

	private Date releaseTimestamp;

	private Integer distSizeTotalKb;

	private String tagName;

	private List<ScriptRest> scripts;

	private List<Configuration.Options> options;

	@Getter
	@Setter
	public static class ScriptRest {
		private String file;

		private String url;

		private String integrity;

		private String parameter;
	}
}
