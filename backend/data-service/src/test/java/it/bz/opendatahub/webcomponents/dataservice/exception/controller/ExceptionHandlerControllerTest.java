// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.exception.controller;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class ExceptionHandlerControllerTest {
	@Test
	void aDuplicateKeyIsAConflictNotAServerError() {
		var response = new ExceptionHandlerController().handleDataIntegrityViolationException(
			new DataIntegrityViolationException("duplicate key", new RuntimeException("ERROR: duplicate key value violates unique constraint \"webcomponent_version_pk\""))
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
		assertThat(response.getBody().getErrorCode()).isEqualTo(409);
		assertThat(response.getBody().getMessage()).contains("immutable");
	}

	@Test
	void anyOtherIntegrityViolationGetsAGenericMessage() {
		var response = new ExceptionHandlerController().handleDataIntegrityViolationException(
			new DataIntegrityViolationException("null value in column \"title\" violates not-null constraint")
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
		assertThat(response.getBody().getMessage()).doesNotContain("immutable").contains("conflicts with the stored data");
	}
}
