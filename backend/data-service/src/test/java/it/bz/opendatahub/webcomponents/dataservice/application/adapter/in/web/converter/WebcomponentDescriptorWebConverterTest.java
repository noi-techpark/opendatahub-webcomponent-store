// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter;

import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentDescriptor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WebcomponentDescriptorWebConverterTest {
	@Test
	void convertsTheFlatFieldsAndEveryScript() {
		var script = new WebcomponentDescriptor.Script();
		script.setFile("widget.js");
		script.setUrl("https://cdn.example.org/dist/u/1/widget.js");
		script.setIntegrity("sha384-x");
		script.setParameter("type=\"module\"");
		var descriptor = new WebcomponentDescriptor();
		descriptor.setUuid("u");
		descriptor.setVersionTag("1");
		descriptor.setTagName("my-widget");
		descriptor.setScripts(List.of(script));

		var rest = new WebcomponentDescriptorWebConverter().convert(descriptor);

		assertThat(rest.getUuid()).isEqualTo("u");
		assertThat(rest.getVersionTag()).isEqualTo("1");
		assertThat(rest.getTagName()).isEqualTo("my-widget");
		assertThat(rest.getScripts()).singleElement().satisfies(converted -> {
			assertThat(converted.getFile()).isEqualTo("widget.js");
			assertThat(converted.getUrl()).isEqualTo("https://cdn.example.org/dist/u/1/widget.js");
			assertThat(converted.getIntegrity()).isEqualTo("sha384-x");
			assertThat(converted.getParameter()).isEqualTo("type=\"module\"");
		});
	}
}
