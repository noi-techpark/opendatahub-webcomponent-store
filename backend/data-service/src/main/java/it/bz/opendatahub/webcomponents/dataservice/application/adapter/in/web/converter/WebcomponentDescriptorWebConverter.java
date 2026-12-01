// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter;

import it.bz.opendatahub.webcomponents.common.converter.BeanConverter;
import it.bz.opendatahub.webcomponents.common.converter.ConverterUtils;
import it.bz.opendatahub.webcomponents.common.stereotype.Converter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.rest.WebcomponentDescriptorRest;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentDescriptor;

@Converter
public class WebcomponentDescriptorWebConverter extends BeanConverter<WebcomponentDescriptor, WebcomponentDescriptorRest> {
	@Override
	public WebcomponentDescriptorRest convert(WebcomponentDescriptor descriptor) {
		var rest = super.convert(descriptor);

		rest.setScripts(descriptor.getScripts().stream().map(WebcomponentDescriptorWebConverter::convert).toList());

		return rest;
	}

	private static WebcomponentDescriptorRest.ScriptRest convert(WebcomponentDescriptor.Script script) {
		var rest = new WebcomponentDescriptorRest.ScriptRest();

		ConverterUtils.copyProperties(script, rest);

		return rest;
	}
}
