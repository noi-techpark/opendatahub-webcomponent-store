// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.common.data.struct;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The jsonb columns are read with a plain ObjectMapper, as AbstractUserType does. Builds of different
 * branches share one database, so a key that a newer build wrote must not break an older one's reads.
 */
class StoredStructTest {
	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void aDistWithAKeyFromANewerBuildIsRead() throws Exception {
		var dist = objectMapper.readValue("{\"basePath\":\"dist\",\"files\":[\"a.js\"],\"scripts\":[{\"file\":\"a.js\",\"parameter\":null,\"future\":1}],\"future\":{\"x\":1}}", Dist.class);

		assertThat(dist.getFiles()).containsExactly("a.js");
		assertThat(dist.getScripts()).extracting(DistSource::getFile).containsExactly("a.js");
	}

	@Test
	void aConfigurationWithAKeyFromANewerBuildIsRead() throws Exception {
		var configuration = objectMapper.readValue("{\"tagName\":\"x-widget\",\"future\":true,\"options\":[{\"key\":\"zoom\",\"type\":\"number\",\"future\":[]}]}", Configuration.class);

		assertThat(configuration.getTagName()).isEqualTo("x-widget");
		assertThat(configuration.getOptions()).extracting(Configuration.Options::getKey).containsExactly("zoom");
	}

	@Test
	void anAuthorWithAKeyFromANewerBuildIsRead() throws Exception {
		var author = objectMapper.readValue("{\"name\":\"NOI\",\"future\":\"x\"}", Author.class);

		assertThat(author.getName()).isEqualTo("NOI");
	}
}
