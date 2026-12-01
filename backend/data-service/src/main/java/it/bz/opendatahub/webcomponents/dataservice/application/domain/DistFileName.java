// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.domain;

import java.util.Arrays;

/**
 * The name of a dist file, a path relative to the dist directory of its version. A valid name stays below
 * that directory; stored names are checked again before a file is read, rows written before the check existed
 * may hold anything.
 */
public final class DistFileName {
	private DistFileName() {}

	public static boolean isValid(String fileName) {
		return fileName != null
			&& !fileName.isEmpty()
			&& !fileName.startsWith("/")
			&& !fileName.contains("\\")
			&& fileName.indexOf('\0') < 0
			&& Arrays.stream(fileName.split("/", -1)).noneMatch(segment -> segment.isEmpty() || segment.equals(".") || segment.equals(".."));
	}
}
