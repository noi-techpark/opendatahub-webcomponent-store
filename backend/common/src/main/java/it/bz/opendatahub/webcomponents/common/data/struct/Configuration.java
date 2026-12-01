// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.common.data.struct;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public class Configuration {

    private String tagName;

    private List<Options> options = new ArrayList<>();

    @JsonIgnoreProperties(ignoreUnknown = true)
    @Getter
    @Setter
    public static class Options {
        private String key;

		private String type;

		private Boolean required;

		private String label;

        private Object options;
    }
}
