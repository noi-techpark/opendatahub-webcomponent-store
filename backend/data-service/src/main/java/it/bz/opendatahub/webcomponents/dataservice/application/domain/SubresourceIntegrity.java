// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.domain;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/** The value of the HTML {@code integrity} attribute of a file: {@code sha384-} and the base64 of its SHA-384 digest. */
public final class SubresourceIntegrity {
	private static final String ALGORITHM = "SHA-384";
	private static final String PREFIX = "sha384-";
	private static final int BUFFER_SIZE = 64 * 1024;

	private SubresourceIntegrity() {}

	public static String of(byte[] data) {
		return encode(digest().digest(data));
	}

	/** Reads the stream to its end, but never more than {@code maxBytes}: a longer stream is refused, not truncated. */
	public static String of(InputStream data, long maxBytes) throws IOException {
		var digest = digest();
		var buffer = new byte[BUFFER_SIZE];
		long total = 0;

		for(int read = data.read(buffer); read >= 0; read = data.read(buffer)) {
			total += read;
			if(total > maxBytes) {
				throw new TooLargeException(maxBytes);
			}
			digest.update(buffer, 0, read);
		}

		return encode(digest.digest());
	}

	private static MessageDigest digest() {
		try {
			return MessageDigest.getInstance(ALGORITHM);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(ALGORITHM + " is required by the Java platform", e);
		}
	}

	private static String encode(byte[] digest) {
		return PREFIX + Base64.getEncoder().encodeToString(digest);
	}

	public static final class TooLargeException extends IOException {
		public TooLargeException(long maxBytes) {
			super("more than " + maxBytes + " bytes");
		}
	}
}
