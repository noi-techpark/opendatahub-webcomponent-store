// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.repository.impl;

import it.bz.opendatahub.webcomponents.common.data.model.WebcomponentModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebcomponentSearchRepositoryImplTest {
	private static final String HIDDEN_CLAUSE = "w.hidden=false";
	private static final String REPOSITORY_URL_CLAUSE = "LOWER(w.repository_url) LIKE :searchTerm";

	private NamedParameterJdbcTemplate jdbcTemplate;
	private WebcomponentSearchRepositoryImpl repository;

	private final ArgumentCaptor<String> listQuery = ArgumentCaptor.forClass(String.class);
	private final ArgumentCaptor<String> countQuery = ArgumentCaptor.forClass(String.class);

	@BeforeEach
	void setUp() {
		jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
		repository = new WebcomponentSearchRepositoryImpl(jdbcTemplate);

		when(jdbcTemplate.query(anyQuery(), any(SqlParameterSource.class), anyRowMapper())).thenReturn(List.of());
		when(jdbcTemplate.queryForObject(anyQuery(), any(SqlParameterSource.class), eq(Integer.class))).thenReturn(0);
	}

	private static String anyQuery() {
		return ArgumentMatchers.anyString();
	}

	private static RowMapper<WebcomponentModel> anyRowMapper() {
		return ArgumentMatchers.<RowMapper<WebcomponentModel>>any();
	}

	private void search(List<String> tags, boolean includeHidden, boolean latest) {
		var pageable = latest ? PageRequest.of(0, 20, Sort.by("latest")) : PageRequest.of(0, 20);

		repository.findBySearchTermAndTags("", tags, includeHidden, pageable);

		verify(jdbcTemplate).query(listQuery.capture(), any(SqlParameterSource.class), anyRowMapper());
		verify(jdbcTemplate).queryForObject(countQuery.capture(), any(SqlParameterSource.class), eq(Integer.class));
	}

	@Test
	void hiddenAreExcludedFromListAndCount() {
		search(List.of(), false, false);

		assertThat(listQuery.getValue()).contains(HIDDEN_CLAUSE);
		assertThat(countQuery.getValue()).contains(HIDDEN_CLAUSE);
	}

	@Test
	void hiddenAreExcludedFromListAndCountWhenFilteringByTags() {
		search(List.of("map"), false, false);

		assertThat(listQuery.getValue()).contains(HIDDEN_CLAUSE).contains("w.search_tags");
		assertThat(countQuery.getValue()).contains(HIDDEN_CLAUSE).contains("w.search_tags");
	}

	@Test
	void hiddenAreExcludedWhenSortedByLatest() {
		search(List.of(), false, true);

		assertThat(listQuery.getValue()).contains(HIDDEN_CLAUSE);
		assertThat(countQuery.getValue()).contains(HIDDEN_CLAUSE);
	}

	@Test
	void hiddenClauseComesBeforeOrderAndLimit() {
		search(List.of("map"), false, false);

		var query = listQuery.getValue();
		assertThat(query.indexOf(HIDDEN_CLAUSE)).isLessThan(query.indexOf("ORDER by"));
		assertThat(query.indexOf(HIDDEN_CLAUSE)).isLessThan(query.indexOf("LIMIT"));
	}

	@Test
	void hiddenAreIncludedWhenRequested() {
		search(List.of("map"), true, false);

		assertThat(listQuery.getValue()).doesNotContain("hidden");
		assertThat(countQuery.getValue()).doesNotContain("hidden");
	}

	@Test
	void countMatchesTheRepositoryUrlLikeTheList() {
		search(List.of(), true, false);

		assertThat(listQuery.getValue()).contains(REPOSITORY_URL_CLAUSE);
		assertThat(countQuery.getValue()).contains(REPOSITORY_URL_CLAUSE);
	}

	@Test
	void countMatchesTheRepositoryUrlWhenFilteringByTags() {
		search(List.of("map"), true, false);

		assertThat(countQuery.getValue()).contains(REPOSITORY_URL_CLAUSE);
	}

	@Test
	void deletedAreAlwaysExcluded() {
		search(List.of(), true, false);

		assertThat(listQuery.getValue()).contains("w.deleted=false");
		assertThat(countQuery.getValue()).contains("w.deleted=false");
	}
}
