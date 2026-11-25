// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.exception.impl;

import it.bz.opendatahub.webcomponents.dataservice.exception.CoreException;
import lombok.Getter;
import org.springframework.http.HttpStatus;

public class BadRequestException extends CoreException {
	private static final long serialVersionUID = 4175283947251863021L;

	@Getter
    private final HttpStatus httpStatus = HttpStatus.BAD_REQUEST; // don't make static: breaks inherited abstract getter

    public BadRequestException(String message) {
        super(message);
    }

    public BadRequestException(String message, Throwable cause) {
        super(message, cause);
    }

    public BadRequestException(Throwable cause) {
        super(cause);
    }
}
