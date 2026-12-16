package com.mobilador.ff.domain.profile

import com.mobilador.ff.Assert
import com.mobilador.ff.Test
import com.mobilador.ff.TestFixtures
import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.NormalizedPoint

class ProfileManagerTest {

    // --- ProfileOperations ---

    @Test
    fun createProfileHasValidFields() {
        val p = ProfileOperations.create("Meu Perfil", TestFixtures.NOW, 1920, 1080, emptyList())
        Assert.assertEquals("Meu Perfil", p.name)
        Assert.assertTrue("id não vazio", p.id.isNotEmpty())
        Assert.assertTrue("tem controles padrão", p.controls.isNotEmpty())
    }

    @Test
    fun createProfileTrimsName() {
        val p = ProfileOperations.create("  Espaços  ", TestFixtures.NOW, 1920, 1080, emptyList())
        Assert.assertEquals("Espaços", p.name)
    }

    @Test
    fun renameSuccess() {
        val p = ProfileOperations.create("Original", TestFixtures.NOW, 1920, 1080, emptyList())
        val result = ProfileOperations.rename(p, "Novo Nome", TestFixtures.LATER)
        Assert.assertTrue("rename ok", result.isSuccess)
        val renamed = result.getOrThrow()
        Assert.assertEquals("Novo Nome", renamed.name)
        Assert.assertEquals(TestFixtures.LATER, renamed.updatedAt)
    }

    @Test
    fun renameEmptyFails() {
        val p = ProfileOperations.create("Original", TestFixtures.NOW, 1920, 1080, emptyList())
        val result = ProfileOperations.rename(p, "", TestFixtures.LATER)
        Assert.assertTrue("rename vazio falha", result.isFailure)
    }

    @Test
    fun renameTooLongFails() {
        val p = ProfileOperations.create("Original", TestFixtures.NOW, 1920, 1080, emptyList())
        val longName = "A".repeat(ProfileOperations.MAX_NAME_LENGTH + 1)
        val result = ProfileOperations.rename(p, longName, TestFixtures.LATER)
        Assert.assertTrue("rename longo demais falha", result.isFailure)
    }

    @Test
    fun duplicateCreatesNewId() {
        val p = ProfileOperations.create("Original", TestFixtures.NOW, 1920, 1080, emptyList())
        val dup = ProfileOperations.duplicate(p, TestFixtures.LATER, emptyList())
        Assert.assertNotEquals("ids diferentes", p.id, dup.id)
        Assert.assertTrue("nome contém cópia", dup.name.contains("cópia") || dup.name.contains("Original"))
        Assert.assertEquals(TestFixtures.LATER, dup.createdAt)
    }

    @Test
    fun addControlToProfile() {
        val p = ProfileOperations.create("Test", TestFixtures.NOW, 1920, 1080, emptyList())
        val updated = ProfileOperations.addControl(p, ControlType.TAP, "Pular", TestFixtures.LATER)
        val addedCount = updated.controls.size
        Assert.assertTrue("tem mais controles", addedCount > p.controls.size)
        Assert.assertTrue("contém Pular", updated.controls.any { it.label == "Pular" })
    }

    @Test
    fun removeControlFromProfile() {
        val p = ProfileOperations.create("Test", TestFixtures.NOW, 1920, 1080, emptyList())
        // Pega o primeiro controle do perfil padrão e remove
        val firstId = p.controls.first().id
        val removed = ProfileOperations.removeControl(p, firstId, TestFixtures.LATER)
        Assert.assertEquals(p.controls.size - 1, removed.controls.size)
        Assert.assertFalse("controle removido", removed.controls.any { it.id == firstId })
    }

    @Test
    fun updateControlInProfile() {
        val p = ProfileOperations.create("Test", TestFixtures.NOW, 1920, 1080, emptyList())
        val original = p.controls.first()
        val modified = original.copy(label = "Saltar", position = NormalizedPoint(0.6f, 0.6f))
        val result = ProfileOperations.updateControl(p, modified, TestFixtures.LATER)
        Assert.assertEquals(p.controls.size, result.controls.size)
        Assert.assertEquals("Saltar", result.controls.first { it.id == original.id }.label)
    }

    @Test
    fun restoreDefaultsKeepsIdAndName() {
        val p = ProfileOperations.create("Custom", TestFixtures.NOW, 1920, 1080, emptyList())
        // Altera algo e restaura
        val changed = ProfileOperations.removeControl(p, p.controls.first().id, TestFixtures.NOW)
        val restored = ProfileOperations.restoreDefaults(changed, TestFixtures.LATER)
        Assert.assertEquals(changed.id, restored.id)
        Assert.assertTrue("tem controles padrão", restored.controls.isNotEmpty())
    }

    @Test
    fun uniqueNameAvoidsCollisions() {
        val existing = listOf("Perfil", "Perfil (2)", "Perfil (3)")
        val unique = ProfileOperations.uniqueName("Perfil", existing)
        Assert.assertFalse("nome único", existing.contains(unique))
    }

    @Test
    fun snapToGridRoundsPosition() {
        // divisions = 20 → step = 0.05
        val snapped = ProfileOperations.snapToGrid(NormalizedPoint(0.333f, 0.666f), 20)
        // 0.333 arredondado para step 0.05 → 0.35
        // 0.666 arredondado para step 0.05 → 0.65
        Assert.assertTrue("x arredondado", Math.abs(snapped.x - 0.35f) < 0.01f)
        Assert.assertTrue("y arredondado", Math.abs(snapped.y - 0.65f) < 0.01f)
    }

    // --- ProfileValidator ---

    @Test
    fun emptyProfileIsValid() {
        // Perfil criado normalmente com controles padrão — deve ser válido
        val p = ProfileOperations.create("Valid", TestFixtures.NOW, 1920, 1080, emptyList())
        val issues = ProfileValidator.validate(p)
        Assert.assertFalse("sem erros", ProfileValidator.hasErrors(issues))
    }

    @Test
    fun duplicateBindingDetected() {
        val p = ProfileOperations.create("Test", TestFixtures.NOW, 1920, 1080, emptyList())
        // Adiciona dois controles com o mesmo binding (KEY_W)
        val c1 = ControlMapping(
            id = "dup1", label = "A", type = ControlType.TAP,
            position = NormalizedPoint(0.3f, 0.3f), primary = TestFixtures.KEY_W
        )
        val c2 = ControlMapping(
            id = "dup2", label = "B", type = ControlType.TAP,
            position = NormalizedPoint(0.7f, 0.7f), primary = TestFixtures.KEY_W
        )
        val withDups = p.copy(controls = p.controls + c1 + c2, updatedAt = TestFixtures.NOW)
        val issues = ProfileValidator.validate(withDups)
        Assert.assertTrue("tem issues", issues.isNotEmpty())
        val hasDuplicate = issues.any { it.code == IssueCode.DUPLICATE_BINDING }
        Assert.assertTrue("binding duplicado detectado", hasDuplicate)
    }

    @Test
    fun missingBindingDetected() {
        val p = ProfileOperations.create("Test", TestFixtures.NOW, 1920, 1080, emptyList())
        // Controle TAP sem primary
        val noBind = ControlMapping(
            id = "nb1", label = "SemBind",
            type = ControlType.TAP,
            position = NormalizedPoint(0.5f, 0.5f),
            primary = null
        )
        val withMissing = p.copy(controls = p.controls + noBind, updatedAt = TestFixtures.NOW)
        val issues = ProfileValidator.validate(withMissing)
        val hasMissing = issues.any { it.code == IssueCode.MISSING_BINDING }
        Assert.assertTrue("binding ausente detectado", hasMissing)
    }

    @Test
    fun tooManyControlsDetected() {
        val p = ProfileOperations.create("Test", TestFixtures.NOW, 1920, 1080, emptyList())
        // Adiciona controles até exceder MAX_CONTROLS
        val extras = (1..ProfileValidator.MAX_CONTROLS).map { i ->
            ControlMapping(
                id = "extra$i", label = "E$i",
                type = ControlType.TAP,
                position = NormalizedPoint((i % 100) / 100.0f, (i % 100) / 100.0f),
                primary = com.mobilador.ff.domain.model.InputSource.Key(29 + (i % 26))
            )
        }
        val tooMany = p.copy(controls = p.controls + extras, updatedAt = TestFixtures.NOW)
        val issues = ProfileValidator.validate(tooMany)
        val hasTooMany = issues.any { it.code == IssueCode.TOO_MANY_CONTROLS }
        Assert.assertTrue("muitos controles detectado", hasTooMany)
    }

    // --- ProfileCodec ---

    @Test
    fun encodeDecodeRoundTrip() {
        val original = TestFixtures.defaultProfile()
        val json = ProfileCodec.encode(original)
        Assert.assertTrue("json não vazio", json.isNotEmpty())
        val result = ProfileCodec.decode(json, newId = "imported-id", now = TestFixtures.LATER)
        Assert.assertTrue("decode ok", result.isSuccess)
        val decoded = result.getOrThrow()
        Assert.assertEquals(original.name, decoded.name)
        Assert.assertEquals(original.controls.size, decoded.controls.size)
    }

    @Test
    fun decodeWithNewIdChangesId() {
        val original = TestFixtures.defaultProfile()
        val json = ProfileCodec.encode(original)
        val result = ProfileCodec.decode(json, newId = "new-import-id", now = TestFixtures.LATER)
        Assert.assertTrue("decode ok", result.isSuccess)
        val decoded = result.getOrThrow()
        Assert.assertEquals("new-import-id", decoded.id)
        Assert.assertNotEquals("ids diferentes", original.id, decoded.id)
    }

    @Test
    fun decodeInvalidJsonFails() {
        val result = ProfileCodec.decode("isso não é json", newId = "x", now = TestFixtures.NOW)
        Assert.assertTrue("json inválido falha", result.isFailure)
    }

    @Test
    fun decodeEmptyJsonFails() {
        val result = ProfileCodec.decode("{}", newId = "x", now = TestFixtures.NOW)
        Assert.assertTrue("json vazio falha", result.isFailure)
    }

    @Test
    fun decodeWrongFormatFails() {
        val result = ProfileCodec.decode(
            """{"format":"wrong-format","version":1,"profile":{}}""",
            newId = "x", now = TestFixtures.NOW
        )
        Assert.assertTrue("formato errado falha", result.isFailure)
    }

    @Test
    fun encodedJsonContainsFormatField() {
        val p = TestFixtures.defaultProfile()
        val json = ProfileCodec.encode(p)
        Assert.assertTrue("contém formato", json.contains(ProfileCodec.FORMAT))
    }

    @Test
    fun encodedJsonContainsVersion() {
        val p = TestFixtures.defaultProfile()
        val json = ProfileCodec.encode(p)
        Assert.assertTrue("contém versão", json.contains("\"version\":${ProfileCodec.VERSION}"))
    }
}
