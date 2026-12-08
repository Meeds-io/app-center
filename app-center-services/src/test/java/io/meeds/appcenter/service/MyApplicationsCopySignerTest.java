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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.web.security.codec.AbstractCodec;
import org.exoplatform.web.security.codec.CodecInitializer;

import io.meeds.appcenter.constant.ApplicationType;
import io.meeds.appcenter.model.ApplicationCopy;
import io.meeds.appcenter.model.ApplicationListCopy;
import io.meeds.social.util.JsonUtils;

public class MyApplicationsCopySignerTest {

  private MyApplicationsCopySigner signer;

  @BeforeEach
  void setUp() throws Exception {
    signer = signerWithKey("0123456789abcdef");
  }

  @Test
  void aSignedCopyIsValidAfterAJsonRoundTrip() {
    ApplicationListCopy listCopy = signed("john", portlet(1L, "35", List.of(3L, 4L)));

    assertNotNull(listCopy.getSignature());
    assertTrue(signer.isValid(JsonUtils.fromJsonString(JsonUtils.toJsonString(listCopy), ApplicationListCopy.class)));
  }

  /**
   * A copy signed with no creator verifies, as stored and read back: the
   * signature of the templates' converted copies
   */
  @Test
  void aCopySignedWithNoCreatorIsValidAfterAJsonRoundTrip() {
    ApplicationListCopy listCopy = signed(null, portlet(1L, "35", List.of(3L)));

    ApplicationListCopy readBack = JsonUtils.fromJsonString(JsonUtils.toJsonString(listCopy), ApplicationListCopy.class);

    assertNull(readBack.getCreator());
    assertTrue(signer.isValid(readBack));
    readBack.setCreator("john");
    assertFalse(signer.isValid(readBack));
  }

  @Test
  void aCopyMadeByNoUserIsSignedWithNoCreator() {
    ApplicationListCopy listCopy = signed(null, portlet(1L, "35", null));

    assertNull(listCopy.getCreator());
    assertTrue(signer.isValid(listCopy));
  }

  /**
   * Fails the mutants leaving the creator, the portlet instance or the
   * categories out of the signed text, or the application's id and type
   */
  @Test
  void aTamperedCopyIsNotValid() {
    ApplicationListCopy listCopy = signed("john", portlet(1L, "35", List.of(3L)));

    listCopy.setCreator("admin");
    assertFalse(signer.isValid(listCopy));
    listCopy.setCreator("john");
    assertTrue(signer.isValid(listCopy));

    listCopy.getApplications().get(0).setUrl("36");
    assertFalse(signer.isValid(listCopy));
    listCopy.getApplications().get(0).setUrl("35");

    listCopy.getApplications().get(0).setCategoryIds(List.of(3L, 9L));
    assertFalse(signer.isValid(listCopy));
    listCopy.getApplications().get(0).setCategoryIds(List.of(3L));

    listCopy.getApplications().get(0).setType(ApplicationType.LINK);
    assertFalse(signer.isValid(listCopy));
    listCopy.getApplications().get(0).setType(ApplicationType.PORTLET);

    listCopy.getApplications().get(0).setId(2L);
    assertFalse(signer.isValid(listCopy));
    listCopy.getApplications().get(0).setId(1L);

    listCopy.getApplications().add(portlet(2L, "35", null));
    assertFalse(signer.isValid(listCopy));
  }

  /**
   * The signature does not depend on the order of an application's category
   * ids, which a storage read may return in any order
   */
  @Test
  void theOrderOfCategoryIdsDoesNotChangeTheSignature() {
    ApplicationListCopy listCopy = signed("john", portlet(1L, "35", List.of(3L, 4L)));

    listCopy.getApplications().get(0).setCategoryIds(List.of(4L, 3L));

    assertTrue(signer.isValid(listCopy));
  }

  /**
   * The text of a copy signed for the instance of another application is
   * not the text of this one: a signature of one copy is not another's
   */
  @Test
  void aSignatureIsNotValidOnAnotherInstanceThanTheOneItSigned() {
    ApplicationListCopy first = signed("john", portlet(1L, "35", null));
    ApplicationListCopy second = signed("john", portlet(1L, "36", null));
    assertFalse(first.getSignature().equals(second.getSignature()));

    second.setSignature(first.getSignature());

    assertFalse(signer.isValid(second));
  }

  @Test
  void anAbsentMalformedOrForeignSignatureIsNotValid() throws Exception {
    ApplicationListCopy listCopy = signed("john", portlet(1L, "35", null));
    ApplicationListCopy foreign = new ApplicationListCopy(Map.of(), List.of(portlet(1L, "35", null)));
    foreign.setCreator("john");
    signerWithKey("fedcba9876543210").sign(foreign, "john");

    listCopy.setSignature(null);
    assertFalse(signer.isValid(listCopy));
    listCopy.setSignature("");
    assertFalse(signer.isValid(listCopy));
    listCopy.setSignature("not base64 !!");
    assertFalse(signer.isValid(listCopy));
    listCopy.setSignature("AAAA");
    assertFalse(signer.isValid(listCopy));
    assertFalse(signer.isValid(foreign));
    assertFalse(signer.isValid(null));
  }

  @Test
  void withNoCodecNothingIsSignedAndNothingIsValid() {
    MyApplicationsCopySigner noCodec = new MyApplicationsCopySigner();
    ApplicationListCopy listCopy = new ApplicationListCopy(Map.of(), List.of(portlet(1L, "35", null)));

    noCodec.sign(listCopy, "john");

    assertNull(listCopy.getSignature());
    assertFalse(noCodec.isValid(signed("john", portlet(1L, "35", null))));
  }

  @Test
  void aKeyThatSignsOneCopyVerifiesItOnAnotherNodeHoldingTheSameKey() throws Exception {
    ApplicationListCopy listCopy = signed("john", portlet(1L, "35", List.of(3L)));

    assertTrue(signerWithKey("0123456789abcdef").isValid(listCopy));
    assertEquals(listCopy.getSignature(), signed("john", portlet(1L, "35", List.of(3L))).getSignature());
  }

  private ApplicationListCopy signed(String creator, ApplicationCopy... applications) {
    ApplicationListCopy listCopy = new ApplicationListCopy(Map.of(), new java.util.ArrayList<>(List.of(applications)));
    signer.sign(listCopy, creator);
    return listCopy;
  }

  private ApplicationCopy portlet(long id, String instanceId, List<Long> categoryIds) {
    ApplicationCopy copy = new ApplicationCopy();
    copy.setId(id);
    copy.setTitle("Portlet " + id);
    copy.setType(ApplicationType.PORTLET);
    copy.setUrl(instanceId);
    copy.setCategoryIds(categoryIds);
    return copy;
  }

  /** A codec encrypting as the platform's does, under the given key */
  public static MyApplicationsCopySigner signerWithKey(String key) throws Exception {
    Cipher cipher = Cipher.getInstance("AES");
    cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key.getBytes(), "AES"));
    AbstractCodec codec = new AbstractCodec() {
      @Override
      public String encode(String plainInput) {
        try {
          return java.util.Base64.getEncoder().encodeToString(cipher.doFinal(plainInput.getBytes()));
        } catch (Exception e) {
          throw new IllegalStateException(e);
        }
      }

      @Override
      public String decode(String encodedInput) {
        throw new UnsupportedOperationException();
      }
    };
    CodecInitializer codecInitializer = mock(CodecInitializer.class);
    when(codecInitializer.getCodec()).thenReturn(codec);
    MyApplicationsCopySigner copySigner = new MyApplicationsCopySigner();
    ReflectionTestUtils.setField(copySigner, "codecInitializer", codecInitializer);
    return copySigner;
  }

}
