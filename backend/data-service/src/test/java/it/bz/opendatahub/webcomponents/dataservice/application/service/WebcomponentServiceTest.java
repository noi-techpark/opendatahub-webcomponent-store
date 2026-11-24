// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.CodingSandboxPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebcomponentServiceTest {
	private ReadWebcomponentPort readWebcomponentPort;
	private WebcomponentService service;

	@BeforeEach
	void setUp() {
		readWebcomponentPort = mock(ReadWebcomponentPort.class);
		service = new WebcomponentService(readWebcomponentPort, mock(ReadWorkspacePort.class), mock(ReadWebcomponentVersionPort.class), mock(CodingSandboxPort.class));
	}

	@Test
	void listVisibleDoesNotUseTheUnfilteredList() {
		var visible = new Webcomponent();
		when(readWebcomponentPort.listVisible()).thenReturn(List.of(visible));

		assertThat(service.listVisible()).containsExactly(visible);
		verify(readWebcomponentPort, never()).listAll();
	}

	@Test
	void getWebcomponentByIdReturnsHiddenWebcomponent() {
		var hidden = new Webcomponent();
		hidden.setUuid("h");
		hidden.setHidden(true);
		when(readWebcomponentPort.getWebcomponentById("h")).thenReturn(hidden);

		assertThat(service.getWebcomponentById("h").getHidden()).isTrue();
	}
}
