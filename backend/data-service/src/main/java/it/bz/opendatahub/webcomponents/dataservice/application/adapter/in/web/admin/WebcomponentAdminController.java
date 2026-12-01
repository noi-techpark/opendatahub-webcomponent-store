// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.admin;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import it.bz.opendatahub.webcomponents.common.stereotype.WebAdapter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentEntryWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.rest.WebcomponentEntryRest;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.rest.WebcomponentRest;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.DeleteWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ListWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RecalculateAllDistSizesUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RecalculateAllIntegritiesUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RefetchAllLighthouseMetricsUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ReplaceWebcomponentLogoUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentHiddenUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentUseCase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@WebAdapter
@RestController
@RequestMapping("/admin/webcomponent")
public class WebcomponentAdminController {
	private final UpdateWebcomponentUseCase updateWebcomponentUseCase;
	private final DeleteWebcomponentUseCase deleteWebcomponentUseCase;
	private final CreateWebcomponentUseCase createWebcomponentUseCase;
	private final WebcomponentWebConverter webcomponentWebConverter;
	private final RecalculateAllDistSizesUseCase recalculateAllDistSizesUseCase;
	private final RecalculateAllIntegritiesUseCase recalculateAllIntegritiesUseCase;
	private final ReplaceWebcomponentLogoUseCase replaceWebcomponentLogoUseCase;
	private final RefetchAllLighthouseMetricsUseCase refetchAllLighthouseMetricsUseCase;
	private final UpdateWebcomponentHiddenUseCase updateWebcomponentHiddenUseCase;
	private final ListWebcomponentUseCase listWebcomponentUseCase;
	private final WebcomponentEntryWebConverter webcomponentEntryWebConverter;

	public WebcomponentAdminController(UpdateWebcomponentUseCase updateWebcomponentUseCase, DeleteWebcomponentUseCase deleteWebcomponentUseCase, CreateWebcomponentUseCase createWebcomponentUseCase, WebcomponentWebConverter webcomponentWebConverter, RecalculateAllDistSizesUseCase recalculateAllDistSizesUseCase, ReplaceWebcomponentLogoUseCase replaceWebcomponentLogoUseCase, RefetchAllLighthouseMetricsUseCase refetchAllLighthouseMetricsUseCase, UpdateWebcomponentHiddenUseCase updateWebcomponentHiddenUseCase, ListWebcomponentUseCase listWebcomponentUseCase, WebcomponentEntryWebConverter webcomponentEntryWebConverter, RecalculateAllIntegritiesUseCase recalculateAllIntegritiesUseCase) {
		this.updateWebcomponentUseCase = updateWebcomponentUseCase;
		this.deleteWebcomponentUseCase = deleteWebcomponentUseCase;
		this.createWebcomponentUseCase = createWebcomponentUseCase;
		this.webcomponentWebConverter = webcomponentWebConverter;
		this.recalculateAllDistSizesUseCase = recalculateAllDistSizesUseCase;
		this.recalculateAllIntegritiesUseCase = recalculateAllIntegritiesUseCase;
		this.replaceWebcomponentLogoUseCase = replaceWebcomponentLogoUseCase;
		this.refetchAllLighthouseMetricsUseCase = refetchAllLighthouseMetricsUseCase;
		this.updateWebcomponentHiddenUseCase = updateWebcomponentHiddenUseCase;
		this.listWebcomponentUseCase = listWebcomponentUseCase;
		this.webcomponentEntryWebConverter = webcomponentEntryWebConverter;
	}

	@GetMapping
	public Page<WebcomponentEntryRest> listPagedAndFiltered(
			@RequestParam(name = "tags", required = false) String[] tags,
			@RequestParam(name = "searchTerm", required = false, defaultValue = "") String searchTerm,
			@RequestParam(name = "pageNumber", required = false, defaultValue = "0") Integer pageNumber,
			@RequestParam(name = "pageSize", required = false, defaultValue = "20") Integer pageSize) {
		List<String> tagList = tags == null ? Collections.emptyList() : Arrays.asList(tags);

		var filter = new ListWebcomponentUseCase.WebcomponentFilter();
		filter.setSearchTerm(searchTerm);
		filter.setTags(tagList);
		filter.setIncludeHidden(true);

		var resultPage = listWebcomponentUseCase.listPagedAndFiltered(PageRequest.of(pageNumber, pageSize), filter);
		return webcomponentEntryWebConverter.convert(resultPage);
	}

	@PostMapping
	public WebcomponentRest createWebcomponent(@RequestBody @Valid CreateWebcomponentUseCase.WebcomponentCreateRequest request) {
		var result = createWebcomponentUseCase.createWebcomponent(request);

		return webcomponentWebConverter.convert(result);
	}

	@PatchMapping("/recalculate-size")
	public void recalculateAllDistSizes() {
		recalculateAllDistSizesUseCase.recalculateAllDistSizes();
	}

	@PatchMapping("/recalculate-integrity")
	public void recalculateAllIntegrities() {
		recalculateAllIntegritiesUseCase.recalculateAllIntegrities();
	}

	@PatchMapping("/refetch-lighthouse")
	public void refetchAllLighthouseMetrics() {
		refetchAllLighthouseMetricsUseCase.refetchAllLighthouseMetrics();
	}

	@PutMapping("/{uuid}")
	public WebcomponentRest updateWebcomponent(@PathVariable String uuid, @RequestBody @Valid UpdateWebcomponentUseCase.WebcomponentUpdateRequest request) {
		var result = updateWebcomponentUseCase.updateWebcomponent(uuid, request);

		return webcomponentWebConverter.convert(result);
	}

	@PatchMapping("/{uuid}/logo")
	public WebcomponentRest updateWebcomponent(@PathVariable String uuid, @RequestBody @Valid ReplaceWebcomponentLogoUseCase.WebcomponentLogoReplaceRequest request) {
		var result = replaceWebcomponentLogoUseCase.replaceLogo(uuid, request);

		return webcomponentWebConverter.convert(result);
	}

	@PatchMapping("/{uuid}/hidden")
	public WebcomponentRest updateHidden(@PathVariable String uuid, @RequestBody @Valid UpdateWebcomponentHiddenUseCase.WebcomponentHiddenUpdateRequest request) {
		var result = updateWebcomponentHiddenUseCase.updateHidden(uuid, request);
		return webcomponentWebConverter.convert(result);
	}

	@DeleteMapping("/{uuid}")
	public void deleteWebcomponent(@PathVariable String uuid) {
		deleteWebcomponentUseCase.deleteWebcomponentById(uuid);
	}
}
