/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.appcenter.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.web.security.codec.CodecInitializer;

import io.meeds.appcenter.constant.ApplicationType;
import io.meeds.appcenter.model.ApplicationCopy;
import io.meeds.appcenter.model.ApplicationListCopy;

/**
 * Signs what a copy of a Shortcuts portlet window carries that its first
 * render acts on with no user: the user who made the copy, and, for each
 * carried application, its type, the portlet instance it opens and the
 * categories it is listed in. The key is derived from the platform's codec
 * key ({@link CodecInitializer}), which every node of a cluster holds and a
 * restart keeps, so that a signature made by one node is verified by another.
 * Nothing is signed, and nothing verifies, when the codec is unavailable.
 */
@Service
public class MyApplicationsCopySigner {

  private static final Log    LOG            = ExoLogger.getLogger(MyApplicationsCopySigner.class);

  private static final String MAC_ALGORITHM  = "HmacSHA256";

  private static final String KEY_LABEL      = "app-center:my-applications-copy:signature:v1";

  private static final String PAYLOAD_PREFIX = "appcenter-copy-v1";

  @Autowired(required = false)
  private CodecInitializer    codecInitializer;

  /** The key, derived on first use; the codec's key does not change while the platform runs. */
  private final AtomicReference<byte[]> key                = new AtomicReference<>();

  private final AtomicBoolean           codecMissingLogged = new AtomicBoolean();

  /**
   * Signs a copy for the user who makes it
   *
   * @param listCopy the copy, given its creator and its signature
   * @param creator the user making the copy, null when no user does
   */
  public void sign(ApplicationListCopy listCopy, String creator) {
    listCopy.setCreator(StringUtils.isBlank(creator) ? null : creator);
    listCopy.setSignature(null);
    try {
      listCopy.setSignature(computeSignature(listCopy));
    } catch (GeneralSecurityException | RuntimeException e) {
      logKeyUnavailable(e);
    }
  }

  /**
   * @param listCopy a copy read from a window's preferences
   * @return true when its signature is the one of its creator and of the
   *         fields it signs, as made by this platform's key; false when it
   *         carries none, a malformed one or another, or when no key is
   *         available
   */
  public boolean isValid(ApplicationListCopy listCopy) {
    if (listCopy == null || StringUtils.isBlank(listCopy.getSignature())) {
      return false;
    }
    try {
      byte[] provided = Base64.getUrlDecoder().decode(listCopy.getSignature());
      byte[] expected = Base64.getUrlDecoder().decode(computeSignature(listCopy));
      return MessageDigest.isEqual(provided, expected);
    } catch (IllegalArgumentException | GeneralSecurityException e) {
      return false;
    } catch (RuntimeException e) {
      LOG.debug("Signature of a copy of a Shortcuts window not verified", e);
      return false;
    }
  }

  private String computeSignature(ApplicationListCopy listCopy) throws GeneralSecurityException {
    Mac mac = Mac.getInstance(MAC_ALGORITHM);
    mac.init(new SecretKeySpec(getKey(), MAC_ALGORITHM));
    return Base64.getUrlEncoder()
                 .withoutPadding()
                 .encodeToString(mac.doFinal(toSignedText(listCopy).getBytes(StandardCharsets.UTF_8)));
  }

  private void logKeyUnavailable(Exception e) {
    if (codecMissingLogged.compareAndSet(false, true)) {
      LOG.warn("The copies of Shortcuts windows are not signed: the platform key is unavailable", e);
    } else {
      LOG.debug("Copy of a Shortcuts window not signed: the platform key is unavailable", e);
    }
  }

  /**
   * @return a key derived from the platform's codec, once
   */
  private byte[] getKey() throws GeneralSecurityException {
    byte[] derivedKey = key.get();
    if (derivedKey == null) {
      key.compareAndSet(null, deriveKey());
      derivedKey = key.get();
    }
    return derivedKey;
  }

  private byte[] deriveKey() throws GeneralSecurityException {
    if (codecInitializer == null) {
      throw new IllegalStateException("No codec to derive the signature key from");
    }
    try {
      String derived = codecInitializer.getCodec().encode(KEY_LABEL);
      return MessageDigest.getInstance("SHA-256").digest(derived.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw e;
    } catch (Exception e) { // NOSONAR the codec throws its failures unchecked or checked
      throw new IllegalStateException("The codec cannot derive the signature key", e);
    }
  }

  /**
   * The text signed: the creator, and for each application, in order, its
   * source id, type, the portlet instance it opens when it is a portlet
   * and its sorted category ids. Each field is length-prefixed, so that no
   * two copies share a text.
   */
  private String toSignedText(ApplicationListCopy listCopy) {
    StringBuilder text = new StringBuilder(PAYLOAD_PREFIX);
    append(text, listCopy.getCreator());
    List<ApplicationCopy> applications = listCopy.getApplications();
    append(text, String.valueOf(applications == null ? 0 : applications.size()));
    if (applications != null) {
      for (ApplicationCopy application : applications) {
        if (application == null) {
          append(text, "-");
          continue;
        }
        append(text, String.valueOf(application.getId()));
        append(text, application.getType() == null ? null : application.getType().name());
        append(text, application.getType() == ApplicationType.PORTLET ? application.getUrl() : null);
        append(text,
               application.getCategoryIds() == null ? null
                                                    : application.getCategoryIds()
                                                                 .stream()
                                                                 .filter(Objects::nonNull)
                                                                 .distinct()
                                                                 .sorted()
                                                                 .map(String::valueOf)
                                                                 .collect(Collectors.joining(",")));
      }
    }
    return text.toString();
  }

  private void append(StringBuilder text, String value) {
    String field = value == null ? "" : value;
    text.append('|').append(value == null ? '0' : '1').append(field.length()).append(':').append(field);
  }

}
