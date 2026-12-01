// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.common.data.struct;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DistTest {
	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void aDistStoredBeforeIntegrityExistedHasNone() throws Exception {
		var dist = objectMapper.readValue("{\"basePath\":\"dist\",\"files\":[\"a.js\"],\"scripts\":[]}", Dist.class);

		assertThat(dist.getFiles()).containsExactly("a.js");
		assertThat(dist.getIntegrity()).isEmpty();
	}

	@Test
	void integrityIsPartOfTheStoredJson() throws Exception {
		var dist = Dist.of("dist", List.of("a.js"), List.of(), Map.of("a.js", "sha384-x"));

		var read = objectMapper.readValue(objectMapper.writeValueAsString(dist), Dist.class);

		assertThat(read.getIntegrity()).containsExactly(Map.entry("a.js", "sha384-x"));
	}

	@Test
	void ofCopiesTheIntegrityAndToleratesNone() {
		var integrity = new java.util.HashMap<>(Map.of("a.js", "sha384-x"));
		var dist = Dist.of("dist", List.of("a.js"), List.of(), integrity);
		integrity.clear();

		assertThat(dist.getIntegrity()).containsKey("a.js");
		assertThat(Dist.of("dist", List.of(), List.of()).getIntegrity()).isEmpty();
		assertThat(Dist.of("dist", List.of(), List.of(), null).getIntegrity()).isEmpty();
	}
}
