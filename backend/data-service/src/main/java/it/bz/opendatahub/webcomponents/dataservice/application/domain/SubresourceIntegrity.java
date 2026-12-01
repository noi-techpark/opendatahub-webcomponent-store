// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.domain;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/** The value of the HTML {@code integrity} attribute of a file: {@code sha384-} and the base64 of its SHA-384 digest. */
public final class SubresourceIntegrity {
	private static final String ALGORITHM = "SHA-384";
	private static final String PREFIX = "sha384-";

	private SubresourceIntegrity() {}

	public static String of(byte[] data) {
		try {
			return PREFIX + Base64.getEncoder().encodeToString(MessageDigest.getInstance(ALGORITHM).digest(data));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(ALGORITHM + " is required by the Java platform", e);
		}
	}
}
