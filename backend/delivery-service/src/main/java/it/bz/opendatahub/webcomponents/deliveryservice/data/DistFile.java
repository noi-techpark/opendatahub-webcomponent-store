// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.data;

import lombok.Getter;
import lombok.Setter;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Getter
@Setter
public class DistFile {
    public static DistFile of(String file,
                              String mimetype,
                              byte[] data) {

        DistFile result = new DistFile();
        result.setName(file);
        result.setMimetype(mimetype);
        result.setPayload(data);
        result.setEtag(weakEtag(data));

        return result;
    }

    // weak on purpose: Tomcat skips compression for responses with a strong ETag
    private static String weakEtag(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            return "W/\"" + HexFormat.of().formatHex(digest, 0, 16) + "\"";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String name;

    private String mimetype;

    private byte[] payload;

    private String etag;
}
