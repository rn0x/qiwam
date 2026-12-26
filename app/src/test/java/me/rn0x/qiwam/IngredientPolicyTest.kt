package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.IngredientPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientPolicyTest {

    @Test fun `pure oils butter and sugars are not visible components`() {
        listOf("oil", "olive oil", "vegetable oil", "butter", "ghee", "sugar", "honey").forEach {
            assertTrue("إضافة خالصة: $it", IngredientPolicy.isPureAdditive(it, ""))
        }
        listOf("زيت", "زيت زيتون", "زبدة", "سكر", "عسل").forEach {
            assertTrue("إضافة خالصة عربية: $it", IngredientPolicy.isPureAdditive("", it))
        }
        listOf("rice", "chicken breast", "fava beans", "peanut butter", "sugar snap peas", "butter beans").forEach {
            assertFalse("طعام وليس إضافة: $it", IngredientPolicy.isPureAdditive(it, ""))
        }
        assertFalse(IngredientPolicy.isPureAdditive("", "أرز أبيض"))
        assertFalse(IngredientPolicy.isPureAdditive("", "صدر دجاج"))
        assertFalse(IngredientPolicy.isPureAdditive("", "زبدة الفول السوداني"))
    }

    @Test fun `generic placeholders and tableware are filtered silently`() {
        listOf("toppings", "extras and garnish", "shellfish", "fork", "spoon", "knife", "fork and knife", "plate", "napkin").forEach {
            assertTrue("حشو/أداة: $it", IngredientPolicy.isGenericPlaceholder(it, ""))
        }
        assertTrue(IngredientPolicy.isGenericPlaceholder("", "إضافات"))
        assertTrue(IngredientPolicy.isGenericPlaceholder("", "شوكة"))
        assertFalse(IngredientPolicy.isGenericPlaceholder("tomato sauce", "صلصة طماطم"))
        assertFalse(IngredientPolicy.isGenericPlaceholder("chicken breast", "صدر دجاج"))
        assertFalse(IngredientPolicy.isGenericPlaceholder("chicken fork", "دجاج"))
    }

    @Test fun `hidden ingredients are restricted to the allowed list and canonicalized`() {
        listOf("oil", "olive oil", "butter", "ghee", "sugar", "salt", "spices", "honey", "flour", "milk", "cream",
            "sesame oil", "tomato paste", "mayonnaise", "sauce", "vinegar", "oil and spices").forEach {
            assertTrue("مسموح: $it", it in IngredientPolicy.ALLOWED_HIDDEN)
            assertEquals(it, IngredientPolicy.canonicalHidden(it))
        }
        assertEquals("oil", IngredientPolicy.canonicalHidden("vegetable oil"))
        assertEquals("oil", IngredientPolicy.canonicalHidden("sunflower oil"))
        assertEquals("olive oil", IngredientPolicy.canonicalHidden("extra virgin olive oil"))
        assertEquals("ghee", IngredientPolicy.canonicalHidden("clarified butter"))
        assertEquals("sugar", IngredientPolicy.canonicalHidden("white sugar"))
        assertEquals("salt", IngredientPolicy.canonicalHidden("table salt"))
        assertEquals("spices", IngredientPolicy.canonicalHidden("seasoning"))
        assertEquals("mayonnaise", IngredientPolicy.canonicalHidden("mayo"))
        assertNull(IngredientPolicy.canonicalHidden("cooking wine"))
        assertNull(IngredientPolicy.canonicalHidden("chocolate"))
    }

    @Test fun `portion caps prevent absurd cheese sauces and bread weights`() {
        assertEquals(60.0, IngredientPolicy.clampPortionGrams("Cheese, cheddar", "جبنة، شيدر", 120.0), 0.001)
        assertEquals(40.0, IngredientPolicy.clampPortionGrams("Cheese, cheddar", "جبنة، شيدر", 40.0), 0.001)
        assertEquals(80.0, IngredientPolicy.clampPortionGrams("Tomato sauce, canned", "صلصة طماطم", 245.0), 0.001)
        assertEquals(150.0, IngredientPolicy.clampPortionGrams("Bread, white wheat", "الخبز", 200.0), 0.001)
        assertEquals(120.0, IngredientPolicy.clampPortionGrams("Rice, white", "أرز أبيض", 120.0), 0.001)
    }
}
