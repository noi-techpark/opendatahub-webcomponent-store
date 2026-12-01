// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.domain;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class SubresourceIntegrityTest {
	@Test
	void isTheSha384PrefixedBase64OfTheBytes() {
		assertThat(SubresourceIntegrity.of("abc".getBytes(StandardCharsets.UTF_8)))
			.isEqualTo("sha384-ywB1P0WjXou1oD1pmsZQBycsMqsO3tFjGotgWkP/W+2AhgcroefMI1i67KE0yCWn");
	}

	@Test
	void ofNoBytesIsTheDigestOfTheEmptyInput() {
		assertThat(SubresourceIntegrity.of(new byte[0]))
			.isEqualTo("sha384-OLBgp1GsljhM2TJ+sbHjaiH9txEUvgdDTAzHv2P24donTt6/529l+9Ua0vFImLlb");
	}

	@Test
	void aChangedByteChangesTheValue() {
		assertThat(SubresourceIntegrity.of(new byte[]{1, 2, 3})).isNotEqualTo(SubresourceIntegrity.of(new byte[]{1, 2, 4}));
	}

	@Test
	void aStreamGivesTheValueOfItsBytes() throws IOException {
		var bytes = new byte[200_000];
		new Random(1).nextBytes(bytes);

		assertThat(SubresourceIntegrity.of(new ByteArrayInputStream(bytes), bytes.length)).isEqualTo(SubresourceIntegrity.of(bytes));
	}

	@Test
	void aStreamLongerThanTheLimitIsRefused() {
		assertThatExceptionOfType(SubresourceIntegrity.TooLargeException.class).isThrownBy(
			() -> SubresourceIntegrity.of(new ByteArrayInputStream(new byte[101]), 100)
		);
	}

	@Test
	void anEndlessStreamStopsAtTheLimit() {
		var endless = new InputStream() {
			@Override
			public int read() {
				return 0;
			}

			@Override
			public int read(byte[] buffer, int offset, int length) {
				return length;
			}
		};

		assertThatExceptionOfType(SubresourceIntegrity.TooLargeException.class).isThrownBy(
			() -> SubresourceIntegrity.of(endless, 1_000_000)
		);
	}
}
