package com.example

import com.example.core.validation.AuthInputValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthInputValidatorTest {

  @Test
  fun validateEmail_acceptsValidAndRejectsInvalid() {
    assertTrue(AuthInputValidator.validateEmail("creator@zorvex.app").isValid)
    assertFalse(AuthInputValidator.validateEmail("").isValid)
    assertFalse(AuthInputValidator.validateEmail("not-an-email").isValid)
    assertFalse(AuthInputValidator.validateEmail("missing@domain").isValid)
  }

  @Test
  fun validatePassword_enforcesPolicy() {
    assertTrue(AuthInputValidator.validatePassword("Zorvex2026").isValid)
    assertFalse(AuthInputValidator.validatePassword("Short1A").isValid)
    assertFalse(AuthInputValidator.validatePassword("alllowercase1").isValid)
    assertFalse(AuthInputValidator.validatePassword("ALLUPPERCASE1").isValid)
    assertFalse(AuthInputValidator.validatePassword("NoDigitsHere").isValid)
  }

  @Test
  fun validateUsername_enforcesFormatBoundsAndReservedHandles() {
    assertTrue(AuthInputValidator.validateUsername("@Nova_01").isValid)
    assertEquals("nova_01", AuthInputValidator.normalizeUsername("  @Nova_01 "))
    assertFalse(AuthInputValidator.validateUsername("ab").isValid)
    assertFalse(AuthInputValidator.validateUsername("bad-handle!").isValid)
    assertFalse(AuthInputValidator.validateUsername("admin").isValid)
    assertFalse(AuthInputValidator.validateUsername("zorvex").isValid)
  }

  @Test
  fun validateProfileFields_enforceBounds() {
    assertTrue(AuthInputValidator.validateDisplayName("Nova").isValid)
    assertFalse(AuthInputValidator.validateDisplayName("   ").isValid)
    assertFalse(AuthInputValidator.validateDisplayName("x".repeat(51)).isValid)

    assertTrue(AuthInputValidator.validateBio("Future creator.").isValid)
    assertFalse(AuthInputValidator.validateBio("x".repeat(161)).isValid)

    assertTrue(AuthInputValidator.validateCountryCode("").isValid)
    assertTrue(AuthInputValidator.validateCountryCode("us").isValid)
    assertFalse(AuthInputValidator.validateCountryCode("USA1").isValid)
  }
}
