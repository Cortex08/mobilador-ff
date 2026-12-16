@file:JvmName("TestRunner")

package com.mobilador.ff

/**
 * Shim JUnit mínimo + runner reflexivo para rodar testes sem dependências Android
 * usando apenas kotlinc. Compatível com @Test/@Before; falhas são reportadas no console.
 */

// ---------- anotações JUnit emuladas ----------
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Test

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Before

// ---------- asserts ----------
object Assert {
    fun assertTrue(message: String, condition: Boolean) {
        if (!condition) throw AssertionError("assertTrue falhou: $message")
    }
    fun assertTrue(condition: Boolean) = assertTrue("", condition)

    fun assertFalse(message: String, condition: Boolean) = assertTrue(message, !condition)
    fun assertFalse(condition: Boolean) = assertFalse("", condition)

    fun assertEquals(message: String, expected: Any?, actual: Any?) {
        if (expected != actual) throw AssertionError("assertEquals falhou: $message — esperado: <$expected>, obtido: <$actual>")
    }
    fun assertEquals(expected: Any?, actual: Any?) = assertEquals("", expected, actual)

    fun assertNotEquals(message: String, unexpected: Any?, actual: Any?) {
        if (unexpected == actual) throw AssertionError("assertNotEquals falhou: $message — não era para ser: <$unexpected>")
    }
    fun assertNotEquals(unexpected: Any?, actual: Any?) = assertNotEquals("", unexpected, actual)

    fun assertNotNull(message: String, value: Any?) {
        if (value == null) throw AssertionError("assertNotNull falhou: $message")
    }
    fun assertNotNull(value: Any?) = assertNotNull("", value)

    fun assertNull(message: String, value: Any?) {
        if (value != null) throw AssertionError("assertNull falhou: $message — obtido: <$value>")
    }
    fun assertNull(value: Any?) = assertNull("", value)

    fun fail(message: String = ""): Nothing = throw AssertionError("fail: $message")
}

class AssertionError(message: String) : RuntimeException(message)

// ---------- runner ----------
fun main(args: Array<String>) {
    val testClassNames = args.toList().ifEmpty {
        error("Uso: TestRunner <nome.completo.DaClasse> [...]")
    }

    var totalRan = 0
    var totalPassed = 0
    var totalFailed = 0
    val failures = mutableListOf<String>()

    for (className in testClassNames) {
        val clazz = try {
            Class.forName(className)
        } catch (e: ClassNotFoundException) {
            System.err.println("⚠ Classe não encontrada: $className")
            continue
        }

        val instance = try {
            clazz.getDeclaredConstructor().newInstance()
        } catch (e: Exception) {
            System.err.println("⚠ Não conseguiu instanciar $className: ${e.message}")
            continue
        }

        val beforeMethods = clazz.declaredMethods.filter { it.isAnnotationPresent(Before::class.java) }
        val testMethods = clazz.declaredMethods
            .filter { it.isAnnotationPresent(Test::class.java) }
            .sortedBy { it.name }

        if (testMethods.isEmpty()) {
            println("⚠ Nenhum @Test em $className")
            continue
        }

        println("\n══════ ${clazz.simpleName} (${testMethods.size} testes) ══════")

        for (method in testMethods) {
            totalRan++
            // Cria instância nova para cada teste (isolamento)
            val testInstance = clazz.getDeclaredConstructor().newInstance()
            try {
                for (before in beforeMethods) {
                    before.isAccessible = true
                    before.invoke(testInstance)
                }
                method.isAccessible = true
                method.invoke(testInstance)
                totalPassed++
                println("  ✓ ${method.name}")
            } catch (e: Exception) {
                totalFailed++
                val cause = e.cause ?: e
                val label = "${clazz.simpleName}.${method.name}"
                failures += "  ✗ $label: ${cause.message}"
                println("  ✗ ${method.name}: ${cause.message}")
            }
        }
    }

    println("\n════════════════════════════════════════")
    println("Total: $totalRan  |  ✓ $totalPassed  |  ✗ $totalFailed")
    if (failures.isNotEmpty()) {
        println("\nFalhas:")
        failures.forEach(::println)
        kotlin.system.exitProcess(1)
    } else {
        println("\nTodos os testes passaram! ✓")
    }
}
