// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentLogoUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ListWebcomponentUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LogoThumbnailServiceTest {
	private GetWebcomponentLogoUseCase getWebcomponentLogoUseCase;
	private ListWebcomponentUseCase listWebcomponentUseCase;
	private LogoThumbnailService service;

	@BeforeEach
	void setUp() throws IOException {
		getWebcomponentLogoUseCase = mock(GetWebcomponentLogoUseCase.class);
		listWebcomponentUseCase = mock(ListWebcomponentUseCase.class);
		service = new LogoThumbnailService(getWebcomponentLogoUseCase, listWebcomponentUseCase, 20, 20);

		var png = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB), "png", png);
		when(getWebcomponentLogoUseCase.getLogoImage("visible")).thenReturn(png.toByteArray());
		when(getWebcomponentLogoUseCase.getLogoImage("hidden")).thenReturn(png.toByteArray());
	}

	@Test
	void warmUpRendersListedWebcomponentsOnly() {
		var visible = new Webcomponent();
		visible.setUuid("visible");
		when(listWebcomponentUseCase.listVisible()).thenReturn(List.of(visible));

		service.warmUpOnStartup();

		verify(getWebcomponentLogoUseCase, timeout(5000)).getLogoImage("visible");
		verify(getWebcomponentLogoUseCase, never()).getLogoImage("hidden");
		service.shutdown();
	}

	@Test
	void thumbnailOfHiddenWebcomponentIsStillServedByUrl() throws IOException {
		assertThat(service.getThumbnail("hidden")).isNotEmpty();
	}
}
